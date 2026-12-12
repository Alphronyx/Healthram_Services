/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.healthram.domain.auth.enums.DevicePlatform;
import com.healthram.domain.auth.model.SessionView;

/**
 * A signed-in device, as shown in "signed-in devices".
 *
 * @param sessionId the session id; use it to sign that device out
 * @param platform the device's platform, if known
 * @param deviceLabel the device's name, if known
 * @param signedInAt when the user signed in on it
 * @param lastActiveAt when it last refreshed its tokens
 * @param expiresAt when the session ends at the latest
 * @param current {@code true} for the session making this request
 */
public record SessionResponse(
    UUID sessionId,
    DevicePlatform platform,
    String deviceLabel,
    Instant signedInAt,
    Instant lastActiveAt,
    Instant expiresAt,
    boolean current) {

  /**
   * Creates the response.
   *
   * @param view the session
   * @param currentSessionId the caller's session id
   * @return the response
   */
  public static SessionResponse from(SessionView view, String currentSessionId) {
    return new SessionResponse(
        view.sessionId(),
        view.platform(),
        view.deviceLabel(),
        view.signedInAt(),
        view.lastActiveAt(),
        view.expiresAt(),
        view.sessionId().toString().equals(currentSessionId));
  }
}
