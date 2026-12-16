/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.privacy.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.healthram.domain.patient.enums.DataRequestKind;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * "Download my data", "Correct my data" or "Request deletion" (screen 5.5).
 *
 * @param kind what is asked for
 * @param details what to correct; required for a correction, optional otherwise
 * @param otp the OTP from {@code POST /v1/me/sensitive-action/otp}; required for a download or
 *     deletion
 */
public record DataRequestCreateRequest(
    @Schema(example = "DOWNLOAD") @NotNull DataRequestKind kind,
    @Schema(example = "My date of birth is 12 March 1958, not 1956.") @Size(max = 1000)
        String details,
    @Schema(example = "307151") @Pattern(regexp = "\\d{6}") String otp) {

  /** Returns a description without the details or the OTP. */
  @Override
  public String toString() {
    return "DataRequestCreateRequest[kind=" + kind + "]";
  }
}
