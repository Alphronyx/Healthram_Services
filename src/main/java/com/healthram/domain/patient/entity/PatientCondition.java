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

/** {@code patient.condition}: a medical condition, coded in ICD-10 and optionally SNOMED CT. */
@Entity
@Table(schema = "patient", name = "condition")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PatientCondition {

  @Id @UuidGenerator private UUID id;

  @Column(nullable = false, updatable = false)
  private UUID patientId;

  @Column(nullable = false)
  private String description;

  @Column(name = "icd10_code")
  private String icd10Code;

  private String snomedCtCode;

  @Column(nullable = false)
  private String verification;

  private UUID verifiedBy;

  private Instant verifiedAt;

  @Generated(event = EventType.INSERT)
  @Column(insertable = false, updatable = false)
  private Instant createdAt;

  private Instant removedAt;
}
