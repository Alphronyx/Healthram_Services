/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.response;

import java.time.Instant;

import com.healthram.domain.auth.model.OtpDispatch;

/**
 * Confirms that an OTP was sent.
 *
 * @param maskedMobile where it was sent, for example {@code +91******3210}
 * @param expiresAt when the OTP expires
 * @param resendAfterSeconds seconds before another OTP may be requested
 */
public record OtpSentResponse(String maskedMobile, Instant expiresAt, long resendAfterSeconds) {

  /**
   * Creates the response from a dispatch result.
   *
   * @param dispatch the dispatch result
   * @return the response
   */
  public static OtpSentResponse from(OtpDispatch dispatch) {
    return new OtpSentResponse(
        dispatch.maskedMobile(), dispatch.expiresAt(), dispatch.resendAfter().toSeconds());
  }
}
