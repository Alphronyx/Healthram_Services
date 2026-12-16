/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.entity;

import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** {@code ref.support_contact}: a phone number patients can call, and when it is answered. */
@Entity
@Table(schema = "ref", name = "support_contact")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SupportContact {

  /** The patients' sign-up and sign-in helpline (screens 1.2 and 1.4). */
  public static final String PATIENT_HELPLINE = "patient_helpline";

  @Id private String purpose;

  @Column(name = "phone_e164", nullable = false)
  private String phoneE164;

  @Column(nullable = false)
  private String displayNumber;

  private LocalTime opensAt;

  private LocalTime closesAt;

  @Column(nullable = false)
  private boolean isActive;

  @Generated(event = {EventType.INSERT, EventType.UPDATE})
  @Column(insertable = false, updatable = false)
  private Instant updatedAt;

  private UUID updatedBy;

  /**
   * Creates a line that was not set up yet.
   *
   * @param purpose which line
   * @return the new row, still to be {@linkplain #update updated}
   */
  public static SupportContact create(String purpose) {
    var contact = new SupportContact();
    contact.purpose = purpose;
    return contact;
  }

  /**
   * Replaces the number and hours.
   *
   * @param phoneE164 the number to dial, in E.164 form
   * @param displayNumber the number as shown
   * @param opensAt when calls are answered from (India time), or {@code null} for 24 hours
   * @param closesAt when calls are answered until, or {@code null} for 24 hours
   * @param active whether the apps show it
   * @param actorId the staff member making the change
   */
  public void update(
      String phoneE164,
      String displayNumber,
      LocalTime opensAt,
      LocalTime closesAt,
      boolean active,
      UUID actorId) {
    this.phoneE164 = phoneE164;
    this.displayNumber = displayNumber;
    this.opensAt = opensAt;
    this.closesAt = closesAt;
    this.isActive = active;
    this.updatedBy = actorId;
  }

  /**
   * Reports whether calls are answered at a time of day. Hours that end before they start run
   * overnight.
   *
   * @param time the time of day, India time
   * @return {@code true} if answered then
   */
  public boolean isAnsweredAt(LocalTime time) {
    if (opensAt == null) {
      return true;
    }
    return opensAt.isBefore(closesAt)
        ? !time.isBefore(opensAt) && time.isBefore(closesAt)
        : !time.isBefore(opensAt) || time.isBefore(closesAt);
  }
}
