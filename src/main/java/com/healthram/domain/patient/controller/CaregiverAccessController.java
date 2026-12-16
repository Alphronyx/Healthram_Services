/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.config.openapi.OpenApiConfig;
import com.healthram.domain.patient.dto.request.WithdrawAccessRequest;
import com.healthram.domain.patient.dto.response.CaregiverResponse;
import com.healthram.domain.patient.service.CaregiverAccessService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** "Caregiver access" on screen 5.5: who else may act for the patient. */
@Tag(name = "Privacy and my data", description = "Consents, caregivers and data requests")
@RestController
@RequestMapping("/v1/patients/{patientId}/caregivers")
@RequiredArgsConstructor
@PreAuthorize("principal.consumer")
public class CaregiverAccessController {

  private final CaregiverAccessService caregivers;

  /**
   * Lists the accounts, other than the patient's own login, that may act for the patient. Needs the
   * own login or MANAGE_CONSENT.
   *
   * @param patientId the patient
   * @param user the signed-in consumer
   * @return the caregivers
   */
  @Operation(
      operationId = "listCaregivers",
      summary = "List who else may act for a patient",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.ACCESS_DENIED, ErrorCode.RESOURCE_NOT_FOUND})
  @GetMapping
  public List<CaregiverResponse> list(
      @PathVariable UUID patientId, @AuthenticationPrincipal AuthenticatedUser user) {
    return caregivers.list(user.userId(), patientId);
  }

  /**
   * Withdraws an account's access. A caregiver may withdraw their own; withdrawing someone else's
   * needs the own login or MANAGE_CONSENT.
   *
   * @param patientId the patient
   * @param accountId the caregiver's account
   * @param request why; optional
   * @param user the signed-in consumer
   */
  @Operation(
      operationId = "withdrawCaregiver",
      summary = "Withdraw a caregiver's access",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.VALIDATION_FAILED,
    ErrorCode.LAST_MANAGER_LINK,
    ErrorCode.ACCESS_DENIED,
    ErrorCode.RESOURCE_NOT_FOUND
  })
  @PostMapping("/{accountId}/withdraw")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void withdraw(
      @PathVariable UUID patientId,
      @PathVariable UUID accountId,
      @Valid @RequestBody(required = false) WithdrawAccessRequest request,
      @AuthenticationPrincipal AuthenticatedUser user) {
    caregivers.withdraw(
        user.userId(), patientId, accountId, request == null ? null : request.reason());
  }
}
