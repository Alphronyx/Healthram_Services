/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.model;

import com.healthram.domain.auth.enums.DevicePlatform;

/**
 * The device a sign-in comes from, as reported by the client.
 *
 * @param platform android, ios or web
 * @param installationId a random id the app generates once per installation and keeps; stored only
 *     as a hash
 * @param label a name the user recognises, for example {@code Redmi Note 13}; may be {@code null}
 * @param pushToken the push-notification token; may be {@code null}
 */
public record DeviceInfo(
    DevicePlatform platform, String installationId, String label, String pushToken) {}
