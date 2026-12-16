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
import com.healthram.domain.patient.dto.request.CurrentMedicinesRequest;
import com.healthram.domain.patient.dto.response.CurrentMedicinesResponse;
import com.healthram.domain.patient.service.CurrentMedicinesService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * The medicines a patient says they take (screen 1.11, 6.6 and the Account health screen). For
 * consumers: the account must be linked to the patient.
 */
@Tag(name = "Current medicines", description = "Medicines the patient reports taking")
@RestController
@RequestMapping("/v1/patients/{patientId}/current-medicines")
@RequiredArgsConstructor
@PreAuthorize("principal.consumer")
public class CurrentMedicinesController {

  private final CurrentMedicinesService medicines;

  /**
   * Returns the patient's medicines, to fill in 1.11 again. Needs the patient's own login or VIEW.
   *
   * @param patientId the patient
   * @param user the signed-in consumer
   * @return the answers
   */
  @Operation(
      operationId = "getCurrentMedicines",
      summary = "Get the medicines a patient reports taking",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.ACCESS_DENIED, ErrorCode.RESOURCE_NOT_FOUND})
  @GetMapping
  public CurrentMedicinesResponse get(
      @PathVariable UUID patientId, @AuthenticationPrincipal AuthenticatedUser user) {
    return medicines.currentMedicines(user.userId(), patientId);
  }

  /**
   * Saves screen 1.11 in one call: unchanged medicines stay, changed ones are replaced, left-out
   * ones are removed unless a pharmacist has checked them. Needs the patient's own login,
   * MANAGE_CONSENT or ORDER; the signed-in login is recorded as who answered.
   *
   * @param patientId the patient
   * @param answers the answers
   * @param user the signed-in consumer
   * @return the answers as now saved
   */
  @Operation(
      operationId = "saveCurrentMedicines",
      summary = "Save the medicines a patient reports taking",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.VALIDATION_FAILED, ErrorCode.ACCESS_DENIED, ErrorCode.RESOURCE_NOT_FOUND})
  @PutMapping
  public CurrentMedicinesResponse save(
      @PathVariable UUID patientId,
      @Valid @RequestBody CurrentMedicinesRequest answers,
      @AuthenticationPrincipal AuthenticatedUser user) {
    return medicines.save(user.userId(), patientId, answers);
  }
}
