/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.healthram.domain.auth.enums.DevicePlatform;
import com.healthram.domain.auth.model.DeviceInfo;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The device a sign-in comes from.
 *
 * @param platform {@code ANDROID}, {@code IOS} or {@code WEB}
 * @param installationId a random id the app generates once per installation and keeps; stored only
 *     as a hash
 * @param label a name the user recognises in "signed-in devices", for example {@code Redmi Note 13}
 * @param pushToken the push-notification token, if the app has one
 */
public record DeviceRequest(
    @NotNull DevicePlatform platform,
    @Schema(example = "7f6c1d2e-5b0a-4c39-9a51-3f1e2d4c5b6a") @NotBlank @Size(max = 128)
        String installationId,
    @Schema(example = "Redmi Note 13") @Size(max = 64) String label,
    @Size(max = 512) String pushToken) {

  /**
   * Converts to the domain model.
   *
   * @return the device details
   */
  public DeviceInfo toDeviceInfo() {
    return new DeviceInfo(platform, installationId, label, pushToken);
  }

  /** Returns a description without the identifiers, so they cannot leak into logs. */
  @Override
  public String toString() {
    return "DeviceRequest[platform=" + platform + ", label=" + label + "]";
  }
}
