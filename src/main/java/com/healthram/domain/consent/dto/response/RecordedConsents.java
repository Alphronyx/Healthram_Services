/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.dto.response;

import java.util.Map;

import com.healthram.domain.consent.enums.ConsentKind;

/**
 * The ledger rows written for a consent grant. An account link must rest on one of them.
 *
 * @param ledgerIds the {@code consent.consent_ledger} id per consent
 */
public record RecordedConsents(Map<ConsentKind, Long> ledgerIds) {

  /** Makes the map immutable. */
  public RecordedConsents {
    ledgerIds = Map.copyOf(ledgerIds);
  }

  /**
   * Returns the ledger row of one consent.
   *
   * @param kind the consent
   * @return its ledger id
   * @throws IllegalArgumentException if it was not recorded
   */
  public long ledgerId(ConsentKind kind) {
    var id = ledgerIds.get(kind);
    if (id == null) {
      throw new IllegalArgumentException(kind + " was not recorded");
    }
    return id;
  }
}
