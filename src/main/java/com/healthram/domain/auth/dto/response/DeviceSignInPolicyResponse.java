/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.response;

/**
 * The rules the app shows when the person sets up a PIN.
 *
 * @param pinLength how many digits a PIN has
 * @param maxFailedAttempts wrong PINs before the phone needs an OTP again
 * @param lifetimeDays days the phone stays signed in before an OTP is needed again
 */
public record DeviceSignInPolicyResponse(int pinLength, int maxFailedAttempts, long lifetimeDays) {}
