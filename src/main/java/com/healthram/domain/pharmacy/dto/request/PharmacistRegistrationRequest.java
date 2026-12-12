/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.dto.request;

import java.time.LocalDate;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A pharmacist's state pharmacy council registration.
 *
 * @param council the council
 * @param registrationNo the registration number
 * @param registrationExpiry when it expires; must be in the future
 */
public record PharmacistRegistrationRequest(
    @Schema(example = "Odisha State Pharmacy Council") @NotBlank @Size(max = 120) String council,
    @Schema(example = "OSPC-12345") @NotBlank @Size(max = 40) String registrationNo,
    @Schema(example = "2028-03-31") @NotNull @Future LocalDate registrationExpiry) {}
