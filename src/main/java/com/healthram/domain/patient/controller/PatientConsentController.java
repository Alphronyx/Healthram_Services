/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.controller;

import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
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
import com.healthram.common.web.ClientContext;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.config.openapi.OpenApiConfig;
import com.healthram.domain.consent.dto.response.PatientConsentsResponse;
import com.healthram.domain.consent.enums.ConsentKind;
import com.healthram.domain.patient.dto.request.ConsentChangeRequest;
import com.healthram.domain.patient.service.PatientConsentService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Account &gt; Privacy and my data: what the patient agreed to, and switches to change it. For the
 * patient's own login, or a login holding MANAGE_CONSENT for the patient.
 */
@Tag(name = "Patient consents", description = "Privacy and my data")
@RestController
@RequestMapping("/v1/patients/{patientId}/consents")
@RequiredArgsConstructor
@PreAuthorize("principal.consumer")
public class PatientConsentController {

  private final PatientConsentService consents;

  /**
   * Returns every purpose with its current decision, and the legal versions accepted.
   *
   * @param patientId the patient
   * @param user the signed-in consumer
   * @return the consents
   */
  @Operation(
      operationId = "getPatientConsents",
      summary = "Get a patient's consents",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.ACCESS_DENIED, ErrorCode.RESOURCE_NOT_FOUND})
  @GetMapping
  public PatientConsentsResponse get(
      @PathVariable UUID patientId, @AuthenticationPrincipal AuthenticatedUser user) {
    return consents.consents(user.userId(), patientId);
  }

  /**
   * Turns one purpose on or off, with effect at once: a new ledger row with the date, time and the
   * wording shown. Sending the current decision again changes nothing. A required purpose cannot be
   * turned off here (HRCNS004): the patient closes the account instead.
   *
   * @param patientId the patient
   * @param kind the purpose, for example {@code MARKETING}
   * @param change on or off
   * @param user the signed-in consumer
   * @param httpRequest the request, for the client IP address kept as evidence
   * @return the consents as now recorded
   */
  @Operation(
      operationId = "changePatientConsent",
      summary = "Turn one of a patient's consents on or off",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.VALIDATION_FAILED,
    ErrorCode.CONSENT_TEXT_OUTDATED,
    ErrorCode.REQUIRED_CONSENT_LOCKED,
    ErrorCode.ACCESS_DENIED,
    ErrorCode.RESOURCE_NOT_FOUND
  })
  @PutMapping("/{kind}")
  public PatientConsentsResponse change(
      @PathVariable UUID patientId,
      @Parameter(description = "A purpose of the consents step", example = "MARKETING")
          @PathVariable
          ConsentKind kind,
      @Valid @RequestBody ConsentChangeRequest change,
      @AuthenticationPrincipal AuthenticatedUser user,
      HttpServletRequest httpRequest) {
    return consents.change(user, patientId, kind, change, ClientContext.from(httpRequest));
  }
}
