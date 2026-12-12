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

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code patient.allergy}: a known allergen ({@code ref.allergen}) or a free-text description, with
 * who verified it ({@code patient_reported}, {@code pharmacist_verified} or {@code refuted}).
 */
@Entity
@Table(schema = "patient", name = "allergy")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Allergy {

  @Id @UuidGenerator private UUID id;

  @Column(nullable = false, updatable = false)
  private UUID patientId;

  private UUID allergenId;

  private String freeText;

  private String reaction;

  @Column(nullable = false)
  private String verification;

  private UUID verifiedBy;

  private Instant verifiedAt;

  @Generated(event = EventType.INSERT)
  @Column(insertable = false, updatable = false)
  private Instant createdAt;

  private Instant removedAt;
}
