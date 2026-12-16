/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A language the app is offered in, for the first screen (1.1).
 *
 * @param code the two-letter code; send it as {@code language} to {@code POST /v1/auth/otp/verify}
 * @param name the name in English
 * @param nativeName the name in the language itself; show this on the button
 */
@Schema(description = "A language the app is offered in")
public record LanguageResponse(
    @Schema(example = "or") String code,
    @Schema(example = "Odia") String name,
    @Schema(example = "ଓଡ଼ିଆ") String nativeName) {}
