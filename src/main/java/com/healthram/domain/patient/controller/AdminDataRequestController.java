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
import com.healthram.domain.patient.dto.request.CloseDataRequestRequest;
import com.healthram.domain.patient.dto.response.DataRequestAdminResponse;
import com.healthram.domain.patient.dto.response.DataRequestResponse;
import com.healthram.domain.patient.enums.DataRequestStatus;
import com.healthram.domain.patient.service.DataRequestService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * The compliance team's worklist of download, correction and deletion requests (screen 5.5).
 * Allowed with {@code compliance.data_request.manage}.
 */
@Tag(name = "Admin – Data requests", description = "Patients' privacy requests")
@RestController
@RequestMapping("/v1/admin/data-requests")
@RequiredArgsConstructor
@PreAuthorize("@access.can(principal, 'compliance.data_request.manage')")
public class AdminDataRequestController {

  private final DataRequestService requests;

  /**
   * Lists requests: open ones due soonest first, closed ones most recently closed first.
   *
   * @param status the status
   * @param page the page, from 0
   * @param size the page size, at most 100
   * @return the page
   */
  @Operation(
      operationId = "listDataRequests",
      summary = "List patients' data requests",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.VALIDATION_FAILED, ErrorCode.ACCESS_DENIED})
  @GetMapping
  public PageResponse<DataRequestAdminResponse> list(
      @RequestParam(defaultValue = "OPEN") DataRequestStatus status,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return requests.list(status, page, size);
  }

  /**
   * Completes or rejects a request.
   *
   * @param id the request
   * @param close the outcome and resolution
   * @param user the signed-in staff member
   * @return the request, now closed
   */
  @Operation(
      operationId = "closeDataRequest",
      summary = "Complete or reject a data request",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.VALIDATION_FAILED,
    ErrorCode.DATA_REQUEST_CLOSED,
    ErrorCode.ACCESS_DENIED,
    ErrorCode.RESOURCE_NOT_FOUND
  })
  @PostMapping("/{id}/close")
  public DataRequestResponse close(
      @PathVariable UUID id,
      @Valid @RequestBody CloseDataRequestRequest close,
      @AuthenticationPrincipal AuthenticatedUser user) {
    return requests.close(id, close, user.userId());
  }
}
