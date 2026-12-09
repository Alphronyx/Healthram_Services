/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.request;

import jakarta.validation.constraints.NotBlank;

import com.healthram.common.validation.ValidMobileNumber;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Request body for {@code POST /v1/auth/send-otp}.
 *
 * @param mobileNumber 10-digit Indian mobile number (with or without +91 prefix)
 */
@Schema(description = "Request to send a 6-digit OTP to a mobile number")
public record SendOtpRequest(
    @Schema(description = "10-digit Indian mobile number", example = "9876543210")
        @NotBlank(message = "Mobile number is required")
        @ValidMobileNumber
        String mobileNumber) {}
