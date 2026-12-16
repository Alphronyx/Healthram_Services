/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.dto.request;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.healthram.domain.consent.dto.response.LegalSection;
import com.healthram.domain.consent.enums.LegalDocumentType;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A new version of the Terms of Use, the Privacy Policy or a consent text, or a translation of the
 * current version (admin screen 9.6). The text is the same structure the apps draw.
 *
 * @param type {@code terms}, {@code privacy}, {@code family_access} or {@code guardian_consent}
 * @param version {@code major.minor}; a new English version must be later than the current one, a
 *     translation must be of the current English version
 * @param languageCode the language of the text
 * @param title the title shown at the top
 * @param subtitle an optional line under the title
 * @param sections the text
 */
public record PublishLegalDocumentRequest(
    @Schema(example = "privacy") @NotNull @Pattern(regexp = LegalDocumentType.PATH_PATTERN)
        String type,
    @Schema(example = "1.1")
        @NotNull
        @Pattern(regexp = "\\d{1,3}\\.\\d{1,3}", message = "must be like 1.1")
        String version,
    @Schema(example = "en")
        @NotNull
        @Pattern(regexp = "[a-z]{2}", message = "must be a language code")
        String languageCode,
    @Schema(example = "Privacy Policy") @NotBlank @Size(max = 120) String title,
    @Schema(example = "In line with the Digital Personal Data Protection Act, 2023")
        @Size(max = 200)
        String subtitle,
    @NotEmpty @Size(max = 40) List<LegalSection> sections) {}
