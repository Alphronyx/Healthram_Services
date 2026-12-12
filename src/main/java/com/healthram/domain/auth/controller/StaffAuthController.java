/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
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
import com.healthram.domain.auth.dto.request.AcceptInvitationRequest;
import com.healthram.domain.auth.dto.request.ChangePasswordRequest;
import com.healthram.domain.auth.dto.request.StaffLoginRequest;
import com.healthram.domain.auth.dto.request.StaffMfaVerifyRequest;
import com.healthram.domain.auth.dto.response.MfaChallengeResponse;
import com.healthram.domain.auth.dto.response.TokenResponse;
import com.healthram.domain.auth.service.StaffAuthService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** Staff sign-in (password + authenticator app) and password change. */
@Tag(name = "Auth – Staff", description = "Staff sign-in with password and authenticator app (MFA)")
@RestController
@RequestMapping("/v1/auth/staff")
@RequiredArgsConstructor
public class StaffAuthController {

  private final StaffAuthService staffAuthService;

  /**
   * First step: checks e-mail and password. Returns a challenge for the authenticator code; on the
   * first sign-in, also the new authenticator secret to set up.
   *
   * @param request e-mail and password
   * @param httpRequest the HTTP request, for client details
   * @return the MFA challenge
   */
  @Operation(operationId = "staffLogin", summary = "Staff sign-in step 1: e-mail and password")
  @ApiErrors({
    ErrorCode.INVALID_CREDENTIALS,
    ErrorCode.ACCOUNT_DISABLED,
    ErrorCode.ACCOUNT_NOT_ACTIVE,
    ErrorCode.RATE_LIMITED
  })
  @PostMapping("/login")
  public MfaChallengeResponse login(
      @Valid @RequestBody StaffLoginRequest request, HttpServletRequest httpRequest) {
    return staffAuthService.login(request, ClientContext.from(httpRequest));
  }

  /**
   * Uses an invitation link: the staff member sets their own password, then sets up the
   * authenticator with {@code /login/verify}.
   *
   * @param request the token from the link and the new password
   * @param httpRequest the HTTP request, for client details
   * @return the authenticator set-up challenge
   */
  @Operation(
      operationId = "acceptStaffInvitation",
      summary = "Set your password from an invitation link (first sign-in or access reset)")
  @ApiErrors({
    ErrorCode.INVITATION_INVALID,
    ErrorCode.PASSWORD_POLICY_VIOLATION,
    ErrorCode.RATE_LIMITED
  })
  @PostMapping("/invitation/accept")
  public MfaChallengeResponse acceptInvitation(
      @Valid @RequestBody AcceptInvitationRequest request, HttpServletRequest httpRequest) {
    return staffAuthService.acceptInvitation(request, ClientContext.from(httpRequest));
  }

  /**
   * Second step: checks the OTP and signs the staff member in.
   *
   * @param request challenge id, authenticator code and device
   * @param httpRequest the HTTP request, for client details
   * @return the session tokens
   */
  @Operation(
      operationId = "verifyStaffMfa",
      summary = "Staff sign-in step 2: authenticator code (also completes first-time set-up)")
  @ApiErrors({
    ErrorCode.MFA_CHALLENGE_INVALID,
    ErrorCode.INVALID_MFA_CODE,
    ErrorCode.ACCOUNT_DISABLED,
    ErrorCode.RATE_LIMITED
  })
  @PostMapping("/login/verify")
  public TokenResponse verifyMfa(
      @Valid @RequestBody StaffMfaVerifyRequest request, HttpServletRequest httpRequest) {
    return staffAuthService.verifyMfa(request, ClientContext.from(httpRequest));
  }

  /**
   * Changes the caller's password and signs out their other sessions.
   *
   * @param user the authenticated staff member
   * @param request current and new password
   * @param httpRequest the HTTP request, for client details
   */
  @Operation(
      operationId = "changeStaffPassword",
      summary = "Change own password",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.INVALID_CREDENTIALS, ErrorCode.PASSWORD_POLICY_VIOLATION})
  @PostMapping("/password")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void changePassword(
      @AuthenticationPrincipal AuthenticatedUser user,
      @Valid @RequestBody ChangePasswordRequest request,
      HttpServletRequest httpRequest) {
    staffAuthService.changePassword(user, request, ClientContext.from(httpRequest));
  }
}
