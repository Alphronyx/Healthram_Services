/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import com.healthram.common.exception.HealthRamException;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.dto.request.DeviceChallengeRequest;
import com.healthram.domain.auth.dto.request.DeviceSignInRequest;
import com.healthram.domain.auth.dto.request.EnableDeviceSignInRequest;
import com.healthram.domain.auth.dto.response.DeviceChallengeResponse;
import com.healthram.domain.auth.dto.response.DeviceSignInPolicyResponse;
import com.healthram.domain.auth.dto.response.DeviceSignInResponse;
import com.healthram.domain.auth.dto.response.TokenResponse;

/**
 * PIN, fingerprint and face sign-in on a phone that first signed in with an OTP (screen 1.3 "Keep
 * me signed in on this phone").
 *
 * <p>The phone holds a key pair in its secure hardware. Every sign-in signs a one-time challenge,
 * so the PIN works only on that phone. Wrong PINs are counted on the server; at the limit, the
 * phone needs an OTP again.
 */
public interface DeviceSignInService {

  /**
   * Returns the PIN rules the app shows.
   *
   * @return the rules
   */
  DeviceSignInPolicyResponse policy();

  /**
   * Turns on PIN sign-in (and optionally fingerprint or face) on the phone of the current session.
   * Replaces an earlier set-up on that phone.
   *
   * @param user the signed-in consumer; the session must be a recent OTP sign-in from a phone
   * @param request the PIN and public keys
   * @param client the client
   * @return the id the phone keeps
   * @throws HealthRamException with {@code WEAK_PIN}, {@code VALIDATION_FAILED}, {@code
   *     RECENT_SIGN_IN_REQUIRED} or {@code ACCESS_DENIED}
   */
  DeviceSignInResponse enable(
      AuthenticatedUser user, EnableDeviceSignInRequest request, ClientContext client);

  /**
   * Turns off PIN and fingerprint sign-in on the phone of the current session.
   *
   * @param user the signed-in user
   * @param client the client
   */
  void disable(AuthenticatedUser user, ClientContext client);

  /**
   * Issues a one-time challenge for the phone to sign.
   *
   * @param request the phone's sign-in id
   * @param client the client
   * @return the challenge
   * @throws HealthRamException with {@code DEVICE_SIGN_IN_UNAVAILABLE} or {@code RATE_LIMITED}
   */
  DeviceChallengeResponse challenge(DeviceChallengeRequest request, ClientContext client);

  /**
   * Signs in with the PIN or a fingerprint/face check, and the phone's signature.
   *
   * @param request the signed challenge
   * @param client the client
   * @return tokens, as after an OTP sign-in
   * @throws HealthRamException with {@code DEVICE_SIGN_IN_FAILED}, {@code
   *     DEVICE_SIGN_IN_UNAVAILABLE}, {@code DEVICE_CHALLENGE_INVALID}, {@code ACCOUNT_DISABLED} or
   *     {@code RATE_LIMITED}
   */
  TokenResponse signIn(DeviceSignInRequest request, ClientContext client);
}
