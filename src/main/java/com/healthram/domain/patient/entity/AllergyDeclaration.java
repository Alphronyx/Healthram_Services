/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.healthram.domain.patient.enums.AllergyAnswer;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code patient.allergy_declaration}: whether the patient has allergies ({@code yes}, {@code no}
 * or {@code unsure}), so that "no allergies" is a recorded answer, not a missing one. One row per
 * patient, replaced on each answer.
 */
@Entity
@Table(schema = "patient", name = "allergy_declaration")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AllergyDeclaration {

  @Id private UUID patientId;

  @Column(nullable = false)
  private AllergyAnswer hasAllergies;

  @Column(nullable = false)
  private Instant declaredAt;

  private UUID declaredBy;

  /**
   * Starts the patient's declaration.
   *
   * @param patientId the patient
   * @return an unsaved declaration; call {@link #answer} before saving
   */
  public static AllergyDeclaration forPatient(UUID patientId) {
    var declaration = new AllergyDeclaration();
    declaration.patientId = patientId;
    return declaration;
  }

  /**
   * Records an answer, replacing any earlier one.
   *
   * @param answer yes, no or unsure
   * @param declaredBy the login that answered
   * @param now when
   */
  public void answer(AllergyAnswer answer, UUID declaredBy, Instant now) {
    this.hasAllergies = answer;
    this.declaredBy = declaredBy;
    this.declaredAt = now;
  }
}
