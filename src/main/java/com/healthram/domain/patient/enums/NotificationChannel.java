/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.enums;

import com.healthram.common.persistence.DbValued;

/** Where a kind of message is sent (screen 5.4). */
public enum NotificationChannel implements DbValued {
  /** A WhatsApp message; needs the matching WhatsApp consent. */
  WHATSAPP,
  /** A notification from the HealthRam app. */
  APP,
  /** An SMS. */
  SMS,
  /** Not sent. Not allowed for essential messages. */
  OFF
}
