/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.controller;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.config.openapi.OpenApiConfig;
import com.healthram.domain.patient.dto.request.HealthProfileRequest;
import com.healthram.domain.patient.dto.response.HealthProfileResponse;
import com.healthram.domain.patient.service.HealthProfileService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * A patient's allergies, conditions and pregnancy answer (screen 1.10, and the Account health
 * screen). For consumers: the account must be linked to the patient.
 */
@Tag(name = "Health profile", description = "Allergies, conditions and pregnancy")
@RestController
@RequestMapping("/v1/patients/{patientId}/health-profile")
@RequiredArgsConstructor
@PreAuthorize("principal.consumer")
public class HealthProfileController {

  private final HealthProfileService healthProfiles;

  /**
   * Returns the patient's answers, to fill in 1.10 again. Needs the patient's own login or VIEW.
   *
   * @param patientId the patient
   * @param user the signed-in consumer
   * @return the answers
   */
  @Operation(
      operationId = "getHealthProfile",
      summary = "Get a patient's allergies, conditions and pregnancy answer",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.ACCESS_DENIED, ErrorCode.RESOURCE_NOT_FOUND})
  @GetMapping
  public HealthProfileResponse get(
      @PathVariable UUID patientId, @AuthenticationPrincipal AuthenticatedUser user) {
    return healthProfiles.healthProfile(user.userId(), patientId);
  }

  /**
   * Saves screen 1.10 in one call. Needs the patient's own login, MANAGE_CONSENT or ORDER; the
   * signed-in login is recorded as who answered.
   *
   * @param patientId the patient
   * @param answers the answers
   * @param user the signed-in consumer
   * @return the answers as now saved
   */
  @Operation(
      operationId = "saveHealthProfile",
      summary = "Save a patient's allergies, conditions and pregnancy answer",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.VALIDATION_FAILED, ErrorCode.ACCESS_DENIED, ErrorCode.RESOURCE_NOT_FOUND})
  @PutMapping
  public HealthProfileResponse save(
      @PathVariable UUID patientId,
      @Valid @RequestBody HealthProfileRequest answers,
      @AuthenticationPrincipal AuthenticatedUser user) {
    return healthProfiles.save(user.userId(), patientId, answers);
  }
}
