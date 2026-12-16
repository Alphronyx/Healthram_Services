/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.controller;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.config.openapi.OpenApiConfig;
import com.healthram.domain.auth.dto.request.UpdateAccountRequest;
import com.healthram.domain.auth.dto.response.MeResponse;
import com.healthram.domain.auth.service.AccountService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** The signed-in account. */
@Tag(name = "Account", description = "The signed-in account")
@RestController
@RequiredArgsConstructor
public class AccountController {

  private final AccountService accountService;

  /**
   * Returns the caller's account. Apps call it after sign-in to decide what to show.
   *
   * @param user the authenticated user
   * @return the account, its roles and, for consumers, the patients it may act for
   */
  @Operation(
      operationId = "getMe",
      summary = "Get the signed-in account",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors(ErrorCode.ACCOUNT_NOT_FOUND)
  @GetMapping("/v1/me")
  public MeResponse me(@AuthenticationPrincipal AuthenticatedUser user) {
    return accountService.me(user);
  }

  /**
   * Changes the account holder's own name, for an account that only manages family members. An
   * account with its own profile changes its name on that profile ({@code PATCH
   * /v1/patients/{id}/profile}); the account follows.
   *
   * @param request the new name
   * @param user the signed-in consumer
   * @return the account afterwards
   */
  @Operation(
      operationId = "updateMe",
      summary = "Change the account holder's name",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.VALIDATION_FAILED,
    ErrorCode.ACCESS_DENIED,
    ErrorCode.ACCOUNT_NOT_FOUND,
    ErrorCode.ACCOUNT_NAME_FROM_PROFILE
  })
  @PreAuthorize("principal.consumer")
  @PatchMapping("/v1/me")
  public MeResponse update(
      @Valid @RequestBody UpdateAccountRequest request,
      @AuthenticationPrincipal AuthenticatedUser user) {
    return accountService.rename(user, request);
  }
}
