/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.request;

import java.time.LocalTime;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.healthram.domain.patient.enums.MessageType;
import com.healthram.domain.patient.enums.NotificationChannel;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Changes on screen 5.4. Only what is sent changes; the screen sends one switch at a time.
 *
 * @param channels where each kind of message goes, for example {@code {"DOSE_REMINDERS": "SMS"}}
 * @param smsBackup "SMS if a message is not delivered"
 * @param dndFallback "If Do Not Disturb blocks SMS, send it on WhatsApp or as an app notification"
 * @param missedDoseCall "Voice call for missed doses"
 * @param quietFrom start of quiet hours, India time; with {@code quietTo}
 * @param quietTo end of quiet hours, India time; with {@code quietFrom}
 */
public record NotificationPreferenceRequest(
    @Schema(example = "{\"DOSE_REMINDERS\": \"SMS\"}")
        Map<MessageType, NotificationChannel> channels,
    Boolean smsBackup,
    Boolean dndFallback,
    Boolean missedDoseCall,
    @Schema(type = "string", example = "22:00") @JsonFormat(pattern = "HH:mm") LocalTime quietFrom,
    @Schema(type = "string", example = "07:00") @JsonFormat(pattern = "HH:mm") LocalTime quietTo) {

  /** Makes the map immutable. */
  public NotificationPreferenceRequest {
    channels = channels == null ? Map.of() : Map.copyOf(channels);
  }
}
