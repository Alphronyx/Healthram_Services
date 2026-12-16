/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.util.IndianTime;
import com.healthram.domain.consent.enums.ConsentKind;
import com.healthram.domain.consent.service.ConsentService;
import com.healthram.domain.patient.dto.request.NotificationPreferenceRequest;
import com.healthram.domain.patient.dto.response.NotificationPreferenceResponse;
import com.healthram.domain.patient.dto.response.NotificationRoute;
import com.healthram.domain.patient.entity.NotificationPreference;
import com.healthram.domain.patient.enums.MessageType;
import com.healthram.domain.patient.enums.NotificationChannel;
import com.healthram.domain.patient.repository.NotificationPreferenceRepository;
import com.healthram.domain.patient.service.NotificationPreferenceService;

import lombok.RequiredArgsConstructor;

/**
 * Implements {@link NotificationPreferenceService}. The screen, the save and the sender all go
 * through {@link #effectiveChannel}, so what the patient sees is what is sent.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class NotificationPreferenceServiceImpl implements NotificationPreferenceService {

  /** The consents that decide which channels are open. */
  private static final Set<ConsentKind> CHANNEL_CONSENTS =
      EnumSet.of(
          ConsentKind.WHATSAPP_ORDER_UPDATES,
          ConsentKind.WHATSAPP_REMINDERS,
          ConsentKind.MARKETING);

  private final PatientAccessGuard guard;
  private final NotificationPreferenceRepository preferences;
  private final ConsentService consents;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public NotificationPreferenceResponse preferences(UUID accountId, UUID patientId) {
    var link = guard.require(accountId, patientId, PatientAccessGuard.READ_HEALTH);
    guard.patient(patientId);
    return toResponse(
        current(patientId, accountId),
        granted(patientId),
        PatientAccessGuard.allows(link, PatientAccessGuard.MANAGE_CONSENTS));
  }

  /** {@inheritDoc} */
  @Override
  public NotificationPreferenceResponse update(
      UUID accountId, UUID patientId, NotificationPreferenceRequest changes) {
    guard.require(accountId, patientId, PatientAccessGuard.MANAGE_CONSENTS);
    guard.patientForUpdate(patientId);
    var granted = granted(patientId);
    var preference = current(patientId, accountId);

    changes
        .channels()
        .forEach(
            (type, channel) -> {
              if (channel == NotificationChannel.OFF && type.essential()) {
                throw new HealthRamException(
                        ErrorCode.VALIDATION_FAILED, type + " cannot be turned off")
                    .withDetail("field", "channels." + type);
              }
              if (!allowedChannels(type, granted).contains(channel)) {
                throw new HealthRamException(
                    ErrorCode.NOTIFICATION_CONSENT_MISSING, type + " by " + channel);
              }
              preference.changeChannel(type, channel);
            });
    preference.changeBackups(changes.smsBackup(), changes.dndFallback(), changes.missedDoseCall());
    if ((changes.quietFrom() == null) != (changes.quietTo() == null)
        || (changes.quietFrom() != null && changes.quietFrom().equals(changes.quietTo()))) {
      throw new HealthRamException(ErrorCode.VALIDATION_FAILED, "quiet hours")
          .withDetail("field", "quietFrom");
    }
    if (changes.quietFrom() != null) {
      preference.changeQuietHours(changes.quietFrom(), changes.quietTo());
    }
    preference.changedBy(accountId);
    return toResponse(preferences.saveAndFlush(preference), granted, true);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public NotificationRoute route(UUID patientId, MessageType type, boolean critical) {
    var preference =
        preferences
            .findById(patientId)
            .orElseGet(() -> NotificationPreference.defaults(patientId, null));
    var granted = granted(patientId);
    var channel = effectiveChannel(preference, type, granted);
    if (channel == NotificationChannel.OFF && critical && !type.marketing()) {
      channel = NotificationChannel.APP;
    }
    if (channel == NotificationChannel.OFF) {
      return new NotificationRoute(channel, List.of(), null);
    }

    var fallbacks = new ArrayList<NotificationChannel>();
    if (preference.isSmsBackup() && channel != NotificationChannel.SMS) {
      fallbacks.add(NotificationChannel.SMS);
    }
    if (critical && preference.isDndFallback()) {
      // When Do Not Disturb blocks the SMS, a critical message still has to arrive.
      for (var other : List.of(NotificationChannel.WHATSAPP, NotificationChannel.APP)) {
        if (other != channel
            && !fallbacks.contains(other)
            && allowedChannels(type, granted).contains(other)) {
          fallbacks.add(other);
        }
      }
    }

    var now = IndianTime.timeOfDay(clock);
    var holdUntil =
        type.heldInQuietHours() && !critical && preference.isQuiet(now)
            ? endOfQuietHours(preference.getQuietTo(), now)
            : null;
    return new NotificationRoute(channel, fallbacks, holdUntil);
  }

  /**
   * The channel a kind of message really goes by: the saved choice, unless a consent it needs has
   * been withdrawn since.
   */
  static NotificationChannel effectiveChannel(
      NotificationPreference preference, MessageType type, Set<ConsentKind> granted) {
    var chosen = preference.channel(type);
    if (type.marketing() && !granted.contains(ConsentKind.MARKETING)) {
      return NotificationChannel.OFF;
    }
    if (chosen == NotificationChannel.WHATSAPP && !granted.contains(type.whatsAppConsent())) {
      return NotificationChannel.APP;
    }
    return chosen;
  }

  /** The channels the patient may pick for a kind of message, given the consents now given. */
  static List<NotificationChannel> allowedChannels(MessageType type, Set<ConsentKind> granted) {
    return Arrays.stream(NotificationChannel.values())
        .filter(channel -> channel != NotificationChannel.OFF || !type.essential())
        .filter(
            channel ->
                channel == NotificationChannel.OFF
                    || !type.marketing()
                    || granted.contains(ConsentKind.MARKETING))
        .filter(
            channel ->
                channel != NotificationChannel.WHATSAPP || granted.contains(type.whatsAppConsent()))
        .toList();
  }

  private Instant endOfQuietHours(LocalTime quietTo, LocalTime now) {
    LocalDate today = IndianTime.today(clock);
    var day = now.isBefore(quietTo) ? today : today.plusDays(1);
    return day.atTime(quietTo).atZone(IndianTime.ZONE).toInstant();
  }

  private NotificationPreference current(UUID patientId, UUID accountId) {
    return preferences
        .findById(patientId)
        .orElseGet(() -> NotificationPreference.defaults(patientId, accountId));
  }

  private Set<ConsentKind> granted(UUID patientId) {
    var granted = EnumSet.noneOf(ConsentKind.class);
    for (var kind : CHANNEL_CONSENTS) {
      if (consents.isGranted(patientId, kind)) {
        granted.add(kind);
      }
    }
    return granted;
  }

  private static NotificationPreferenceResponse toResponse(
      NotificationPreference preference, Set<ConsentKind> granted, boolean canEdit) {
    var messages =
        Arrays.stream(MessageType.values())
            .map(
                type ->
                    new NotificationPreferenceResponse.Message(
                        type,
                        effectiveChannel(preference, type, granted),
                        !type.essential(),
                        allowedChannels(type, granted)))
            .toList();
    return new NotificationPreferenceResponse(
        messages,
        preference.isSmsBackup(),
        preference.isDndFallback(),
        preference.isMissedDoseCall(),
        preference.getQuietFrom(),
        preference.getQuietTo(),
        canEdit);
  }
}
