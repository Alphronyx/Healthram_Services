/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.entity.converter;

import jakarta.persistence.Converter;

import com.healthram.common.persistence.LowerCaseEnumConverter;
import com.healthram.domain.auth.enums.DevicePlatform;

/** Maps {@link DevicePlatform} to the {@code identity.device.platform} text. */
@Converter(autoApply = true)
public class DevicePlatformConverter extends LowerCaseEnumConverter<DevicePlatform> {

  /** Creates the converter. */
  public DevicePlatformConverter() {
    super(DevicePlatform.class);
  }
}
