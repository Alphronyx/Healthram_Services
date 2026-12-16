/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.dto.command;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.healthram.domain.consent.dto.request.ConsentChoicesRequest;
import com.healthram.domain.consent.enums.CaptureMethod;
import com.healthram.domain.consent.enums.ConsentKind;

/**
 * Records a patient's sign-up consents: the Terms of Use, the Privacy Policy, every sign-up purpose
 * (granted or declined) and any relationship consent.
 *
 * @param patientId the patient the consents are about
 * @param grantor who gave them
 * @param choices the patient's choices
 * @param relationshipConsents {@link ConsentKind#FAMILY_ACCESS} and, for a minor, {@link
 *     ConsentKind#GUARDIAN_CONSENT}; empty for the patient's own profile
 * @param evidence how they were captured
 */
public record ConsentGrant(
    UUID patientId,
    Grantor grantor,
    ConsentChoicesRequest choices,
    Set<ConsentKind> relationshipConsents,
    Evidence evidence) {

  /** Checks the arguments. */
  public ConsentGrant {
    Objects.requireNonNull(patientId, "patientId");
    Objects.requireNonNull(grantor, "grantor");
    Objects.requireNonNull(choices, "choices");
    Objects.requireNonNull(evidence, "evidence");
    relationshipConsents = Set.copyOf(relationshipConsents);
    if (!relationshipConsents.stream()
        .allMatch(k -> k == ConsentKind.FAMILY_ACCESS || k == ConsentKind.GUARDIAN_CONSENT)) {
      throw new IllegalArgumentException("not relationship consents: " + relationshipConsents);
    }
  }

  /** Who gave the consents; the ledger needs exactly one. */
  public sealed interface Grantor {

    /**
     * The signed-in account: the patient, or a family member holding the patient's OTP.
     *
     * @param accountId the consumer account
     */
    record Account(UUID accountId) implements Grantor {}

    /**
     * The guardian of a patient under 18.
     *
     * @param guardianId the {@code patient.guardian} row
     */
    record Guardian(UUID guardianId) implements Grantor {}
  }

  /**
   * How the consents were captured, kept as evidence.
   *
   * @param method app or website
   * @param otpChallengeId the OTP that proved the consenting person's phone; {@code null} when the
   *     signed-in account consents for itself (its sign-in OTP is the proof)
   * @param reference a reference to the session or call, for example {@code session:...}
   * @param clientIp the client IP address
   */
  public record Evidence(
      CaptureMethod method, UUID otpChallengeId, String reference, String clientIp) {

    /** Checks the method. */
    public Evidence {
      Objects.requireNonNull(method, "method");
    }

    /**
     * Returns the same evidence with the OTP that proved the consenting person's phone.
     *
     * @param challengeId the verified {@code identity.otp_challenge}
     * @return the evidence
     */
    public Evidence withOtp(UUID challengeId) {
      return new Evidence(method, challengeId, reference, clientIp);
    }
  }
}
