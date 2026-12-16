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

import com.healthram.domain.patient.dto.request.GuardianRequest;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code patient.guardian}: the guardian of a minor. The guardian may have no account; consent is
 * proven by OTP. {@code ends_on}, the patient's 18th birthday, is set by a trigger.
 */
@Entity
@Table(schema = "patient", name = "guardian")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Guardian {

  @Id @UuidGenerator private UUID id;

  @Column(nullable = false, updatable = false)
  private UUID patientId;

  @Column(nullable = false)
  private String guardianName;

  /** {@code mother}, {@code father}, {@code legal_guardian} or {@code other}. */
  @Column(nullable = false)
  private String relationship;

  @Column(name = "mobile_e164", nullable = false)
  private String mobileE164;

  private UUID otpChallengeId;

  private Instant verifiedAt;

  @Generated(event = {EventType.INSERT, EventType.UPDATE})
  @Column(insertable = false, updatable = false)
  private LocalDate endsOn;

  @Column(nullable = false)
  private boolean isActive;

  /**
   * Records the guardian of a minor, whose phone was proved by OTP. The database sets {@code
   * ends_on} to the patient's 18th birthday and refuses a guardian for an adult.
   *
   * @param patientId the minor
   * @param request the guardian
   * @param mobileE164 the guardian's mobile number in E.164 form
   * @param otpChallengeId the OTP the guardian entered
   * @param verifiedAt when it was verified
   * @return the new, unsaved guardian
   */
  public static Guardian consented(
      UUID patientId,
      GuardianRequest request,
      String mobileE164,
      UUID otpChallengeId,
      Instant verifiedAt) {
    var guardian = new Guardian();
    guardian.patientId = patientId;
    guardian.guardianName = request.name().strip();
    guardian.relationship = request.relationship().dbValue();
    guardian.mobileE164 = mobileE164;
    guardian.otpChallengeId = otpChallengeId;
    guardian.verifiedAt = verifiedAt;
    guardian.isActive = true;
    return guardian;
  }
}
