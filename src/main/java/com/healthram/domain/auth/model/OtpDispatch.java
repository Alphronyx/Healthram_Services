/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.model;

import java.time.Duration;
import java.time.Instant;

/**
 * Result of sending an OTP.
 *
 * @param maskedMobile the recipient, masked for display
 * @param expiresAt when the OTP expires
 * @param validFor how long the OTP is valid from now
 * @param resendAfter how long until another OTP may be requested
 */
public record OtpDispatch(
    String maskedMobile, Instant expiresAt, Duration validFor, Duration resendAfter) {}
