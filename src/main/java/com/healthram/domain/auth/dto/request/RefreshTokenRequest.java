/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request to exchange a refresh token for new tokens.
 *
 * @param refreshToken the refresh token from the last sign-in or refresh
 */
public record RefreshTokenRequest(@NotBlank @Size(max = 256) String refreshToken) {

  /** Returns a description without the token, so it cannot leak into logs. */
  @Override
  public String toString() {
    return "RefreshTokenRequest[refreshToken=****]";
  }
}
