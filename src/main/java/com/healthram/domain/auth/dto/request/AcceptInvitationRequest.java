/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Sets a staff member's own password from their invitation link.
 *
 * @param token the token from the link
 * @param password the new password; must meet the password policy
 */
public record AcceptInvitationRequest(
    @NotBlank @Size(max = 128) String token, @NotBlank @Size(max = 1024) String password) {

  /** Returns a description without the token or password, so they cannot leak into logs. */
  @Override
  public String toString() {
    return "AcceptInvitationRequest[token=****, password=****]";
  }
}
