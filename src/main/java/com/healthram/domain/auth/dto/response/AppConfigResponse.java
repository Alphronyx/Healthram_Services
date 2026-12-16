/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.response;

import com.healthram.domain.reference.dto.response.SupportContactResponse;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * What the apps need before sign-in, read from the server so that a change needs no app release:
 * the OTP rules for screens 1.2 to 1.4, the PIN rules, and the helpline.
 *
 * @param otp the OTP rules
 * @param deviceSignIn the PIN and fingerprint sign-in rules
 * @param supportPhone the patients' helpline; {@code null} when none is set up, and the app then
 *     hides the "Prefer to sign up by phone?" card
 */
public record AppConfigResponse(
    OtpPolicy otp, DeviceSignInPolicyResponse deviceSignIn, SupportContactResponse supportPhone) {

  /**
   * The OTP rules, for the texts and timers on screens 1.2 to 1.4.
   *
   * @param length digits in the OTP ("We will send a 6-digit OTP")
   * @param validitySeconds how long an OTP can be used
   * @param resendAfterSeconds how long before another OTP can be requested
   * @param maxAttempts wrong entries before sign-in pauses
   * @param lockoutMinutes how long sign-in pauses after too many wrong entries
   */
  public record OtpPolicy(
      @Schema(example = "6") int length,
      @Schema(example = "300") long validitySeconds,
      @Schema(example = "30") long resendAfterSeconds,
      @Schema(example = "3") int maxAttempts,
      @Schema(example = "15") long lockoutMinutes) {}
}
