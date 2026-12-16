/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import com.healthram.common.exception.HealthRamException;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.dto.request.AppAttestKeyRequest;
import com.healthram.domain.auth.dto.request.AttestationRequest;
import com.healthram.domain.auth.dto.response.AttestationChallengeResponse;

/**
 * Proof that a request to send a sign-in OTP comes from the genuine app on a real phone, or from a
 * person on the website (anti SMS-pumping). See {@code docs/backend-design/app-attestation.md}.
 */
public interface AttestationService {

  /**
   * Issues a one-time challenge for a proof.
   *
   * @param client the requesting client
   * @return the challenge
   * @throws com.healthram.common.exception.RateLimitExceededException with {@code RATE_LIMITED}
   */
  AttestationChallengeResponse challenge(ClientContext client);

  /**
   * Registers an iPhone app installation's App Attest key.
   *
   * @param request the key id, attestation and challenge
   * @param client the requesting client
   * @throws HealthRamException with {@code APP_NOT_VERIFIED} if the attestation is not valid
   */
  void registerAppleKey(AppAttestKeyRequest request, ClientContext client);

  /**
   * Checks the proof sent with a "send OTP" request, according to {@code ATTESTATION_MODE}: off,
   * monitor (record only) or enforce. The challenge is used up.
   *
   * @param attestation the proof, or {@code null}
   * @param mobileE164 the number the OTP is for
   * @param client the requesting client
   * @throws HealthRamException with {@code APP_NOT_VERIFIED} in enforce mode, if the proof is
   *     missing or not valid
   */
  void check(AttestationRequest attestation, String mobileE164, ClientContext client);
}
