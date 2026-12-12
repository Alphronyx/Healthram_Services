/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.response;

/** Where the consumer app goes after sign-in. */
public enum NextStep {
  /** No patient is linked yet: start onboarding ("who is this for?"). */
  ONBOARDING,
  /** At least one patient is linked: open the home screen. */
  HOME
}
