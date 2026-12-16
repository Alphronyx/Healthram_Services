/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.controller;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.response.PageResponse;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.config.openapi.OpenApiConfig;
import com.healthram.domain.patient.dto.request.RecordCallRequest;
import com.healthram.domain.patient.dto.response.SupportCallbackDetail;
import com.healthram.domain.patient.dto.response.SupportCallbackResponse;
import com.healthram.domain.patient.enums.CallbackStatus;
import com.healthram.domain.patient.service.SupportCallbackService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * The support team's call-back worklist: patients who signed up where delivery has not started
 * (screen 1.9). Allowed with {@code support.callback.manage}.
 */
@Tag(name = "Admin – Support call-backs", description = "Patients support has to call")
@RestController
@RequestMapping("/v1/admin/support-callbacks")
@RequiredArgsConstructor
@PreAuthorize("@access.can(principal, 'support.callback.manage')")
public class AdminSupportCallbackController {

  private final SupportCallbackService callbacks;

  /**
   * Lists call-backs: open ones oldest first, closed ones most recently closed first.
   *
   * @param status open or closed
   * @param page the page, from 0
   * @param size the page size, at most 100
   * @return the page
   */
  @Operation(
      operationId = "listSupportCallbacks",
      summary = "List support call-backs",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.VALIDATION_FAILED, ErrorCode.ACCESS_DENIED})
  @GetMapping
  public PageResponse<SupportCallbackResponse> list(
      @RequestParam(defaultValue = "OPEN") CallbackStatus status,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return callbacks.list(status, page, size);
  }

  /**
   * Returns a call-back with its calls.
   *
   * @param id the call-back
   * @return the call-back
   */
  @Operation(
      operationId = "getSupportCallback",
      summary = "Get a support call-back",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.ACCESS_DENIED, ErrorCode.RESOURCE_NOT_FOUND})
  @GetMapping("/{id}")
  public SupportCallbackDetail get(@PathVariable UUID id) {
    return callbacks.get(id);
  }

  /**
   * Records a call. Reached, declined or wrong number closes the call-back; after 3 unanswered
   * calls it is closed as unreachable.
   *
   * @param id the call-back
   * @param request what happened
   * @param user the staff member
   * @return the call-back afterwards
   */
  @Operation(
      operationId = "recordSupportCall",
      summary = "Record a call made for a call-back",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.VALIDATION_FAILED,
    ErrorCode.ACCESS_DENIED,
    ErrorCode.RESOURCE_NOT_FOUND,
    ErrorCode.SUPPORT_CALLBACK_CLOSED
  })
  @PostMapping("/{id}/calls")
  public SupportCallbackDetail recordCall(
      @PathVariable UUID id,
      @Valid @RequestBody RecordCallRequest request,
      @AuthenticationPrincipal AuthenticatedUser user) {
    return callbacks.recordCall(id, request, user.userId());
  }
}
