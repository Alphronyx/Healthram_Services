/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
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
import com.healthram.domain.auth.dto.request.DeviceChallengeRequest;
import com.healthram.domain.auth.dto.request.DeviceSignInRequest;
import com.healthram.domain.auth.dto.request.EnableDeviceSignInRequest;
import com.healthram.domain.auth.dto.response.DeviceChallengeResponse;
import com.healthram.domain.auth.dto.response.DeviceSignInPolicyResponse;
import com.healthram.domain.auth.dto.response.DeviceSignInResponse;
import com.healthram.domain.auth.dto.response.TokenResponse;
import com.healthram.domain.auth.service.DeviceSignInService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * PIN, fingerprint and face sign-in on a phone that first signed in with an OTP (screen 1.3 "Keep
 * me signed in on this phone").
 *
 * <p>Order: OTP sign-in, then {@code POST /v1/auth/device-sign-in} once. Each later app start:
 * {@code /challenge}, sign it on the phone, then {@code /verify}.
 */
@Tag(
    name = "Auth – PIN and fingerprint",
    description = "Sign in again with a PIN, fingerprint or face on a phone set up for it")
@RestController
@RequestMapping("/v1/auth/device-sign-in")
@RequiredArgsConstructor
public class DeviceSignInController {

  private final DeviceSignInService deviceSignInService;

  /**
   * Returns the PIN rules: length, attempts and how long a phone stays signed in.
   *
   * @return the rules
   */
  @Operation(operationId = "getDeviceSignInPolicy", summary = "PIN rules for the set-up screen")
  @GetMapping("/policy")
  public DeviceSignInPolicyResponse policy() {
    return deviceSignInService.policy();
  }

  /**
   * Turns on PIN sign-in, and optionally fingerprint or face, on this phone. Only within a few
   * minutes of an OTP sign-in on it.
   *
   * @param user the signed-in consumer
   * @param request the PIN and the phone's public keys
   * @param httpRequest the HTTP request, for client details
   * @return the id the phone keeps
   */
  @Operation(
      operationId = "enableDeviceSignIn",
      summary = "Turn on PIN / fingerprint sign-in on this phone",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.WEAK_PIN,
    ErrorCode.VALIDATION_FAILED,
    ErrorCode.RECENT_SIGN_IN_REQUIRED,
    ErrorCode.ACCESS_DENIED
  })
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public DeviceSignInResponse enable(
      @AuthenticationPrincipal AuthenticatedUser user,
      @Valid @RequestBody EnableDeviceSignInRequest request,
      HttpServletRequest httpRequest) {
    return deviceSignInService.enable(user, request, ClientContext.from(httpRequest));
  }

  /**
   * Turns off PIN and fingerprint sign-in on this phone.
   *
   * @param user the signed-in user
   * @param httpRequest the HTTP request, for client details
   */
  @Operation(
      operationId = "disableDeviceSignIn",
      summary = "Turn off PIN / fingerprint sign-in on this phone",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @DeleteMapping
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void disable(
      @AuthenticationPrincipal AuthenticatedUser user, HttpServletRequest httpRequest) {
    deviceSignInService.disable(user, ClientContext.from(httpRequest));
  }

  /**
   * Returns a one-time challenge for the phone to sign.
   *
   * @param request the phone's sign-in id
   * @param httpRequest the HTTP request, for client details
   * @return the challenge
   */
  @Operation(operationId = "getDeviceSignInChallenge", summary = "Get a challenge to sign")
  @ApiErrors({ErrorCode.DEVICE_SIGN_IN_UNAVAILABLE, ErrorCode.RATE_LIMITED})
  @PostMapping("/challenge")
  public DeviceChallengeResponse challenge(
      @Valid @RequestBody DeviceChallengeRequest request, HttpServletRequest httpRequest) {
    return deviceSignInService.challenge(request, ClientContext.from(httpRequest));
  }

  /**
   * Signs in with the PIN or a fingerprint/face check and the phone's signature.
   *
   * @param request the signed challenge
   * @param httpRequest the HTTP request, for client details
   * @return tokens, as after an OTP sign-in
   */
  @Operation(operationId = "verifyDeviceSignIn", summary = "Sign in with PIN, fingerprint or face")
  @ApiErrors({
    ErrorCode.DEVICE_SIGN_IN_FAILED,
    ErrorCode.DEVICE_SIGN_IN_UNAVAILABLE,
    ErrorCode.DEVICE_CHALLENGE_INVALID,
    ErrorCode.ACCOUNT_DISABLED,
    ErrorCode.VALIDATION_FAILED,
    ErrorCode.RATE_LIMITED
  })
  @PostMapping("/verify")
  public TokenResponse verify(
      @Valid @RequestBody DeviceSignInRequest request, HttpServletRequest httpRequest) {
    return deviceSignInService.signIn(request, ClientContext.from(httpRequest));
  }
}
