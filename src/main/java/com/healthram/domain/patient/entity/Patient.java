/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Generated;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.generator.EventType;

import com.healthram.domain.patient.dto.request.PersonalDetailsRequest;
import com.healthram.domain.patient.dto.request.UpdateProfileRequest;
import com.healthram.domain.patient.enums.AbhaVerificationMethod;
import com.healthram.domain.patient.enums.EnrollmentStatus;
import com.healthram.domain.patient.enums.Gender;
import com.healthram.domain.patient.enums.TextSize;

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

  /** Text size in the apps and on labels (5.2). */
  @Column(nullable = false)
  private TextSize textSize;

  /** Stronger colours and borders (5.2). */
  @Column(nullable = false)
  private boolean highContrast;

  /** Extra labels for TalkBack and VoiceOver (5.2). */
  @Column(nullable = false)
  private boolean screenReaderLabels;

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

  /**
   * Creates a patient at sign-up. It starts {@code started}; a trigger records every status change.
   *
   * @param person about the patient
   * @param mobileE164 the patient's own mobile number, or {@code null}
   * @param languageCode the preferred language, already checked
   * @return the new, unsaved patient
   */
  public static Patient register(
      PersonalDetailsRequest person, String mobileE164, String languageCode) {
    var patient = new Patient();
    patient.fullName = person.fullName().strip();
    patient.dateOfBirth = person.dateOfBirth();
    patient.gender = person.gender();
    patient.mobileE164 = mobileE164;
    patient.email = blankToNull(person.email());
    patient.languageCode = languageCode;
    patient.enrollmentStatus = EnrollmentStatus.STARTED;
    patient.textSize = TextSize.NORMAL;
    return patient;
  }

  /**
   * Records that the required consents are given: the patient may upload and order, and a
   * pharmacist confirms the health details after the first upload (Flow B, step 8).
   *
   * @throws IllegalStateException unless sign-up is in progress
   */
  public void awaitPharmacistReview() {
    this.enrollmentStatus =
        switch (enrollmentStatus) {
          case STARTED, PENDING_CONSENT -> EnrollmentStatus.PENDING_PHARMACIST;
          case PENDING_PHARMACIST, ACTIVE, PAUSED, CLOSED ->
              throw new IllegalStateException("sign-up already complete: " + enrollmentStatus);
        };
  }

  /**
   * Moves the patient to another status: paused or closed, or back from either (5.11). The service
   * checks the move is allowed; the database trigger records it in the status history.
   *
   * @param status the new status
   */
  public void changeStatus(EnrollmentStatus status) {
    this.enrollmentStatus = Objects.requireNonNull(status, "status");
  }

  /**
   * Applies the fields that were sent; the others stay as they are.
   *
   * @param changes the changes
   * @param languageCode the checked language, or {@code null} to keep it
   */
  public void updateDetails(UpdateProfileRequest changes, String languageCode) {
    if (changes.fullName() != null) {
      this.fullName = changes.fullName().strip();
    }
    if (changes.gender() != null) {
      this.gender = changes.gender();
    }
    if (changes.email() != null) {
      this.email = blankToNull(changes.email());
    }
    if (languageCode != null) {
      this.languageCode = languageCode;
    }
    if (changes.textSize() != null) {
      this.textSize = changes.textSize();
    }
    if (changes.highContrast() != null) {
      this.highContrast = changes.highContrast();
    }
    if (changes.screenReaderLabels() != null) {
      this.screenReaderLabels = changes.screenReaderLabels();
    }
  }

  private static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value.strip();
  }
}
