/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Generated;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.generator.EventType;

import com.healthram.domain.patient.enums.VerificationStatus;
import com.healthram.domain.reference.enums.AllergenKind;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code patient.allergy}: a known allergen ({@code ref.allergen}) or a free-text description, its
 * kind, who entered it, and who verified it. A removed allergy keeps its row, with {@code
 * removed_at}, so the history stays.
 */
@Entity
@Table(schema = "patient", name = "allergy")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Allergy {

  @Id @UuidGenerator private UUID id;

  @Column(nullable = false, updatable = false)
  private UUID patientId;

  @Column(updatable = false)
  private UUID allergenId;

  @Column(updatable = false)
  private String freeText;

  @Column(nullable = false, updatable = false)
  private AllergenKind kind;

  private String reaction;

  @Column(nullable = false)
  private VerificationStatus verification;

  @Column(updatable = false)
  private UUID reportedBy;

  private UUID verifiedBy;

  private Instant verifiedAt;

  @Generated(event = EventType.INSERT)
  @Column(insertable = false, updatable = false)
  private Instant createdAt;

  private Instant removedAt;

  /**
   * Records an allergy as reported by the patient or someone acting for them. Exactly one of {@code
   * allergenId} and {@code freeText} is given.
   *
   * @param patientId whose allergy it is
   * @param allergenId the allergen from the list, or {@code null} for typed text
   * @param freeText the typed text, or {@code null} for a list item
   * @param kind the allergen's kind, or the kind of the tab the text was typed on
   * @param reportedBy the login that entered it
   * @return the new allergy, not checked yet
   */
  public static Allergy report(
      UUID patientId, UUID allergenId, String freeText, AllergenKind kind, UUID reportedBy) {
    if ((allergenId == null) == (freeText == null)) {
      throw new IllegalArgumentException("exactly one of allergenId and freeText");
    }
    var allergy = new Allergy();
    allergy.patientId = patientId;
    allergy.allergenId = allergenId;
    allergy.freeText = freeText;
    allergy.kind = kind;
    allergy.verification = VerificationStatus.PATIENT_REPORTED;
    allergy.reportedBy = reportedBy;
    return allergy;
  }

  /**
   * Reports whether the patient's side may take this allergy back: only while nobody has checked
   * it.
   *
   * @return {@code true} if not checked by a pharmacist
   */
  public boolean isPatientReported() {
    return verification == VerificationStatus.PATIENT_REPORTED;
  }

  /**
   * Takes the allergy off the patient's list; the row stays for the history.
   *
   * @param now when
   */
  public void remove(Instant now) {
    removedAt = now;
  }
}
