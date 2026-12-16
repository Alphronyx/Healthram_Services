/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import com.healthram.domain.auth.dto.response.AppConfigResponse;

/** What the apps read at start-up, before sign-in. */
public interface AppConfigService {

  /**
   * Returns the OTP rules, the PIN rules and the helpline.
   *
   * @return the settings
   */
  AppConfigResponse appConfig();
}
