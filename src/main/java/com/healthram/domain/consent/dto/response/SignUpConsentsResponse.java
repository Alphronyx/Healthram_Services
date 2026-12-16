/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.dto.response;

import java.util.List;

/**
 * What the consents step shows (screens 1.12 and 6.7).
 *
 * @param terms the latest Terms of Use in the patient's language
 * @param privacy the latest Privacy Policy in the patient's language
 * @param options the sign-up purposes, in display order
 */
public record SignUpConsentsResponse(
    LegalDocumentSummary terms, LegalDocumentSummary privacy, List<ConsentOptionResponse> options) {

  /** Makes the options immutable. */
  public SignUpConsentsResponse {
    options = List.copyOf(options);
  }
}
