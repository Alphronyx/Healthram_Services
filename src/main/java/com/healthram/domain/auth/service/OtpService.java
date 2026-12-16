/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import java.util.UUID;

import com.healthram.common.exception.HealthRamException;
import com.healthram.common.exception.RateLimitExceededException;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.enums.OtpPurpose;
import com.healthram.domain.auth.model.OtpDispatch;

/**
 * Issues and verifies one-time passwords sent by SMS.
 *
 * <p>Controls: OTPs are random, single-use and short-lived; they are stored only as keyed hashes;
 * comparison is constant-time; resends are throttled; and too many wrong codes lock OTP entry for
 * the mobile number, however many new codes are requested.
 */
public interface OtpService {

  /**
   * Generates an OTP and sends it by SMS. A new OTP replaces any earlier one for the same number
   * and purpose.
   *
   * @param purpose what the OTP is for
   * @param mobileE164 the recipient's mobile number in E.164 form
   * @param userId the account the OTP belongs to, if known
   * @param languageCode the language of the SMS; English if {@code null} or not offered
   * @param client the requesting client
   * @return where and until when the OTP was sent
   * @throws RateLimitExceededException with {@code OTP_LOCKED}, {@code OTP_RESEND_TOO_SOON} or
   *     {@code RATE_LIMITED}
   * @throws HealthRamException with {@code SERVICE_UNAVAILABLE} if the SMS cannot be sent
   */
  OtpDispatch issue(
      OtpPurpose purpose,
      String mobileE164,
      UUID userId,
      String languageCode,
      ClientContext client);

  /**
   * Verifies and consumes the latest OTP sent to a number. Returns normally only if the OTP is
   * correct; it can then never be used again.
   *
   * @param purpose what the OTP is for
   * @param mobileE164 the number the OTP was sent to
   * @param otp the OTP entered by the user
   * @param client the requesting client
   * @return the {@code identity.otp_challenge} that was verified, kept as evidence (for example of
   *     a family member's consent)
   * @throws HealthRamException with {@code INVALID_OTP} or {@code OTP_EXPIRED}
   * @throws RateLimitExceededException with {@code OTP_LOCKED} or {@code RATE_LIMITED}
   */
  UUID verify(OtpPurpose purpose, String mobileE164, String otp, ClientContext client);
}
