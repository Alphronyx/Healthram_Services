/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.dto.command;

import java.util.Objects;
import java.util.UUID;

import com.healthram.domain.consent.enums.ConsentKind;

/**
 * A signed-in login turns one purpose on or off for a patient, after the consents step.
 *
 * @param patientId the patient the consent is about
 * @param accountId the login deciding: the patient, or one holding MANAGE_CONSENT
 * @param kind the purpose; one of the consents step
 * @param granted {@code true} to give, {@code false} to withdraw
 * @param textId the wording on screen; required to give, optional to withdraw
 * @param evidence how it was captured
 */
public record ConsentChange(
    UUID patientId,
    UUID accountId,
    ConsentKind kind,
    boolean granted,
    UUID textId,
    ConsentGrant.Evidence evidence) {

  /** Checks the arguments. */
  public ConsentChange {
    Objects.requireNonNull(patientId, "patientId");
    Objects.requireNonNull(accountId, "accountId");
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(evidence, "evidence");
  }
}
