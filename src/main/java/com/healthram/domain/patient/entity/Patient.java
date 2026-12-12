/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Generated;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.generator.EventType;

import com.healthram.domain.patient.enums.AbhaVerificationMethod;
import com.healthram.domain.patient.enums.EnrollmentStatus;
import com.healthram.domain.patient.enums.Gender;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code patient.patient}: who receives care. A patient may have no account (an elderly parent, a
 * child); accounts reach patients through {@link AccountLink}.
 *
 * <p>The UHID ({@code HR-24871}, …) and timestamps are set by the database, and every change of
 * {@code enrollment_status} is written to {@link PatientStatusHistory} by a trigger.
 */
@Entity
@Table(schema = "patient", name = "patient")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Patient {

  @Id @UuidGenerator private UUID id;

  @Generated(event = EventType.INSERT)
  @Column(insertable = false, updatable = false)
  private String uhid;

  @Column(nullable = false)
  private String fullName;

  @Column(nullable = false)
  private LocalDate dateOfBirth;

  @Column(nullable = false)
  private Gender gender;

  /** May be shared with another patient, or absent. */
  @Column(name = "mobile_e164")
  private String mobileE164;

  private String email;

  @Column(nullable = false)
  private String languageCode;

  @Column(nullable = false)
  private EnrollmentStatus enrollmentStatus;

  private UUID primaryPharmacyId;

  @Column(nullable = false)
  private boolean assistedPackaging;

  @Column(nullable = false)
  private boolean largeText;

  private UUID mergedIntoId;

  private Instant anonymisedAt;

  /** ABHA number, 14 digits. */
  private String abhaNumber;

  /** ABHA address, for example {@code name@abdm}. */
  private String abhaAddress;

  private Instant abhaVerifiedAt;

  private AbhaVerificationMethod abhaVerificationMethod;

  @Generated(event = EventType.INSERT)
  @Column(insertable = false, updatable = false)
  private Instant createdAt;

  @Generated(event = {EventType.INSERT, EventType.UPDATE})
  @Column(insertable = false, updatable = false)
  private Instant updatedAt;

  private Instant deletedAt;
}
