/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.enums;

/** How the person proves who they are when signing in on a phone set up for it. */
public enum DeviceSignInMethod {
  /** The PIN, plus a signature from the phone's key. */
  PIN,
  /** A fingerprint or face check on the phone, which unlocks the phone's biometric key. */
  BIOMETRIC
}
