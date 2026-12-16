/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.dto.response;

import java.util.UUID;

import com.healthram.domain.reference.enums.AllergenKind;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * An allergen from the master list, as suggested while the patient types on 1.10.
 *
 * @param id the allergen; send it back as {@code allergenId} when saving
 * @param name the name to show, in English
 * @param kind what it is; the app shows it as a label in the patient's language
 */
@Schema(description = "An allergen from the master list")
public record AllergenResponse(
    @Schema(example = "a0000000-0000-4000-8000-000000000001") UUID id,
    @Schema(example = "Penicillins") String name,
    @Schema(example = "DRUG_CLASS") AllergenKind kind) {}
