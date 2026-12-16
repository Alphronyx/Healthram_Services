/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.dto.request;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.healthram.domain.consent.enums.ConsentKind;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The patient's choices on the consents step (screens 1.12 and 6.7). Nothing is ticked for the
 * patient: a sign-up purpose that is not sent is recorded as declined, with the date and time.
 *
 * @param termsDocumentId the Terms of Use version shown, from {@code GET /v1/enrollment/consents}
 * @param privacyDocumentId the Privacy Policy version shown
 * @param termsAndPrivacyAccepted the "I agree to the Terms of Use and Privacy Policy" tick
 * @param choices each sign-up purpose and whether it was ticked; required ones must be {@code true}
 * @param optionTextIds the {@code textId} of every purpose line shown, so the ledger records the
 *     exact wording the patient saw; each must be the latest in its language
 */
public record ConsentChoicesRequest(
    @Schema(example = "d0000000-0000-4000-8000-000000000001") @NotNull UUID termsDocumentId,
    @Schema(example = "d0000000-0000-4000-8000-000000000004") @NotNull UUID privacyDocumentId,
    @Schema(example = "true") boolean termsAndPrivacyAccepted,
    @Schema(
            example =
                "{\"HEALTH_DATA_PROCESSING\":true,\"PHARMACY_SHARING\":true,"
                    + "\"PAYMENT_PARTNER_SHARING\":true,\"WHATSAPP_REMINDERS\":false,"
                    + "\"WHATSAPP_ORDER_UPDATES\":true,\"MARKETING\":false}")
        @NotNull
        Map<ConsentKind, @NotNull Boolean> choices,
    @Schema(
            example =
                "[\"d1000000-0000-4000-8000-000000000001\",\"d1000000-0000-4000-8000-000000000002\","
                    + "\"d1000000-0000-4000-8000-000000000003\",\"d1000000-0000-4000-8000-000000000004\","
                    + "\"d1000000-0000-4000-8000-000000000005\",\"d1000000-0000-4000-8000-000000000006\"]")
        @NotEmpty
        @Size(max = 20)
        Set<@NotNull UUID> optionTextIds) {

  /** Makes the choices and text ids immutable. */
  public ConsentChoicesRequest {
    choices = choices == null ? null : Map.copyOf(choices);
    optionTextIds = optionTextIds == null ? null : Set.copyOf(optionTextIds);
  }

  /**
   * Reports whether a purpose was ticked. A purpose that was not sent was not ticked.
   *
   * @param kind the purpose
   * @return {@code true} if ticked
   */
  public boolean granted(ConsentKind kind) {
    return Boolean.TRUE.equals(choices.get(kind));
  }
}
