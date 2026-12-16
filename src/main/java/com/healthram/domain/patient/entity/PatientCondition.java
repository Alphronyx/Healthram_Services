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

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code patient.condition}: a medical condition as the patient described it, coded in ICD-10 and
 * optionally SNOMED CT by the pharmacist. A removed condition keeps its row, with {@code
 * removed_at}.
 */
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
   * Records conditions exactly as typed on 1.10; the pharmacist splits and codes them later.
   *
   * @param patientId whose conditions they are
   * @param description the text as typed
   * @param reportedBy the login that entered it
   * @return the new condition, not checked yet
   */
  public static PatientCondition report(UUID patientId, String description, UUID reportedBy) {
    var condition = new PatientCondition();
    condition.patientId = patientId;
    condition.description = description;
    condition.verification = VerificationStatus.PATIENT_REPORTED;
    condition.reportedBy = reportedBy;
    return condition;
  }

  /**
   * Reports whether the patient's side may take this condition back: only while nobody has checked
   * it.
   *
   * @return {@code true} if not checked by a pharmacist
   */
  public boolean isPatientReported() {
    return verification == VerificationStatus.PATIENT_REPORTED;
  }

  /**
   * Takes the condition off the patient's list; the row stays for the history.
   *
   * @param now when
   */
  public void remove(Instant now) {
    removedAt = now;
  }
}
