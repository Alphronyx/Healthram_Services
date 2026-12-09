/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.controller;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.constant.AppConstants;
import com.healthram.common.response.ApiResponse;
import com.healthram.domain.auth.dto.request.SendOtpRequest;
import com.healthram.domain.auth.dto.request.VerifyOtpRequest;
import com.healthram.domain.auth.dto.response.AuthTokenResponse;
import com.healthram.domain.auth.service.AuthService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Authentication endpoints – exempted from JWT authentication.
 *
 * <p>All endpoints under {@code /v1/auth/**} are listed in {@code
 * healthram.security.exempted-urls}.
 */
@RestController
@RequestMapping(AppConstants.API_V1 + "/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "OTP-based sign-in and token management")
@SecurityRequirements // No auth required for these endpoints
public class AuthController {

  private final AuthService authService;

  @PostMapping("/send-otp")
  @Operation(
      summary = "Send OTP",
      description = "Sends a 6-digit OTP to the patient's mobile number via SMS")
  public ResponseEntity<ApiResponse<Void>> sendOtp(@Valid @RequestBody SendOtpRequest request) {
    authService.sendOtp(request);
    return ResponseEntity.ok(ApiResponse.ok("OTP sent successfully. Valid for 5 minutes.", null));
  }

  @PostMapping("/verify-otp")
  @Operation(
      summary = "Verify OTP and obtain JWT",
      description =
          "Verifies the OTP and returns a signed JWT. "
              + "On first login, isNewPatient=true – navigate patient to profile setup.")
  public ResponseEntity<ApiResponse<AuthTokenResponse>> verifyOtp(
      @Valid @RequestBody VerifyOtpRequest request) {
    var result = authService.verifyOtp(request);
    return ResponseEntity.ok(ApiResponse.ok("OTP verified successfully", result));
  }
}
