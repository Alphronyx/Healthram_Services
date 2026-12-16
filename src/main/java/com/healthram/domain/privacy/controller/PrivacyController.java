/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.privacy.controller;

import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.web.ClientContext;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.config.openapi.OpenApiConfig;
import com.healthram.domain.auth.dto.response.OtpSentResponse;
import com.healthram.domain.patient.dto.response.DataRequestResponse;
import com.healthram.domain.patient.dto.response.PatientStatusResponse;
import com.healthram.domain.patient.dto.response.PrivacyOverviewResponse;
import com.healthram.domain.patient.service.DataRequestService;
import com.healthram.domain.privacy.dto.request.CloseProfileRequest;
import com.healthram.domain.privacy.dto.request.DataRequestCreateRequest;
import com.healthram.domain.privacy.dto.request.OtpConfirmationRequest;
import com.healthram.domain.privacy.service.PrivacyActionService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Screen 5.5, "Privacy and my data", and closing a profile (5.11). Consents are changed at {@code
 * /consents} and caregivers at {@code /caregivers}; this controller has what we hold, the data
 * requests, and the changes confirmed with an OTP.
 */
@Tag(name = "Privacy and my data", description = "Consents, caregivers and data requests")
@RestController
@RequiredArgsConstructor
@PreAuthorize("principal.consumer")
public class PrivacyController {

  private final PrivacyActionService actions;
  private final DataRequestService dataRequests;

  /**
   * Sends the account holder an OTP, before a download, a deletion, or closing or reopening a
   * profile.
   *
   * @param user the signed-in consumer
   * @param httpRequest the HTTP request, for client details
   * @return where and until when the OTP was sent
   */
  @Operation(
      operationId = "sendSensitiveActionOtp",
      summary = "Send an OTP to confirm a sensitive change",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.ACCESS_DENIED,
    ErrorCode.OTP_LOCKED,
    ErrorCode.OTP_RESEND_TOO_SOON,
    ErrorCode.RATE_LIMITED,
    ErrorCode.SERVICE_UNAVAILABLE
  })
  @PostMapping("/v1/me/sensitive-action/otp")
  public OtpSentResponse sendOtp(
      @AuthenticationPrincipal AuthenticatedUser user, HttpServletRequest httpRequest) {
    return actions.sendOtp(user, ClientContext.from(httpRequest));
  }

  /**
   * Returns what we hold, how long it is kept, the data requests and the Grievance Officer. Needs
   * the own login or MANAGE_CONSENT.
   *
   * @param patientId the patient
   * @param user the signed-in consumer
   * @return the overview
   */
  @Operation(
      operationId = "getPrivacyOverview",
      summary = "Get what we hold, retention and data requests",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.ACCESS_DENIED, ErrorCode.RESOURCE_NOT_FOUND})
  @GetMapping("/v1/patients/{patientId}/privacy")
  public PrivacyOverviewResponse overview(
      @PathVariable UUID patientId, @AuthenticationPrincipal AuthenticatedUser user) {
    return dataRequests.overview(user.userId(), patientId);
  }

  /**
   * Asks for a copy of the data, a correction or deletion. A download or deletion needs the OTP.
   * Needs the own login or MANAGE_CONSENT.
   *
   * @param patientId the patient
   * @param request the request
   * @param user the signed-in consumer
   * @param httpRequest the HTTP request, for client details
   * @return the request
   */
  @Operation(
      operationId = "createDataRequest",
      summary = "Ask for a download, correction or deletion",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.VALIDATION_FAILED,
    ErrorCode.INVALID_OTP,
    ErrorCode.OTP_EXPIRED,
    ErrorCode.OTP_LOCKED,
    ErrorCode.DATA_REQUEST_ALREADY_OPEN,
    ErrorCode.DATA_DOWNLOAD_EMAIL_REQUIRED,
    ErrorCode.ACCESS_DENIED,
    ErrorCode.RESOURCE_NOT_FOUND
  })
  @PostMapping("/v1/patients/{patientId}/data-requests")
  @ResponseStatus(HttpStatus.CREATED)
  public DataRequestResponse requestData(
      @PathVariable UUID patientId,
      @Valid @RequestBody DataRequestCreateRequest request,
      @AuthenticationPrincipal AuthenticatedUser user,
      HttpServletRequest httpRequest) {
    return actions.requestData(user, patientId, request, ClientContext.from(httpRequest));
  }

  /**
   * Withdraws an open data request.
   *
   * @param patientId the patient
   * @param requestId the request
   * @param user the signed-in consumer
   * @return the request, now cancelled
   */
  @Operation(
      operationId = "cancelDataRequest",
      summary = "Withdraw a data request",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.DATA_REQUEST_CLOSED, ErrorCode.ACCESS_DENIED, ErrorCode.RESOURCE_NOT_FOUND})
  @PostMapping("/v1/patients/{patientId}/data-requests/{requestId}/cancel")
  public DataRequestResponse cancel(
      @PathVariable UUID patientId,
      @PathVariable UUID requestId,
      @AuthenticationPrincipal AuthenticatedUser user) {
    return dataRequests.cancel(user.userId(), patientId, requestId);
  }

  /**
   * Closes the account, after the OTP: the account holder's own ("You closed the account", 5.11),
   * or a family member's who has died ("Close an account", 5.1). Needs the own login or
   * MANAGE_CONSENT. Records are kept; deleting data is a request in Privacy and my data.
   *
   * @param patientId the patient
   * @param request the reason and OTP
   * @param user the signed-in consumer
   * @param httpRequest the HTTP request, for client details
   * @return the new status
   */
  @Operation(
      operationId = "closePatientProfile",
      summary = "Close an account",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.VALIDATION_FAILED,
    ErrorCode.INVALID_OTP,
    ErrorCode.OTP_EXPIRED,
    ErrorCode.OTP_LOCKED,
    ErrorCode.PATIENT_STATUS_CONFLICT,
    ErrorCode.ACCESS_DENIED,
    ErrorCode.RESOURCE_NOT_FOUND
  })
  @PostMapping("/v1/patients/{patientId}/close")
  public PatientStatusResponse close(
      @PathVariable UUID patientId,
      @Valid @RequestBody CloseProfileRequest request,
      @AuthenticationPrincipal AuthenticatedUser user,
      HttpServletRequest httpRequest) {
    return actions.closeProfile(user, patientId, request, ClientContext.from(httpRequest));
  }

  /**
   * Reopens a closed account ("Reopen my account"), after the OTP. It returns to the status it had.
   *
   * @param patientId the patient
   * @param request the OTP
   * @param user the signed-in consumer
   * @param httpRequest the HTTP request, for client details
   * @return the new status
   */
  @Operation(
      operationId = "reopenPatientProfile",
      summary = "Reopen a closed account",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.VALIDATION_FAILED,
    ErrorCode.INVALID_OTP,
    ErrorCode.OTP_EXPIRED,
    ErrorCode.OTP_LOCKED,
    ErrorCode.PATIENT_STATUS_CONFLICT,
    ErrorCode.ACCESS_DENIED,
    ErrorCode.RESOURCE_NOT_FOUND
  })
  @PostMapping("/v1/patients/{patientId}/reopen")
  public PatientStatusResponse reopen(
      @PathVariable UUID patientId,
      @Valid @RequestBody OtpConfirmationRequest request,
      @AuthenticationPrincipal AuthenticatedUser user,
      HttpServletRequest httpRequest) {
    return actions.reopenProfile(user, patientId, request.otp(), ClientContext.from(httpRequest));
  }
}
