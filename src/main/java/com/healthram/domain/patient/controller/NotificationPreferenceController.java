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
import com.healthram.domain.patient.dto.request.NotificationPreferenceRequest;
import com.healthram.domain.patient.dto.response.NotificationPreferenceResponse;
import com.healthram.domain.patient.service.NotificationPreferenceService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** Screen 5.4 Notifications. For consumers: the account must be linked to the patient. */
@Tag(name = "Notifications", description = "Where each kind of message is sent")
@RestController
@RequestMapping("/v1/patients/{patientId}/notification-preferences")
@RequiredArgsConstructor
@PreAuthorize("principal.consumer")
public class NotificationPreferenceController {

  private final NotificationPreferenceService preferences;

  /**
   * Returns the choices as they will be applied now. Needs the own login or VIEW.
   *
   * @param patientId the patient
   * @param user the signed-in consumer
   * @return the choices
   */
  @Operation(
      operationId = "getNotificationPreferences",
      summary = "Get where each kind of message is sent",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.ACCESS_DENIED, ErrorCode.RESOURCE_NOT_FOUND})
  @GetMapping
  public NotificationPreferenceResponse get(
      @PathVariable UUID patientId, @AuthenticationPrincipal AuthenticatedUser user) {
    return preferences.preferences(user.userId(), patientId);
  }

  /**
   * Changes the choices; only what is sent changes. Needs the own login or MANAGE_CONSENT.
   *
   * @param patientId the patient
   * @param changes the changes
   * @param user the signed-in consumer
   * @return the choices as now saved
   */
  @Operation(
      operationId = "updateNotificationPreferences",
      summary = "Change where messages are sent, backups and quiet hours",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.VALIDATION_FAILED,
    ErrorCode.NOTIFICATION_CONSENT_MISSING,
    ErrorCode.ACCESS_DENIED,
    ErrorCode.RESOURCE_NOT_FOUND
  })
  @PatchMapping
  public NotificationPreferenceResponse update(
      @PathVariable UUID patientId,
      @Valid @RequestBody NotificationPreferenceRequest changes,
      @AuthenticationPrincipal AuthenticatedUser user) {
    return preferences.update(user.userId(), patientId, changes);
  }
}
