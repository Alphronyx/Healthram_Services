/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.controller;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.config.openapi.OpenApiConfig;
import com.healthram.domain.patient.dto.request.StatusReasonRequest;
import com.healthram.domain.patient.dto.response.PatientStatusResponse;
import com.healthram.domain.patient.service.PatientStatusService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Staff suspend a patient's ordering and lift it (screen 5.11). Allowed with {@code
 * patient.status.manage}.
 */
@Tag(name = "Admin – Patient status", description = "Suspend and reinstate patients")
@RestController
@RequestMapping("/v1/admin/patients/{patientId}")
@RequiredArgsConstructor
@PreAuthorize("@access.can(principal, 'patient.status.manage')")
public class AdminPatientStatusController {

  private final PatientStatusService statuses;

  /**
   * Suspends an active patient. Records are kept; ordering stops.
   *
   * @param patientId the patient
   * @param request why
   * @param user the signed-in staff member
   * @return the new status
   */
  @Operation(
      operationId = "suspendPatient",
      summary = "Suspend a patient",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.VALIDATION_FAILED,
    ErrorCode.PATIENT_STATUS_CONFLICT,
    ErrorCode.ACCESS_DENIED,
    ErrorCode.RESOURCE_NOT_FOUND
  })
  @PostMapping("/suspend")
  public PatientStatusResponse suspend(
      @PathVariable UUID patientId,
      @Valid @RequestBody StatusReasonRequest request,
      @AuthenticationPrincipal AuthenticatedUser user) {
    return statuses.suspend(user.userId(), patientId, request.reason());
  }

  /**
   * Lifts a suspension; the patient returns to the status they had.
   *
   * @param patientId the patient
   * @param request why
   * @param user the signed-in staff member
   * @return the new status
   */
  @Operation(
      operationId = "unsuspendPatient",
      summary = "Lift a patient's suspension",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.VALIDATION_FAILED,
    ErrorCode.PATIENT_STATUS_CONFLICT,
    ErrorCode.ACCESS_DENIED,
    ErrorCode.RESOURCE_NOT_FOUND
  })
  @PostMapping("/unsuspend")
  public PatientStatusResponse unsuspend(
      @PathVariable UUID patientId,
      @Valid @RequestBody StatusReasonRequest request,
      @AuthenticationPrincipal AuthenticatedUser user) {
    return statuses.unsuspend(user.userId(), patientId, request.reason());
  }
}
