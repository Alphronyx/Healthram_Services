/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.dto.request;

import java.time.LocalTime;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Sets the patients' helpline (admin console). The apps show the change within 5 minutes.
 *
 * @param phoneE164 the number to dial, in E.164 form
 * @param displayNumber the number as patients see it
 * @param opensAt when calls are answered from, India time; leave both times out for 24 hours
 * @param closesAt when calls are answered until, India time; earlier than {@code opensAt} means
 *     overnight
 * @param active whether the apps show it
 */
public record SupportContactUpdateRequest(
    @Schema(example = "+9118001234567")
        @NotBlank
        @Pattern(
            regexp = "\\+[1-9][0-9]{7,14}",
            message = "must be in E.164 form, like +9118001234567")
        String phoneE164,
    @Schema(example = "1800-123-4567")
        @NotBlank
        @Pattern(regexp = "[0-9+][0-9 +-]{2,19}", message = "digits, spaces, + and - only")
        String displayNumber,
    @Schema(example = "08:00", type = "string") LocalTime opensAt,
    @Schema(example = "20:00", type = "string") LocalTime closesAt,
    @Schema(example = "true") boolean active) {

  /**
   * Both times or neither, and not the same.
   *
   * @return {@code true} if consistent
   */
  @Schema(hidden = true)
  @AssertTrue(message = "give both opensAt and closesAt, different from each other, or neither")
  public boolean isHoursConsistent() {
    return (opensAt == null && closesAt == null)
        || (opensAt != null && closesAt != null && !opensAt.equals(closesAt));
  }
}
