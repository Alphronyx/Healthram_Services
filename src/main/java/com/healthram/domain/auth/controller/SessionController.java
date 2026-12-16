/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.controller;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.web.ClientContext;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.config.openapi.OpenApiConfig;
import com.healthram.domain.auth.dto.request.RefreshTokenRequest;
import com.healthram.domain.auth.dto.response.SessionResponse;
import com.healthram.domain.auth.dto.response.TokenResponse;
import com.healthram.domain.auth.service.SessionService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** Token refresh, sign-out and signed-in devices, for consumers and staff alike. */
@Tag(name = "Auth – Session", description = "Token refresh, sign-out and signed-in devices")
@RestController
@RequiredArgsConstructor
public class SessionController {

  /** Reason stored on sessions ended by "sign out of all devices". */
  static final String SIGN_OUT_EVERYWHERE = "sign_out_everywhere";

  /** Why sessions end on "Sign out of all other devices" (5.6). */
  static final String SIGN_OUT_OTHERS = "sign_out_others";

  private final SessionService sessionService;
  private final Clock clock;

  /**
   * Exchanges a refresh token for new tokens. The old refresh token stops working; presenting it
   * again ends the session.
   *
   * @param request the refresh token
   * @param httpRequest the HTTP request, for client details
   * @return the new tokens
   */
  @Operation(
      operationId = "refreshToken",
      summary = "Refresh the access token (rotates the refresh token)")
  @ApiErrors({ErrorCode.INVALID_REFRESH_TOKEN, ErrorCode.RATE_LIMITED})
  @PostMapping("/v1/auth/token/refresh")
  public TokenResponse refresh(
      @Valid @RequestBody RefreshTokenRequest request, HttpServletRequest httpRequest) {
    var tokens = sessionService.refresh(request.refreshToken(), ClientContext.from(httpRequest));
    return TokenResponse.from(tokens, clock.instant());
  }

  /**
   * Signs out of the current session.
   *
   * @param user the authenticated user
   * @param httpRequest the HTTP request, for client details
   */
  @Operation(
      operationId = "logout",
      summary = "Sign out of this device",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @PostMapping("/v1/auth/logout")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void logout(
      @AuthenticationPrincipal AuthenticatedUser user, HttpServletRequest httpRequest) {
    sessionService.logout(user, ClientContext.from(httpRequest));
  }

  /**
   * Signs out of every session of the caller, on every device, this one included.
   *
   * @param user the authenticated user
   * @param httpRequest the HTTP request, for client details
   */
  @Operation(
      operationId = "logoutAll",
      summary = "Sign out of all devices",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @PostMapping("/v1/auth/logout-all")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void logoutAll(
      @AuthenticationPrincipal AuthenticatedUser user, HttpServletRequest httpRequest) {
    sessionService.revokeAll(
        user.userId(), null, SIGN_OUT_EVERYWHERE, ClientContext.from(httpRequest));
  }

  /**
   * Signs out of every other device, keeping this one ("Sign out of all other devices", 5.6).
   *
   * @param user the authenticated user
   * @param httpRequest the HTTP request, for client details
   */
  @Operation(
      operationId = "signOutOtherSessions",
      summary = "Sign out of all other devices",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @PostMapping("/v1/me/sessions/sign-out-others")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void signOutOthers(
      @AuthenticationPrincipal AuthenticatedUser user, HttpServletRequest httpRequest) {
    sessionService.revokeAll(
        user.userId(),
        UUID.fromString(user.sessionId()),
        SIGN_OUT_OTHERS,
        ClientContext.from(httpRequest));
  }

  /**
   * Lists the caller's signed-in devices.
   *
   * @param user the authenticated user
   * @return the live sessions, most recent first; {@code current} marks this one
   */
  @Operation(
      operationId = "listSessions",
      summary = "List signed-in devices",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @GetMapping("/v1/me/sessions")
  public List<SessionResponse> sessions(@AuthenticationPrincipal AuthenticatedUser user) {
    return sessionService.list(user).stream()
        .map(view -> SessionResponse.from(view, user.sessionId()))
        .toList();
  }

  /**
   * Signs one of the caller's devices out, for example a lost phone.
   *
   * @param user the authenticated user
   * @param sessionId the session to end
   * @param httpRequest the HTTP request, for client details
   */
  @Operation(
      operationId = "revokeSession",
      summary = "Sign out one device",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors(ErrorCode.RESOURCE_NOT_FOUND)
  @DeleteMapping("/v1/me/sessions/{sessionId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void revoke(
      @AuthenticationPrincipal AuthenticatedUser user,
      @PathVariable UUID sessionId,
      HttpServletRequest httpRequest) {
    sessionService.revoke(user, sessionId, ClientContext.from(httpRequest));
  }
}
