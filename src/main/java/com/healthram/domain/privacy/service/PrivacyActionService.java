/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.privacy.service;

import java.util.UUID;

import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.dto.response.OtpSentResponse;
import com.healthram.domain.patient.dto.response.DataRequestResponse;
import com.healthram.domain.patient.dto.response.PatientStatusResponse;
import com.healthram.domain.privacy.dto.request.CloseProfileRequest;
import com.healthram.domain.privacy.dto.request.DataRequestCreateRequest;

/**
 * The changes on screens 5.5 and 5.11 that the account holder confirms with an OTP sent to the
 * account's own number. The OTP proves the person holding the phone is the account holder, not just
 * someone with the unlocked app. Each OTP is used once.
 */
public interface PrivacyActionService {

  /**
   * Sends the account holder an OTP for a sensitive change.
   *
   * @param user the signed-in consumer
   * @param client the requesting client
   * @return where and until when it was sent
   */
  OtpSentResponse sendOtp(AuthenticatedUser user, ClientContext client);

  /**
   * Opens a data request; a download or deletion needs the OTP, a correction does not.
   *
   * @param user the signed-in consumer
   * @param patientId the patient
   * @param request the request
   * @param client the requesting client
   * @return the request
   */
  DataRequestResponse requestData(
      AuthenticatedUser user,
      UUID patientId,
      DataRequestCreateRequest request,
      ClientContext client);

  /**
   * Closes a family member's profile after the OTP.
   *
   * @param user the signed-in consumer
   * @param patientId the patient
   * @param request the reason and OTP
   * @param client the requesting client
   * @return the new status
   */
  PatientStatusResponse closeProfile(
      AuthenticatedUser user, UUID patientId, CloseProfileRequest request, ClientContext client);

  /**
   * Reopens a profile closed by mistake, after the OTP.
   *
   * @param user the signed-in consumer
   * @param patientId the patient
   * @param otp the OTP
   * @param client the requesting client
   * @return the new status
   */
  PatientStatusResponse reopenProfile(
      AuthenticatedUser user, UUID patientId, String otp, ClientContext client);
}
