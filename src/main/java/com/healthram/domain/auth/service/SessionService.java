/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import java.util.List;
import java.util.UUID;

import com.healthram.common.exception.HealthRamException;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.security.Realm;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.model.DeviceInfo;
import com.healthram.domain.auth.model.IssuedTokens;
import com.healthram.domain.auth.model.SessionView;

/**
 * Server-side sessions ({@code identity.session}) and the tokens that carry them.
 *
 * <p>Lifetimes come from {@code healthram.auth.sessions.<realm>}: the access token, the idle
 * timeout (no refresh for this long ends the session) and the absolute timeout.
 */
public interface SessionService {

  /**
   * Starts a session after a completed sign-in, in the caller's transaction if there is one.
   *
   * @param userId the account
   * @param realm the account's realm
   * @param device the device, or {@code null} if the client did not identify one
   * @param client the client
   * @return the first tokens
   */
  IssuedTokens start(UUID userId, Realm realm, DeviceInfo device, ClientContext client);

  /**
   * Exchanges a refresh token for new tokens. The presented token stops working; presenting it
   * again ends the session.
   *
   * @param refreshToken the refresh token
   * @param client the client
   * @return the new tokens
   * @throws HealthRamException with {@code INVALID_REFRESH_TOKEN}
   */
  IssuedTokens refresh(String refreshToken, ClientContext client);

  /**
   * Ends the caller's current session.
   *
   * @param user the signed-in user
   * @param client the client
   */
  void logout(AuthenticatedUser user, ClientContext client);

  /**
   * Ends every session of an account, optionally keeping one.
   *
   * @param userId the account
   * @param keepSessionId a session to keep, or {@code null}
   * @param reason why, stored with each session
   * @param client the client, or {@code null} for system actions
   * @return how many sessions were ended
   */
  int revokeAll(UUID userId, UUID keepSessionId, String reason, ClientContext client);

  /**
   * Ends one of the caller's sessions, for example a lost phone.
   *
   * @param user the signed-in user
   * @param sessionId the session to end
   * @param client the client
   * @throws HealthRamException with {@code RESOURCE_NOT_FOUND} if it is not one of theirs
   */
  void revoke(AuthenticatedUser user, UUID sessionId, ClientContext client);

  /**
   * Lists the caller's signed-in devices.
   *
   * @param user the signed-in user
   * @return the live sessions, most recent first
   */
  List<SessionView> list(AuthenticatedUser user);

  /**
   * Reports whether a session is live and its account active; checked on every request.
   *
   * @param sessionId the session id from the token
   * @return {@code true} if the request may proceed
   */
  boolean isActive(String sessionId);
}
