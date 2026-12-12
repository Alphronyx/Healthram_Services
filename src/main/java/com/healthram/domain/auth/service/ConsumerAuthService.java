/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import com.healthram.common.exception.HealthRamException;
import com.healthram.common.exception.RateLimitExceededException;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.dto.request.SendOtpRequest;
import com.healthram.domain.auth.dto.request.VerifyOtpRequest;
import com.healthram.domain.auth.dto.response.OtpSentResponse;
import com.healthram.domain.auth.dto.response.TokenResponse;

/**
 * Consumer sign-in (patients and caregivers): mobile number and SMS OTP. The first sign-in with a
 * number creates the account; there is no separate registration.
 */
public interface ConsumerAuthService {

  /**
   * Sends a sign-in OTP. The response is the same whether or not an account exists, so that the
   * endpoint cannot be used to find out who is registered.
   *
   * @param request the mobile number
   * @param client the client
   * @return where and until when the OTP was sent
   * @throws RateLimitExceededException with {@code OTP_LOCKED}, {@code OTP_RESEND_TOO_SOON} or
   *     {@code RATE_LIMITED}
   */
  OtpSentResponse sendOtp(SendOtpRequest request, ClientContext client);

  /**
   * Verifies the OTP and signs the user in, creating the account on first sign-in.
   *
   * @param request mobile number, OTP and device
   * @param client the client
   * @return the tokens, whether the account is new and where the app goes next
   * @throws HealthRamException with {@code INVALID_OTP}, {@code OTP_EXPIRED} or {@code
   *     ACCOUNT_DISABLED}
   * @throws RateLimitExceededException with {@code OTP_LOCKED} or {@code RATE_LIMITED}
   */
  TokenResponse verifyOtp(VerifyOtpRequest request, ClientContext client);
}
