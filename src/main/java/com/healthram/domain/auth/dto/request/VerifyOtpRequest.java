/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.healthram.common.validation.ValidMobileNumber;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Request body for {@code POST /v1/auth/verify-otp}.
 *
 * @param mobileNumber 10-digit Indian mobile number
 * @param otp 6-digit OTP received via SMS
 * @param keepMeSignedIn when {@code true}, session TTL is the full configured value (7 days); when
 *     {@code false}, session expires after 24 hours
 */
@Schema(description = "Request to verify an OTP and obtain a JWT")
public record VerifyOtpRequest(
    @Schema(example = "9876543210")
        @NotBlank(message = "Mobile number is required")
        @ValidMobileNumber
        String mobileNumber,
    @Schema(example = "482913")
        @NotBlank(message = "OTP is required")
        @Size(min = 6, max = 6, message = "OTP must be exactly 6 digits")
        @Pattern(regexp = "\\d{6}", message = "OTP must contain only digits")
        String otp,
    @Schema(
            description = "Whether to keep the session alive for the full TTL",
            defaultValue = "true")
        boolean keepMeSignedIn) {}
