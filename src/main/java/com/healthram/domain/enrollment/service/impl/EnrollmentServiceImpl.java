/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.enrollment.service.impl;

import java.time.Clock;
import java.util.Objects;

import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.security.Role;
import com.healthram.common.util.IndianTime;
import com.healthram.common.util.PhoneNumbers;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.dto.response.OtpSentResponse;
import com.healthram.domain.auth.service.AccountService;
import com.healthram.domain.auth.service.OtpService;
import com.healthram.domain.consent.dto.command.ConsentGrant;
import com.healthram.domain.consent.dto.response.SignUpConsentsResponse;
import com.healthram.domain.consent.service.ConsentService;
import com.healthram.domain.enrollment.dto.request.FamilyConsentOtpRequest;
import com.healthram.domain.enrollment.dto.request.FamilyEnrollmentRequest;
import com.healthram.domain.enrollment.dto.request.SelfEnrollmentRequest;
import com.healthram.domain.enrollment.dto.response.EnrollmentResponse;
import com.healthram.domain.enrollment.enums.ConsentBy;
import com.healthram.domain.enrollment.enums.SignUpChannel;
import com.healthram.domain.enrollment.service.EnrollmentService;
import com.healthram.domain.patient.dto.command.PatientRegistration;
import com.healthram.domain.patient.dto.response.RegisteredPatientResponse;
import com.healthram.domain.patient.enums.Relationship;
import com.healthram.domain.patient.service.PatientAccessService;
import com.healthram.domain.patient.service.PatientRegistrationService;
import com.healthram.domain.reference.service.LanguageService;

import lombok.RequiredArgsConstructor;

/**
 * {@link EnrollmentService}. Order matters:
 *
 * <ol>
 *   <li>Everything that needs no OTP is checked first, so a code is never used up on a request that
 *       would fail anyway.
 *   <li>The OTP is verified outside the profile transaction: its own transaction keeps the
 *       wrong-attempt count even when verification fails.
 *   <li>Patient, consents, address, link and role are written in one transaction.
 * </ol>
 */
@Service
@RequiredArgsConstructor
public class EnrollmentServiceImpl implements EnrollmentService {

  /** The unique index that allows one own profile per account. */
  private static final String ONE_SELF_PER_ACCOUNT = "ux_link_self_account";

  private final AccountService accounts;
  private final OtpService otps;
  private final ConsentService consents;
  private final PatientRegistrationService registrations;
  private final PatientAccessService patientAccess;
  private final LanguageService languages;
  private final TransactionTemplate transactionTemplate;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  public SignUpConsentsResponse consents(AuthenticatedUser user, String languageCode) {
    var accountLanguage = accounts.consumerContact(user.userId()).languageCode();
    return consents.signUpConsents(languages.resolve(languageCode, accountLanguage));
  }

  /** {@inheritDoc} */
  @Override
  public EnrollmentResponse enrollSelf(
      SelfEnrollmentRequest request, AuthenticatedUser user, ClientContext client) {
    var contact = accounts.consumerContact(user.userId());
    var registration =
        new PatientRegistration(
            contact.accountId(),
            contact.languageCode(),
            contact.mobileE164(),
            Relationship.SELF,
            request.person(),
            contact.mobileE164(),
            contact.mobileE164(),
            request.address(),
            null,
            request.consents(),
            evidence(request.channel(), user, client),
            request.healthProfile(),
            request.currentMedicines());
    precheck(registration);
    return EnrollmentResponse.created(write(registration, Role.PATIENT, null));
  }

  /** {@inheritDoc} */
  @Override
  public OtpSentResponse sendFamilyConsentOtp(
      FamilyConsentOtpRequest request, AuthenticatedUser user, ClientContext client) {
    return OtpSentResponse.from(
        otps.issue(
            request.consentBy().otpPurpose(),
            PhoneNumbers.require(request.mobileNumber()),
            null,
            // The family member is usually beside the account holder: use the holder's language.
            accounts.consumerContact(user.userId()).languageCode(),
            client));
  }

  /** {@inheritDoc} */
  @Override
  public EnrollmentResponse enrollFamilyMember(
      FamilyEnrollmentRequest request, AuthenticatedUser user, ClientContext client) {
    if (request.relationship() == Relationship.SELF) {
      throw new HealthRamException(ErrorCode.VALIDATION_FAILED, "SELF is not a family member");
    }
    var contact = accounts.consumerContact(user.userId());
    var patientMobile =
        request.mobileNumber() == null ? null : PhoneNumbers.require(request.mobileNumber());
    var registration =
        new PatientRegistration(
            contact.accountId(),
            contact.languageCode(),
            contact.mobileE164(),
            request.relationship(),
            request.person(),
            patientMobile,
            // A child without a phone: the delivery person calls the account holder.
            Objects.requireNonNullElse(patientMobile, contact.mobileE164()),
            request.address(),
            request.guardian(),
            request.consents(),
            evidence(request.channel(), user, client),
            request.healthProfile(),
            request.currentMedicines());
    precheck(registration);

    var consentBy = ConsentBy.forMinor(IndianTime.isMinor(request.person().dateOfBirth(), clock));
    var otpMobile =
        consentBy == ConsentBy.GUARDIAN
            ? PhoneNumbers.require(request.guardian().mobileNumber())
            : patientMobile;
    var challengeId = otps.verify(consentBy.otpPurpose(), otpMobile, request.otp(), client);

    return EnrollmentResponse.created(
        write(
            registration.withConsentOtp(challengeId), Role.CAREGIVER, request.accountHolderName()));
  }

  private void precheck(PatientRegistration registration) {
    registrations.check(registration);
    consents.checkSignUpChoices(registration.consents());
  }

  /**
   * Writes the profile, the role and the account's name in one transaction.
   *
   * @param registration the checked registration
   * @param role the consumer role the account gets
   * @param accountHolderName the adder's own name for a family sign-up, or {@code null}
   * @return the new patient
   */
  private RegisteredPatientResponse write(
      PatientRegistration registration, Role role, String accountHolderName) {
    try {
      return transactionTemplate.execute(
          tx -> {
            var patient = registrations.register(registration);
            accounts.grantConsumerRole(registration.accountId(), role);
            if (registration.isSelf()) {
              accounts.renameConsumer(registration.accountId(), patient.fullName());
            } else if (accountHolderName != null
                && !patientAccess.hasOwnProfile(registration.accountId())) {
              // Someone managing only family members: 1.15 greets them by their own name.
              accounts.renameConsumer(registration.accountId(), accountHolderName.strip());
            }
            return patient;
          });
    } catch (DataIntegrityViolationException e) {
      // Two Create account taps raced past the check; the other one created the profile.
      var cause = NestedExceptionUtils.getMostSpecificCause(e).getMessage();
      if (cause != null && cause.contains(ONE_SELF_PER_ACCOUNT)) {
        throw new HealthRamException(ErrorCode.PROFILE_ALREADY_EXISTS, "concurrent sign-up");
      }
      throw e;
    }
  }

  private static ConsentGrant.Evidence evidence(
      SignUpChannel channel, AuthenticatedUser user, ClientContext client) {
    return new ConsentGrant.Evidence(
        Objects.requireNonNullElse(channel, SignUpChannel.APP).captureMethod(),
        null,
        "session:" + user.sessionId(),
        client.ipAddress());
  }
}
