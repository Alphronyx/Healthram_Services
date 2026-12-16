/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.dto.response;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Account &gt; Privacy and my data: what the patient agreed to and can change.
 *
 * @param purposes every purpose of the consents step, in display order, with the current decision;
 *     a required one can only be withdrawn by closing the account
 * @param acceptedTerms the Terms of Use version the patient accepted, or {@code null} if none is
 *     recorded
 * @param acceptedPrivacy the Privacy Policy version the patient accepted, or {@code null}
 */
@Schema(description = "A patient's consents")
public record PatientConsentsResponse(
    List<PurposeConsentResponse> purposes,
    LegalDocumentSummary acceptedTerms,
    LegalDocumentSummary acceptedPrivacy) {

  /** Makes the list immutable. */
  public PatientConsentsResponse {
    purposes = List.copyOf(purposes);
  }
}
