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
 * {@code patient.allergy_declaration}: whether the patient has allergies ({@code yes}, {@code no}
 * or {@code unsure}), so that "no allergies" is a recorded answer, not a missing one.
 */
@Entity
@Table(schema = "patient", name = "allergy_declaration")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AllergyDeclaration {

  @Id private UUID patientId;

  @Column(nullable = false)
  private String hasAllergies;

  @Column(nullable = false)
  private Instant declaredAt;
}
