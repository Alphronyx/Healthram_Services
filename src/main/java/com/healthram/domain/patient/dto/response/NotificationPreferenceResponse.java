/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.response;

import java.time.LocalTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.healthram.domain.patient.enums.MessageType;
import com.healthram.domain.patient.enums.NotificationChannel;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Screen 5.4 as saved.
 *
 * @param messages each kind of message, in screen order, with its channel
 * @param smsBackup "SMS if a message is not delivered"
 * @param dndFallback WhatsApp or app notification when Do Not Disturb blocks SMS
 * @param missedDoseCall a voice call for missed doses
 * @param quietFrom start of quiet hours, India time
 * @param quietTo end of quiet hours, India time
 * @param canEdit {@code true} if the caller may change the choices
 */
public record NotificationPreferenceResponse(
    List<Message> messages,
    boolean smsBackup,
    boolean dndFallback,
    boolean missedDoseCall,
    @Schema(type = "string", example = "22:00") @JsonFormat(pattern = "HH:mm") LocalTime quietFrom,
    @Schema(type = "string", example = "07:00") @JsonFormat(pattern = "HH:mm") LocalTime quietTo,
    boolean canEdit) {

  /** Makes the list immutable. */
  public NotificationPreferenceResponse {
    messages = List.copyOf(messages);
  }

  /**
   * One row of "What to send, and where".
   *
   * @param type the kind of message
   * @param channel where it goes
   * @param canTurnOff {@code false} for essential messages, which offer no OFF
   * @param allowedChannels the channels the patient may pick now, given their consents
   */
  @Schema(name = "NotificationPreferenceMessage", description = "One kind of message")
  public record Message(
      MessageType type,
      NotificationChannel channel,
      boolean canTurnOff,
      List<NotificationChannel> allowedChannels) {

    /** Makes the list immutable. */
    public Message {
      allowedChannels = List.copyOf(allowedChannels);
    }
  }
}
