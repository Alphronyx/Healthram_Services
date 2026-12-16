/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.web.ClientContext;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.domain.auth.dto.request.SendOtpRequest;
import com.healthram.domain.auth.dto.request.VerifyOtpRequest;
import com.healthram.domain.auth.dto.response.OtpSentResponse;
import com.healthram.domain.auth.dto.response.TokenResponse;
import com.healthram.domain.auth.service.ConsumerAuthService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** Consumer sign-in (patients and caregivers) with mobile number and SMS OTP. */
@Tag(name = "Auth – Consumer", description = "Patient and caregiver sign-in with mobile OTP")
@RestController
@RequestMapping("/v1/auth/otp")
@RequiredArgsConstructor
public class ConsumerAuthController {

  private final ConsumerAuthService consumerAuthService;

  /**
   * Sends a sign-in OTP by SMS. Answers the same for registered and new numbers.
   *
   * @param request the mobile number
   * @param httpRequest the HTTP request, for client details
   * @return where and until when the OTP was sent
   */
  @Operation(operationId = "sendSignInOtp", summary = "Send a sign-in OTP")
  @ApiErrors({
    ErrorCode.APP_NOT_VERIFIED,
    ErrorCode.OTP_RESEND_TOO_SOON,
    ErrorCode.OTP_LOCKED,
    ErrorCode.RATE_LIMITED,
    ErrorCode.SERVICE_UNAVAILABLE
  })
  @PostMapping
  public OtpSentResponse sendOtp(
      @Valid @RequestBody SendOtpRequest request, HttpServletRequest httpRequest) {
    return consumerAuthService.sendOtp(request, ClientContext.from(httpRequest));
  }

  /**
   * Verifies the OTP and signs in; the first sign-in with a number creates the account.
   *
   * @param request mobile number, OTP, language and device
   * @param httpRequest the HTTP request, for client details
   * @return tokens, whether the account is new, and where the app goes next
   */
  @Operation(
      operationId = "verifySignInOtp",
      summary = "Verify the OTP and sign in (creates the account on first sign-in)")
  @ApiErrors({
    ErrorCode.INVALID_OTP,
    ErrorCode.OTP_EXPIRED,
    ErrorCode.OTP_LOCKED,
    ErrorCode.ACCOUNT_DISABLED,
    ErrorCode.RATE_LIMITED
  })
  @PostMapping("/verify")
  public TokenResponse verifyOtp(
      @Valid @RequestBody VerifyOtpRequest request, HttpServletRequest httpRequest) {
    return consumerAuthService.verifyOtp(request, ClientContext.from(httpRequest));
  }
}
