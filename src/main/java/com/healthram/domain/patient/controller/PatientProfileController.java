/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.controller;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.config.openapi.OpenApiConfig;
import com.healthram.domain.patient.dto.request.UpdateProfileRequest;
import com.healthram.domain.patient.dto.response.PatientProfileResponse;
import com.healthram.domain.patient.service.PatientProfileService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * A patient's profile in Account (screens 5.1, 5.2, 6.21). For consumers: the account must be
 * linked to the patient. The ids come from {@code GET /v1/me}.
 */
@Tag(name = "Patient profile", description = "View and change a patient's details")
@RestController
@RequestMapping("/v1/patients/{patientId}/profile")
@RequiredArgsConstructor
@PreAuthorize("principal.consumer")
public class PatientProfileController {

  private final PatientProfileService profiles;

  /**
   * Returns a patient's profile, with the default address and the account status.
   *
   * @param patientId the patient
   * @param user the signed-in consumer
   * @return the profile
   */
  @Operation(
      operationId = "getPatientProfile",
      summary = "Get a patient's profile",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.ACCESS_DENIED, ErrorCode.RESOURCE_NOT_FOUND})
  @GetMapping
  public PatientProfileResponse get(
      @PathVariable UUID patientId, @AuthenticationPrincipal AuthenticatedUser user) {
    return profiles.profile(user.userId(), patientId);
  }

  /**
   * Changes a patient's name, gender, e-mail address, language or text size. Only the fields sent
   * change.
   *
   * @param patientId the patient
   * @param changes the changes
   * @param user the signed-in consumer
   * @return the updated profile
   */
  @Operation(
      operationId = "updatePatientProfile",
      summary = "Change a patient's details",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.VALIDATION_FAILED, ErrorCode.ACCESS_DENIED, ErrorCode.RESOURCE_NOT_FOUND})
  @PatchMapping
  public PatientProfileResponse update(
      @PathVariable UUID patientId,
      @Valid @RequestBody UpdateProfileRequest changes,
      @AuthenticationPrincipal AuthenticatedUser user) {
    return profiles.update(user.userId(), patientId, changes);
  }
}
