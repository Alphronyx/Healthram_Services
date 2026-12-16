/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.enums;

import com.healthram.common.persistence.DbValued;

/** What a linked account may do for a patient. Stored as {@code ref.link_scope}. */
public enum LinkScope implements DbValued {
  /** See the patient's profile and orders. */
  VIEW,
  /** Place orders. */
  ORDER,
  /** Grant or withdraw the patient's consents. */
  MANAGE_CONSENT,
  /** Receive the patient's reminders. */
  RECEIVE_REMINDERS
}
