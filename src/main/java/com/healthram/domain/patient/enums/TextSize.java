/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.enums;

import com.healthram.common.persistence.DbValued;

/** "Easier to read" on screen 5.2: the text size in the apps and on printed labels. */
public enum TextSize implements DbValued {
  /** The usual size. */
  NORMAL,
  /** Larger text, easier for many of our patients. */
  LARGE,
  /** The largest text. */
  EXTRA_LARGE
}
