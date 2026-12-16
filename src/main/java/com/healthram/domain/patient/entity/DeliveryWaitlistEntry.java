/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.UuidGenerator;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code patient.delivery_waitlist}: a request for an SMS when delivery starts in a PIN code
 * (screen 1.9). Written here once; the send job updates it through {@code DeliveryWaitlistQueue}.
 */
@Entity
@Table(schema = "patient", name = "delivery_waitlist")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DeliveryWaitlistEntry {

  @Id @UuidGenerator private UUID id;

  @Column(nullable = false, updatable = false)
  private UUID patientId;

  @Column(nullable = false, updatable = false)
  private UUID accountId;

  @Column(nullable = false, updatable = false)
  private String pincode;

  @Column(name = "mobile_e164", nullable = false, updatable = false)
  private String mobileE164;

  @Column(nullable = false, updatable = false)
  private String languageCode;

  @Column(nullable = false, updatable = false)
  private Instant requestedAt;

  @Column(insertable = false, updatable = false)
  private Instant notifiedAt;

  @Column(insertable = false, updatable = false)
  private Instant cancelledAt;

  @Column(nullable = false, updatable = false)
  private short attempts;

  @Column(nullable = false, updatable = false)
  private Instant nextAttemptAt;

  @Column(insertable = false, updatable = false)
  private Instant claimedUntil;

  @Column(insertable = false, updatable = false)
  private String lastError;

  /**
   * Records a request, due as soon as the PIN code is opened.
   *
   * @param patientId whose address it is
   * @param accountId who ticked the box
   * @param pincode the PIN code not served yet
   * @param mobileE164 where to send the SMS: the account's mobile
   * @param languageCode the account's language
   * @param now when the box was ticked
   * @return the new entry
   */
  public static DeliveryWaitlistEntry request(
      UUID patientId,
      UUID accountId,
      String pincode,
      String mobileE164,
      String languageCode,
      Instant now) {
    var entry = new DeliveryWaitlistEntry();
    entry.patientId = patientId;
    entry.accountId = accountId;
    entry.pincode = pincode;
    entry.mobileE164 = mobileE164;
    entry.languageCode = languageCode;
    entry.requestedAt = now;
    entry.nextAttemptAt = now;
    return entry;
  }
}
