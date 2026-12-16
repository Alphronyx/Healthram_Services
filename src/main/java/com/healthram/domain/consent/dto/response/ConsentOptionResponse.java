/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.dto.response;

import java.util.UUID;

import com.healthram.domain.consent.enums.ConsentKind;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * One line of the consents step. All lines start unticked.
 *
 * @param kind the purpose; send it back in {@code choices}
 * @param title the line to show
 * @param explanation the small line under it, for example "Required to deliver your order"
 * @param textId the version of this wording; send it back in {@code optionTextIds}
 * @param languageCode the language of the wording; English where it is not translated yet
 * @param required {@code true} if the patient cannot sign up without it
 * @param channel for messaging consents, {@code whatsapp} or {@code any}; otherwise {@code null}
 */
@Schema(description = "One purpose on the consents step")
public record ConsentOptionResponse(
    @Schema(example = "PHARMACY_SHARING") ConsentKind kind,
    @Schema(example = "Share my prescription with the pharmacy that prepares and delivers my order")
        String title,
    @Schema(example = "Required to deliver your order") String explanation,
    @Schema(example = "d1000000-0000-4000-8000-000000000002") UUID textId,
    @Schema(example = "en") String languageCode,
    boolean required,
    @Schema(example = "whatsapp") String channel) {}
