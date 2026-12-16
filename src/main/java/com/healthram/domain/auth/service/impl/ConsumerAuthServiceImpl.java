/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl;

import java.time.Clock;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.security.Realm;
import com.healthram.common.util.PhoneNumbers;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.dto.request.DeviceRequest;
import com.healthram.domain.auth.dto.request.SendOtpRequest;
import com.healthram.domain.auth.dto.request.VerifyOtpRequest;
import com.healthram.domain.auth.dto.response.NextStep;
import com.healthram.domain.auth.dto.response.OtpSentResponse;
import com.healthram.domain.auth.dto.response.TokenResponse;
import com.healthram.domain.auth.entity.UserAccount;
import com.healthram.domain.auth.enums.OtpPurpose;
import com.healthram.domain.auth.enums.SecurityEvent;
import com.healthram.domain.auth.model.IssuedTokens;
import com.healthram.domain.auth.repository.UserAccountRepository;
import com.healthram.domain.auth.service.AttestationService;
import com.healthram.domain.auth.service.ConsumerAuthService;
import com.healthram.domain.auth.service.OtpService;
import com.healthram.domain.auth.service.SecurityAuditLogger;
import com.healthram.domain.auth.service.SessionService;
import com.healthram.domain.patient.service.PatientAccessService;
import com.healthram.domain.patient.service.PatientLanguageService;

import lombok.RequiredArgsConstructor;

/** {@link ConsumerAuthService} over {@code identity.user_account} (realm {@code consumer}). */
@Service
@RequiredArgsConstructor
public class ConsumerAuthServiceImpl implements ConsumerAuthService {

  private static final String DEFAULT_LANGUAGE = "en";

  private final OtpService otpService;
  private final SessionService sessionService;
  private final UserAccountRepository accountRepository;
  private final PatientAccessService patientAccessService;
  private final PatientLanguageService patientLanguageService;
  private final AttestationService attestationService;
  private final SecurityAuditLogger auditLogger;
  private final TransactionTemplate transactionTemplate;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  public OtpSentResponse sendOtp(SendOtpRequest request, ClientContext client) {
    var mobile = normalize(request.mobileNumber());
    // Before any SMS is spent: is this the genuine app, or a person on the website?
    attestationService.check(request.attestation(), mobile, client);
    var account =
        accountRepository.findByRealmAndMobileE164AndDeletedAtIsNull(Realm.CONSUMER, mobile);
    // The language just chosen on screen 1.1; else the one this number already uses.
    var language =
        activeLanguage(request.language())
            .orElseGet(() -> account.map(UserAccount::getLanguageCode).orElse(DEFAULT_LANGUAGE));
    return OtpSentResponse.from(
        otpService.issue(
            OtpPurpose.SIGN_IN,
            mobile,
            account.map(UserAccount::getId).orElse(null),
            language,
            client));
  }

  /** {@inheritDoc} */
  @Override
  public TokenResponse verifyOtp(VerifyOtpRequest request, ClientContext client) {
    var mobile = normalize(request.mobileNumber());
    otpService.verify(OtpPurpose.SIGN_IN, mobile, request.otp(), client);

    var result = signIn(mobile, request, client);
    if (result.newAccount()) {
      auditLogger.record(
          SecurityEvent.ACCOUNT_REGISTERED, result.tokens().subject().userId(), client, null);
    }
    auditLogger.record(
        SecurityEvent.LOGIN_SUCCEEDED,
        result.tokens().subject().userId(),
        PhoneNumbers.mask(mobile),
        client,
        "otp");
    var nextStep =
        patientAccessService.hasLinkedPatients(result.tokens().subject().userId())
            ? NextStep.HOME
            : NextStep.ONBOARDING;
    return TokenResponse.from(result.tokens(), clock.instant(), result.newAccount(), nextStep);
  }

  private record SignIn(IssuedTokens tokens, boolean newAccount) {}

  private SignIn signIn(String mobile, VerifyOtpRequest request, ClientContext client) {
    try {
      return transactionTemplate.execute(tx -> findOrCreateAndStart(mobile, request, client));
    } catch (DataIntegrityViolationException e) {
      // Two first sign-ins with one number raced; the other created the account. Use it.
      return transactionTemplate.execute(tx -> findOrCreateAndStart(mobile, request, client));
    }
  }

  private SignIn findOrCreateAndStart(String mobile, VerifyOtpRequest request, ClientContext c) {
    var existing =
        accountRepository.findByRealmAndMobileE164AndDeletedAtIsNull(Realm.CONSUMER, mobile);
    var chosenLanguage = activeLanguage(request.language());
    var account =
        existing.orElseGet(
            () ->
                accountRepository.saveAndFlush(
                    UserAccount.newConsumer(
                        mobile,
                        PhoneNumbers.mask(mobile),
                        chosenLanguage.orElse(DEFAULT_LANGUAGE))));
    if (!account.canSignIn()) {
      throw new HealthRamException(ErrorCode.ACCOUNT_DISABLED);
    }
    // A returning patient who chose another language on screen 1.1 switches to it.
    if (existing.isPresent()
        && chosenLanguage.isPresent()
        && account.changeLanguage(chosenLanguage.get())) {
      patientLanguageService.applyAccountLanguage(account.getId(), account.getLanguageCode());
    }
    account.activate();
    account.recordSignIn(clock.instant());
    DeviceRequest device = request.device();
    var tokens =
        request.keepsSignedIn()
            ? sessionService.start(
                account.getId(), Realm.CONSUMER, device == null ? null : device.toDeviceInfo(), c)
            : sessionService.startNotKept(account.getId(), c);
    return new SignIn(tokens, existing.isEmpty());
  }

  private Optional<String> activeLanguage(String requested) {
    return Optional.ofNullable(requested).filter(accountRepository::isActiveLanguage);
  }

  private static String normalize(String mobileNumber) {
    return PhoneNumbers.normalize(mobileNumber)
        .orElseThrow(() -> new HealthRamException(ErrorCode.VALIDATION_FAILED));
  }
}
