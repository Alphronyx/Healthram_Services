/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.admin.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Why a staff account is disabled; kept in the audit trail.
 *
 * @param reason the reason
 */
public record DisableStaffRequest(
    @Schema(example = "Left the company") @NotBlank @Size(max = 200) String reason) {}
