/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request by a signed-in staff member to change their password.
 *
 * @param currentPassword the current password
 * @param newPassword the new password; must meet the password policy
 */
public record ChangePasswordRequest(
    @NotBlank @Size(max = 1024) String currentPassword,
    @NotBlank @Size(max = 1024) String newPassword) {

  /** Returns a description without the passwords, so they cannot leak into logs. */
  @Override
  public String toString() {
    return "ChangePasswordRequest[currentPassword=****, newPassword=****]";
  }
}
