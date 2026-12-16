/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The account holder's own name, for an account that only manages family members (screen 5.1,
 * Edit). An account with its own profile takes its name from that profile instead.
 *
 * @param displayName the name shown on 1.15 "Welcome back" and to the people they manage
 */
@Schema(description = "The account holder's name")
public record UpdateAccountRequest(
    @Schema(example = "Ravi Iyer") @NotBlank @Size(max = 120) String displayName) {

  /** Keeps the name out of logs. */
  @Override
  public String toString() {
    return "UpdateAccountRequest[***]";
  }
}
