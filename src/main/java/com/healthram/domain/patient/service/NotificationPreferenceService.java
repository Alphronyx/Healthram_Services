/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service;

import java.util.UUID;

import com.healthram.domain.patient.dto.request.NotificationPreferenceRequest;
import com.healthram.domain.patient.dto.response.NotificationPreferenceResponse;
import com.healthram.domain.patient.dto.response.NotificationRoute;
import com.healthram.domain.patient.enums.MessageType;

/**
 * Screen 5.4: one main channel per kind of message, a backup for critical messages only, and quiet
 * hours from 10 PM to 7 AM.
 *
 * <p>Rules: order updates and prescription status cannot be off; WhatsApp needs the matching
 * WhatsApp consent; health tips and offers need the marketing consent. If a consent is withdrawn
 * later, WhatsApp messages go as app notifications and tips stop, without changing the saved
 * choice.
 */
public interface NotificationPreferenceService {

  /**
   * Returns the choices, as they will be applied now. Needs the own login or VIEW.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   * @return the choices
   */
  NotificationPreferenceResponse preferences(UUID accountId, UUID patientId);

  /**
   * Changes the choices; only what is sent changes. Needs the own login or MANAGE_CONSENT.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   * @param changes the changes
   * @return the choices as now saved
   */
  NotificationPreferenceResponse update(
      UUID accountId, UUID patientId, NotificationPreferenceRequest changes);

  /**
   * Works out how to send one message now, for the code that sends messages.
   *
   * @param patientId the patient
   * @param type the kind of message
   * @param critical {@code true} for messages that must arrive, such as delivery codes: they skip
   *     quiet hours and may use the Do Not Disturb fallback
   * @return the route
   */
  NotificationRoute route(UUID patientId, MessageType type, boolean critical);
}
