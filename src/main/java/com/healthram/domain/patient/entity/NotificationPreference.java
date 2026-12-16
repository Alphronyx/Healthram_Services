/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity;

import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import com.healthram.domain.patient.enums.MessageType;
import com.healthram.domain.patient.enums.NotificationChannel;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code patient.notification_preference}: where each kind of message goes (screen 5.4). A patient
 * with no row has the defaults from {@link #defaults(UUID, UUID)}, the same as the database's.
 */
@Entity
@Table(schema = "patient", name = "notification_preference")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NotificationPreference {

  /** Quiet hours start at 10 PM unless the patient changes them. */
  public static final LocalTime DEFAULT_QUIET_FROM = LocalTime.of(22, 0);

  /** Quiet hours end at 7 AM unless the patient changes them. */
  public static final LocalTime DEFAULT_QUIET_TO = LocalTime.of(7, 0);

  @Id private UUID patientId;

  @Column(nullable = false)
  private NotificationChannel orderUpdates;

  @Column(nullable = false)
  private NotificationChannel doseReminders;

  @Column(nullable = false)
  private NotificationChannel refillReminders;

  @Column(nullable = false)
  private NotificationChannel prescriptionStatus;

  @Column(nullable = false)
  private NotificationChannel healthTips;

  /** "SMS if a message is not delivered". */
  @Column(nullable = false)
  private boolean smsBackup;

  /** "If Do Not Disturb blocks SMS, send it on WhatsApp or as an app notification". */
  @Column(nullable = false)
  private boolean dndFallback;

  /** "Voice call for missed doses". */
  @Column(nullable = false)
  private boolean missedDoseCall;

  /** Start of quiet hours, India time. */
  @Column(nullable = false)
  private LocalTime quietFrom;

  /** End of quiet hours, India time; may be the next morning. */
  @Column(nullable = false)
  private LocalTime quietTo;

  /** The login that last changed the choices. */
  @Column(nullable = false)
  private UUID updatedBy;

  @Generated(event = {EventType.INSERT, EventType.UPDATE})
  @Column(insertable = false, updatable = false)
  private Instant updatedAt;

  /**
   * Returns the choices of a patient who has changed nothing yet.
   *
   * @param patientId the patient
   * @param updatedBy the login that will save them
   * @return the defaults, unsaved
   */
  public static NotificationPreference defaults(UUID patientId, UUID updatedBy) {
    var preference = new NotificationPreference();
    preference.patientId = patientId;
    preference.orderUpdates = NotificationChannel.WHATSAPP;
    preference.doseReminders = NotificationChannel.APP;
    preference.refillReminders = NotificationChannel.WHATSAPP;
    preference.prescriptionStatus = NotificationChannel.APP;
    preference.healthTips = NotificationChannel.OFF;
    preference.smsBackup = true;
    preference.dndFallback = true;
    preference.missedDoseCall = false;
    preference.quietFrom = DEFAULT_QUIET_FROM;
    preference.quietTo = DEFAULT_QUIET_TO;
    preference.updatedBy = updatedBy;
    return preference;
  }

  /**
   * Returns where a kind of message goes.
   *
   * @param type the kind of message
   * @return the channel
   */
  public NotificationChannel channel(MessageType type) {
    return switch (type) {
      case ORDER_UPDATES -> orderUpdates;
      case DOSE_REMINDERS -> doseReminders;
      case REFILL_REMINDERS -> refillReminders;
      case PRESCRIPTION_STATUS -> prescriptionStatus;
      case HEALTH_TIPS -> healthTips;
    };
  }

  /**
   * Changes where a kind of message goes. The caller has checked the channel is allowed.
   *
   * @param type the kind of message
   * @param channel the channel
   */
  public void changeChannel(MessageType type, NotificationChannel channel) {
    switch (type) {
      case ORDER_UPDATES -> orderUpdates = channel;
      case DOSE_REMINDERS -> doseReminders = channel;
      case REFILL_REMINDERS -> refillReminders = channel;
      case PRESCRIPTION_STATUS -> prescriptionStatus = channel;
      case HEALTH_TIPS -> healthTips = channel;
    }
  }

  /**
   * Changes the backup and help switches; {@code null} leaves one as it is.
   *
   * @param smsBackup SMS if a message is not delivered
   * @param dndFallback WhatsApp or app when Do Not Disturb blocks SMS
   * @param missedDoseCall a voice call for missed doses
   */
  public void changeBackups(Boolean smsBackup, Boolean dndFallback, Boolean missedDoseCall) {
    if (smsBackup != null) {
      this.smsBackup = smsBackup;
    }
    if (dndFallback != null) {
      this.dndFallback = dndFallback;
    }
    if (missedDoseCall != null) {
      this.missedDoseCall = missedDoseCall;
    }
  }

  /**
   * Changes quiet hours.
   *
   * @param from the start, India time
   * @param to the end, India time; different from the start
   */
  public void changeQuietHours(LocalTime from, LocalTime to) {
    if (from.equals(to)) {
      throw new IllegalArgumentException("quiet hours must not be empty");
    }
    this.quietFrom = from;
    this.quietTo = to;
  }

  /**
   * Records who saved the choices.
   *
   * @param userId the login
   */
  public void changedBy(UUID userId) {
    this.updatedBy = userId;
  }

  /**
   * Reports whether a time of day falls in quiet hours, which may run past midnight.
   *
   * @param time the time of day, India time
   * @return {@code true} if inside quiet hours
   */
  public boolean isQuiet(LocalTime time) {
    return quietFrom.isBefore(quietTo)
        ? !time.isBefore(quietFrom) && time.isBefore(quietTo)
        : !time.isBefore(quietFrom) || time.isBefore(quietTo);
  }
}
