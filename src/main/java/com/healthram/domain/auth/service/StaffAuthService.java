/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import com.healthram.common.exception.HealthRamException;
import com.healthram.common.exception.RateLimitExceededException;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.dto.request.AcceptInvitationRequest;
import com.healthram.domain.auth.dto.request.ChangePasswordRequest;
import com.healthram.domain.auth.dto.request.StaffLoginRequest;
import com.healthram.domain.auth.dto.request.StaffMfaVerifyRequest;
import com.healthram.domain.auth.dto.response.MfaChallengeResponse;
import com.healthram.domain.auth.dto.response.TokenResponse;

/**
 * Staff sign-in with two factors: password, then an OTP sent to the staff member's registered
 * mobile. Multi-factor authentication for workforce access to health data is expected by the HIPAA
 * Security Rule update proposed in 2025 and by ABDM guidance.
 */
public interface StaffAuthService {

  /**
   * Verifies e-mail and password and sends the second-factor OTP.
   *
   * <p>Unknown, disabled and locked accounts all get {@code INVALID_CREDENTIALS} after the same
   * amount of work, so the endpoint does not reveal which accounts exist.
   *
   * @param request the request
   * @param client the client
   * @return the MFA challenge to complete with {@link #verifyMfa}
   * @throws HealthRamException with {@code INVALID_CREDENTIALS}
   * @throws RateLimitExceededException if a rate limit applies
   */
  MfaChallengeResponse login(StaffLoginRequest request, ClientContext client);

  /**
   * Uses an invitation link: sets the staff member's own password and starts the authenticator
   * set-up, which {@link #verifyMfa} completes. The link works once.
   *
   * @param request the token and the new password
   * @param client the client
   * @return the authenticator set-up challenge
   * @throws com.healthram.common.exception.HealthRamException with {@code INVITATION_INVALID},
   *     {@code PASSWORD_POLICY_VIOLATION} or {@code RATE_LIMITED}
   */
  MfaChallengeResponse acceptInvitation(AcceptInvitationRequest request, ClientContext client);

  /**
   * Verifies the second-factor OTP and starts a session.
   *
   * @param request the request
   * @param client the client
   * @return the session tokens
   * @throws HealthRamException with {@code MFA_CHALLENGE_INVALID}, {@code INVALID_OTP}, {@code
   *     OTP_EXPIRED} or {@code ACCOUNT_DISABLED}
   * @throws RateLimitExceededException if a rate limit or lock applies
   */
  TokenResponse verifyMfa(StaffMfaVerifyRequest request, ClientContext client);

  /**
   * Changes the caller's password and signs out all of their other sessions.
   *
   * @param user the authenticated staff member
   * @param request the request
   * @param client the client
   * @throws HealthRamException with {@code INVALID_CREDENTIALS}, {@code PASSWORD_POLICY_VIOLATION}
   *     or {@code ACCESS_DENIED}
   */
  void changePassword(AuthenticatedUser user, ChangePasswordRequest request, ClientContext client);
}
