/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.privacy.service.impl;

import java.util.UUID;

import org.springframework.stereotype.Service;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.dto.response.OtpSentResponse;
import com.healthram.domain.auth.enums.OtpPurpose;
import com.healthram.domain.auth.service.AccountService;
import com.healthram.domain.auth.service.OtpService;
import com.healthram.domain.patient.dto.response.DataRequestResponse;
import com.healthram.domain.patient.dto.response.PatientStatusResponse;
import com.healthram.domain.patient.service.DataRequestService;
import com.healthram.domain.patient.service.PatientStatusService;
import com.healthram.domain.privacy.dto.request.CloseProfileRequest;
import com.healthram.domain.privacy.dto.request.DataRequestCreateRequest;
import com.healthram.domain.privacy.service.PrivacyActionService;

import lombok.RequiredArgsConstructor;

/**
 * Implements {@link PrivacyActionService}. Deliberately not one transaction: the OTP check commits
 * on its own, so a wrong code always counts towards the lockout even when the change that follows
 * is refused. Each patient service call is its own transaction.
 */
@Service
@RequiredArgsConstructor
public class PrivacyActionServiceImpl implements PrivacyActionService {

  private final AccountService accounts;
  private final OtpService otps;
  private final DataRequestService dataRequests;
  private final PatientStatusService statuses;

  /** {@inheritDoc} */
  @Override
  public OtpSentResponse sendOtp(AuthenticatedUser user, ClientContext client) {
    var contact = accounts.consumerContact(user.userId());
    return OtpSentResponse.from(
        otps.issue(
            OtpPurpose.SENSITIVE_ACTION,
            contact.mobileE164(),
            user.userId(),
            contact.languageCode(),
            client));
  }

  /** {@inheritDoc} */
  @Override
  public DataRequestResponse requestData(
      AuthenticatedUser user,
      UUID patientId,
      DataRequestCreateRequest request,
      ClientContext client) {
    // Checked first, so a request that would be refused does not use up the OTP.
    dataRequests.checkOpen(user.userId(), patientId, request.kind(), request.details());
    UUID challengeId = null;
    if (request.kind().needsOtp()) {
      if (request.otp() == null) {
        throw new HealthRamException(ErrorCode.VALIDATION_FAILED, "OTP missing")
            .withDetail("field", "otp");
      }
      challengeId = verify(user, request.otp(), client);
    }
    return dataRequests.open(
        user.userId(), patientId, request.kind(), request.details(), challengeId);
  }

  /** {@inheritDoc} */
  @Override
  public PatientStatusResponse closeProfile(
      AuthenticatedUser user, UUID patientId, CloseProfileRequest request, ClientContext client) {
    statuses.checkClose(user.userId(), patientId);
    verify(user, request.otp(), client);
    return statuses.close(user.userId(), patientId, request.reason());
  }

  /** {@inheritDoc} */
  @Override
  public PatientStatusResponse reopenProfile(
      AuthenticatedUser user, UUID patientId, String otp, ClientContext client) {
    statuses.checkReopen(user.userId(), patientId);
    verify(user, otp, client);
    return statuses.reopen(user.userId(), patientId);
  }

  private UUID verify(AuthenticatedUser user, String otp, ClientContext client) {
    var mobile = accounts.consumerContact(user.userId()).mobileE164();
    return otps.verify(OtpPurpose.SENSITIVE_ACTION, mobile, otp, client);
  }
}
