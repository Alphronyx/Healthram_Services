/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.model;

import java.time.Instant;
import java.util.UUID;

import com.healthram.domain.auth.enums.DevicePlatform;

/**
 * A live session as listed on the "signed-in devices" screen (5.6).
 *
 * @param sessionId the session id
 * @param platform the device platform, or {@code null} if the client sent no device details
 * @param deviceLabel the device name, or {@code null}
 * @param signedInAt when the session started
 * @param lastActiveAt when the session was last refreshed
 * @param expiresAt when the session ends at the latest
 */
public record SessionView(
    UUID sessionId,
    DevicePlatform platform,
    String deviceLabel,
    Instant signedInAt,
    Instant lastActiveAt,
    Instant expiresAt) {}
