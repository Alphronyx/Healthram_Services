/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * First step of staff sign-in: e-mail address and password.
 *
 * @param email the staff member's e-mail address
 * @param password the password
 */
public record StaffLoginRequest(
    @Schema(example = "laxmi@jagannathmedical.in") @NotBlank @Email @Size(max = 254) String email,
    @NotBlank @Size(max = 1024) String password) {

  /** Returns a description without the credentials, so they cannot leak into logs. */
  @Override
  public String toString() {
    return "StaffLoginRequest[email=****, password=****]";
  }
}
