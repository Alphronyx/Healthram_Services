/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl;

import org.springframework.stereotype.Service;

import com.healthram.domain.auth.config.AuthProperties;
import com.healthram.domain.auth.dto.response.AppConfigResponse;
import com.healthram.domain.auth.dto.response.AppConfigResponse.OtpPolicy;
import com.healthram.domain.auth.service.AppConfigService;
import com.healthram.domain.auth.service.DeviceSignInService;
import com.healthram.domain.reference.service.SupportContactService;

import lombok.RequiredArgsConstructor;

/** Builds the app settings from the server configuration and the helpline table. */
@Service
@RequiredArgsConstructor
public class AppConfigServiceImpl implements AppConfigService {

  private final AuthProperties authProperties;
  private final DeviceSignInService deviceSignIn;
  private final SupportContactService supportContacts;

  /** {@inheritDoc} */
  @Override
  public AppConfigResponse appConfig() {
    var otp = authProperties.otp();
    return new AppConfigResponse(
        new OtpPolicy(
            otp.length(),
            otp.ttl().toSeconds(),
            otp.resendCooldown().toSeconds(),
            otp.maxVerifyAttempts(),
            otp.lockout().toMinutes()),
        deviceSignIn.policy(),
        supportContacts.patientHelpline().orElse(null));
  }
}
