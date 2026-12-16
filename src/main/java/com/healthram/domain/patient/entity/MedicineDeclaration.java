/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code patient.medicine_declaration}: the answer to "Do you take any medicines regularly?" on
 * screen 1.11, so that "no medicines" is a recorded answer, not a skipped question. One row per
 * patient, replaced on each answer.
 */
@Entity
@Table(schema = "patient", name = "medicine_declaration")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MedicineDeclaration {

  @Id private UUID patientId;

  @Column(nullable = false)
  private boolean takesMedicines;

  @Column(nullable = false)
  private Instant declaredAt;

  private UUID declaredBy;

  /**
   * Starts the patient's declaration.
   *
   * @param patientId the patient
   * @return an unsaved declaration; call {@link #answer} before saving
   */
  public static MedicineDeclaration forPatient(UUID patientId) {
    var declaration = new MedicineDeclaration();
    declaration.patientId = patientId;
    return declaration;
  }

  /**
   * Records an answer, replacing any earlier one.
   *
   * @param takesMedicines yes or no
   * @param declaredBy the login that answered
   * @param now when
   */
  public void answer(boolean takesMedicines, UUID declaredBy, Instant now) {
    this.takesMedicines = takesMedicines;
    this.declaredBy = declaredBy;
    this.declaredAt = now;
  }
}
