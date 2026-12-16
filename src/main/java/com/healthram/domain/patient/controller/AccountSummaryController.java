/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.controller;

import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.config.openapi.OpenApiConfig;
import com.healthram.domain.patient.dto.response.AccountSummaryResponse;
import com.healthram.domain.patient.service.AccountSummaryService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** The Account screen (5.1) for one patient. The ids come from {@code GET /v1/me}. */
@Tag(name = "Patient profile", description = "View and change a patient's details")
@RestController
@RequiredArgsConstructor
@PreAuthorize("principal.consumer")
public class AccountSummaryController {

  private final AccountSummaryService summaries;

  /**
   * Returns the header card, health chips and settings summaries for the Account screen.
   *
   * @param patientId the patient
   * @param user the signed-in consumer
   * @return the summary
   */
  @Operation(
      operationId = "getAccountSummary",
      summary = "Get the Account screen summary for a patient",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.ACCESS_DENIED, ErrorCode.RESOURCE_NOT_FOUND})
  @GetMapping("/v1/patients/{patientId}/summary")
  public AccountSummaryResponse summary(
      @PathVariable UUID patientId, @AuthenticationPrincipal AuthenticatedUser user) {
    return summaries.summary(user.userId(), patientId);
  }
}
