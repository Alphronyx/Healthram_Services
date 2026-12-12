/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.enums;

/** The kind of client a session runs on. Stored in {@code identity.device.platform}. */
public enum DevicePlatform {
  /** The Android patient app. */
  ANDROID,
  /** The iOS patient app. */
  IOS,
  /** A browser: the patient website or a staff portal. */
  WEB
}
