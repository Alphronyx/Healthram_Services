/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.web.ClientContext;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.config.openapi.OpenApiConfig;
import com.healthram.domain.pharmacy.dto.request.PharmacyApplicationRequest;
import com.healthram.domain.pharmacy.dto.response.PharmacyApplicationResponse;
import com.healthram.domain.pharmacy.service.PharmacyOnboardingService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Admin console, pharmacies (9.4): operations registers a pharmacy that wants to join, which
 * creates its owner's account. Needs {@code ops.pharmacy.approve} (operations and administrators).
 */
@Tag(name = "Admin – Pharmacies", description = "Pharmacy applications and their owners")
@RestController
@RequestMapping("/v1/admin/pharmacies")
@RequiredArgsConstructor
@PreAuthorize("@access.can(principal, 'ops.pharmacy.approve')")
public class PharmacyApplicationController {

  private final PharmacyOnboardingService onboardingService;

  /**
   * Creates a pharmacy application and invites its owner.
   *
   * @param request the pharmacy and its owner
   * @param actor the signed-in operations user
   * @param httpRequest the HTTP request, for client details
   * @return the application, with the owner's pending account
   */
  @Operation(
      operationId = "createPharmacyApplication",
      summary = "Register a pharmacy and invite its owner",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.ACCESS_DENIED,
    ErrorCode.PINCODE_NOT_SERVICEABLE,
    ErrorCode.STAFF_ACCOUNT_EXISTS
  })
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public PharmacyApplicationResponse apply(
      @Valid @RequestBody PharmacyApplicationRequest request,
      @AuthenticationPrincipal AuthenticatedUser actor,
      HttpServletRequest httpRequest) {
    return onboardingService.apply(request, actor, ClientContext.from(httpRequest));
  }
}
