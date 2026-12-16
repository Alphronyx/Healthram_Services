/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service.impl;

import java.time.Clock;
import java.util.Objects;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.util.IndianTime;
import com.healthram.common.util.PhoneNumbers;
import com.healthram.domain.consent.dto.command.ConsentGrant;
import com.healthram.domain.consent.enums.ConsentKind;
import com.healthram.domain.consent.service.ConsentService;
import com.healthram.domain.patient.dto.command.PatientRegistration;
import com.healthram.domain.patient.dto.event.UnservedAreaSignupEvent;
import com.healthram.domain.patient.dto.response.RegisteredPatientResponse;
import com.healthram.domain.patient.entity.AccountLink;
import com.healthram.domain.patient.entity.Address;
import com.healthram.domain.patient.entity.DeliveryWaitlistEntry;
import com.healthram.domain.patient.entity.Guardian;
import com.healthram.domain.patient.entity.Patient;
import com.healthram.domain.patient.entity.SupportCallback;
import com.healthram.domain.patient.repository.AccountLinkRepository;
import com.healthram.domain.patient.repository.AddressRepository;
import com.healthram.domain.patient.repository.DeliveryWaitlistRepository;
import com.healthram.domain.patient.repository.GuardianRepository;
import com.healthram.domain.patient.repository.PatientRepository;
import com.healthram.domain.patient.repository.SupportCallbackRepository;
import com.healthram.domain.patient.service.CurrentMedicinesService;
import com.healthram.domain.patient.service.HealthProfileService;
import com.healthram.domain.patient.service.PatientRegistrationService;
import com.healthram.domain.reference.dto.response.ServiceAreaResponse;
import com.healthram.domain.reference.service.LanguageService;

import lombok.RequiredArgsConstructor;

/** {@link PatientRegistrationService} over the {@code patient} schema and the consent ledger. */
@Service
@RequiredArgsConstructor
public class PatientRegistrationServiceImpl implements PatientRegistrationService {

  private static final String DEFAULT_LANGUAGE = "en";

  private final PatientRepository patients;
  private final GuardianRepository guardians;
  private final AddressRepository addresses;
  private final AccountLinkRepository links;
  private final DeliveryWaitlistRepository waitlist;
  private final SupportCallbackRepository supportCallbacks;
  private final HealthProfileService healthProfiles;
  private final CurrentMedicinesService currentMedicines;
  private final ConsentService consents;
  private final AddressAreaResolver areas;
  private final LanguageService languages;
  private final ApplicationEventPublisher events;
  private final Clock clock;

  /** The facts a registration was checked against, reused when it is written. */
  private record Checked(boolean minor, ServiceAreaResponse area, String state) {}

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public void check(PatientRegistration registration) {
    validate(registration);
    // 1.10 and 1.11 are checked here too, so a family OTP is never used up on answers that would
    // be refused; register() saves them through the same services, which check them again.
    var person = registration.person();
    if (registration.healthProfile() != null) {
      healthProfiles.checkNewPatient(
          registration.healthProfile(), person.gender(), person.dateOfBirth());
    }
    if (registration.currentMedicines() != null) {
      currentMedicines.checkNewPatient(registration.currentMedicines());
    }
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public RegisteredPatientResponse register(PatientRegistration registration) {
    var checked = validate(registration);
    var person = registration.person();
    var now = clock.instant();

    var patient =
        patients.saveAndFlush(
            Patient.register(
                person,
                registration.patientMobileE164(),
                languages.resolve(person.languageCode(), registration.accountLanguage())));

    Guardian guardian =
        checked.minor()
            ? guardians.saveAndFlush(
                Guardian.consented(
                    patient.getId(),
                    registration.guardian(),
                    PhoneNumbers.require(registration.guardian().mobileNumber()),
                    registration.evidence().otpChallengeId(),
                    now))
            : null;

    var recorded =
        consents.record(
            new ConsentGrant(
                patient.getId(),
                guardian == null
                    ? new ConsentGrant.Grantor.Account(registration.accountId())
                    : new ConsentGrant.Grantor.Guardian(guardian.getId()),
                registration.consents(),
                relationshipConsents(registration, checked),
                registration.evidence()));

    addresses.save(
        Address.create(
            patient.getId(),
            registration.address(),
            patient.getFullName(),
            registration.recipientMobileE164(),
            checked.state(),
            true));

    var scope = registration.relationship().defaultScope(checked.minor());
    var linkConsent = registration.isSelf() ? ConsentKind.TERMS : ConsentKind.FAMILY_ACCESS;
    // Flushed: the health answers below are saved through the access check, which reads the link.
    links.saveAndFlush(
        AccountLink.link(
            registration.accountId(),
            patient.getId(),
            registration.relationship(),
            scope,
            recorded.ledgerId(linkConsent),
            now));

    patient.awaitPharmacistReview();

    // 1.10 and 1.11, if not skipped: saved after the consents above (health data processing is a
    // required one), in this transaction, as answered by the signed-in account.
    if (registration.healthProfile() != null) {
      healthProfiles.save(registration.accountId(), patient.getId(), registration.healthProfile());
    }
    if (registration.currentMedicines() != null) {
      currentMedicines.save(
          registration.accountId(), patient.getId(), registration.currentMedicines());
    }

    if (!checked.area().serviceable()) {
      var address = registration.address();
      var language = Objects.requireNonNullElse(registration.accountLanguage(), DEFAULT_LANGUAGE);
      if (address.wantsDeliveryNotice()) {
        waitlist.save(
            DeliveryWaitlistEntry.request(
                patient.getId(),
                registration.accountId(),
                address.pincode(),
                registration.accountMobileE164(),
                language,
                now));
      }
      // Screen 1.9 tells them support will call: put them on the worklist in this transaction.
      supportCallbacks.save(
          SupportCallback.unservedArea(
              patient.getId(),
              registration.accountId(),
              registration.accountMobileE164(),
              language,
              address.pincode(),
              address.city().strip(),
              address.wantsDeliveryNotice(),
              now));
      events.publishEvent(
          new UnservedAreaSignupEvent(
              patient.getId(),
              patient.getUhid(),
              address.pincode(),
              address.city().strip(),
              address.wantsDeliveryNotice()));
    }
    return new RegisteredPatientResponse(
        patient.getId(),
        patient.getUhid(),
        patient.getFullName(),
        registration.relationship(),
        scope,
        patient.getEnrollmentStatus(),
        patient.getEnrollmentStatus().accountState(),
        checked.area().serviceable(),
        guardian != null);
  }

  private Checked validate(PatientRegistration registration) {
    var minor = IndianTime.isMinor(registration.person().dateOfBirth(), clock);
    var hasGuardian = registration.guardian() != null;
    if (registration.isSelf()) {
      if (minor) {
        throw new HealthRamException(ErrorCode.GUARDIAN_REQUIRED, "minor signing up for self");
      }
      if (hasGuardian) {
        throw new HealthRamException(ErrorCode.GUARDIAN_NOT_ALLOWED, "guardian on own profile");
      }
      if (links.existsByAccountIdAndIsSelfTrueAndRevokedAtIsNull(registration.accountId())) {
        throw new HealthRamException(ErrorCode.PROFILE_ALREADY_EXISTS);
      }
    } else if (minor && !hasGuardian) {
      throw new HealthRamException(ErrorCode.GUARDIAN_REQUIRED);
    } else if (!minor && hasGuardian) {
      throw new HealthRamException(ErrorCode.GUARDIAN_NOT_ALLOWED);
    } else if (!minor && registration.patientMobileE164() == null) {
      throw new HealthRamException(ErrorCode.PATIENT_MOBILE_REQUIRED);
    }

    var resolved = areas.resolve(registration.address());
    return new Checked(minor, resolved.area(), resolved.state());
  }

  /**
   * A family member's link rests on {@code family_access}; for a minor the guardian also gives
   * {@code guardian_consent}. The account holder's own profile needs neither.
   */
  private static Set<ConsentKind> relationshipConsents(
      PatientRegistration registration, Checked checked) {
    if (registration.isSelf()) {
      return Set.of();
    }
    return checked.minor()
        ? Set.of(ConsentKind.FAMILY_ACCESS, ConsentKind.GUARDIAN_CONSENT)
        : Set.of(ConsentKind.FAMILY_ACCESS);
  }
}
