/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.healthram.domain.patient.enums.NotificationChannel;

/**
 * How one message should be sent, worked out from the patient's choices on screen 5.4. For the code
 * that sends messages; not shown to the apps.
 *
 * @param channel the channel to try first; {@link NotificationChannel#OFF} means do not send
 * @param fallbacks the channels to try, in order, if the first is not delivered
 * @param holdUntil when to send, if quiet hours are on now; {@code null} to send now
 */
public record NotificationRoute(
    NotificationChannel channel, List<NotificationChannel> fallbacks, Instant holdUntil) {

  /** Makes the list immutable. */
  public NotificationRoute {
    fallbacks = List.copyOf(fallbacks);
  }

  /**
   * Reports whether the message should be sent at all.
   *
   * @return {@code false} if the patient turned this kind of message off
   */
  public boolean send() {
    return channel != NotificationChannel.OFF;
  }

  /**
   * Returns when to send, if not now.
   *
   * @return the end of quiet hours, if the message must wait
   */
  public Optional<Instant> held() {
    return Optional.ofNullable(holdUntil);
  }
}
