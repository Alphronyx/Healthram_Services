/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.controller;

import java.time.Duration;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.domain.auth.dto.response.AppConfigResponse;
import com.healthram.domain.auth.service.AppConfigService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Settings the apps read at start-up, before sign-in (screens 1.2 to 1.4): public, because there is
 * no account yet.
 */
@Tag(name = "App settings", description = "OTP rules, PIN rules and the helpline")
@RestController
@RequiredArgsConstructor
public class AppConfigController {

  /** A changed helpline reaches every app within 5 minutes. */
  private static final CacheControl CACHE =
      CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic();

  private final AppConfigService appConfigService;

  /**
   * Returns the OTP rules, the PIN rules and the helpline.
   *
   * @return the settings
   */
  @Operation(operationId = "getAppConfig", summary = "Settings for the sign-in screens")
  @GetMapping("/v1/app-config")
  public ResponseEntity<AppConfigResponse> appConfig() {
    return ResponseEntity.ok().cacheControl(CACHE).body(appConfigService.appConfig());
  }
}
