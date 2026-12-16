/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity.converter;

import jakarta.persistence.Converter;

import com.healthram.common.persistence.LowerCaseEnumConverter;
import com.healthram.domain.patient.enums.NotificationChannel;

/** Maps {@link NotificationChannel} to its lower-case text column. */
@Converter(autoApply = true)
public class NotificationChannelConverter extends LowerCaseEnumConverter<NotificationChannel> {

  /** Creates the converter. */
  public NotificationChannelConverter() {
    super(NotificationChannel.class);
  }
}
