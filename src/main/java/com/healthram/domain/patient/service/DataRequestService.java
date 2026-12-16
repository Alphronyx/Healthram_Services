/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service;

import java.util.UUID;

import com.healthram.common.response.PageResponse;
import com.healthram.domain.patient.dto.request.CloseDataRequestRequest;
import com.healthram.domain.patient.dto.response.DataRequestAdminResponse;
import com.healthram.domain.patient.dto.response.DataRequestResponse;
import com.healthram.domain.patient.dto.response.PrivacyOverviewResponse;
import com.healthram.domain.patient.enums.DataRequestKind;
import com.healthram.domain.patient.enums.DataRequestStatus;

/**
 * Screen 5.5, "Privacy and my data": download, correction and deletion requests, and what we hold.
 * The patient's side needs the own login or MANAGE_CONSENT. The compliance team completes requests;
 * deleting data is their step, not an automatic one, because records the law requires are kept.
 */
public interface DataRequestService {

  /**
   * Returns what we hold, how long it is kept and the patient's requests.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   * @return the overview
   */
  PrivacyOverviewResponse overview(UUID accountId, UUID patientId);

  /**
   * Checks that {@link #open} would be allowed, without changing anything, so a refusal does not
   * use up the patient's OTP.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   * @param kind what is asked for
   * @param details the patient's words; required for a correction
   */
  void checkOpen(UUID accountId, UUID patientId, DataRequestKind kind, String details);

  /**
   * Opens a request. A download needs an e-mail address on the profile, where the copy is sent. The
   * caller has already checked the OTP of a download or deletion.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   * @param kind what is asked for
   * @param details the patient's words; required for a correction
   * @param otpChallengeId the verified OTP; required unless a correction
   * @return the request
   */
  DataRequestResponse open(
      UUID accountId, UUID patientId, DataRequestKind kind, String details, UUID otpChallengeId);

  /**
   * Withdraws an open request.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   * @param requestId the request
   * @return the request, now cancelled
   */
  DataRequestResponse cancel(UUID accountId, UUID patientId, UUID requestId);

  /**
   * Lists requests for the compliance team: open ones by due date, others most recent first.
   *
   * @param status the status
   * @param page the page, from 0
   * @param size the page size
   * @return the page
   */
  PageResponse<DataRequestAdminResponse> list(DataRequestStatus status, int page, int size);

  /**
   * Completes or rejects a request.
   *
   * @param requestId the request
   * @param close the outcome and resolution
   * @param staffId the staff member
   * @return the request, now closed
   */
  DataRequestResponse close(UUID requestId, CloseDataRequestRequest close, UUID staffId);
}
