/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.prescription.entity;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.healthram.common.audit.AuditableEntity;
import com.healthram.domain.prescription.enums.PrescriptionStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * JPA entity for a patient prescription.
 *
 * <p>TODO: Add full field set when DB schema is confirmed.
 */
@Entity
@Table(name = "prescriptions", schema = "healthram")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Prescription extends AuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @Column(name = "patient_id", nullable = false)
  private UUID patientId;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 30)
  @Builder.Default
  private PrescriptionStatus status = PrescriptionStatus.UPLOADED;

  /** S3 object key for the uploaded prescription image/PDF. */
  @Column(name = "s3_object_key", length = 500)
  private String s3ObjectKey;

  /** Doctor name as extracted from the prescription. */
  @Column(name = "doctor_name", length = 200)
  private String doctorName;

  @Column(name = "valid_until")
  private LocalDate validUntil;

  @Column(name = "refills_allowed")
  private Integer refillsAllowed;

  @Column(name = "refills_used")
  @Builder.Default
  private Integer refillsUsed = 0;

  /** Pharmacist's reference number for audit. */
  @Column(name = "reference_number", length = 50)
  private String referenceNumber;
}
