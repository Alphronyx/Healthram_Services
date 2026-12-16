/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service.impl;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.healthram.domain.patient.dto.event.UnservedAreaSignupEvent;

import lombok.extern.slf4j.Slf4j;

/**
 * Tells support that a patient signed up where we do not deliver yet (screen 1.9), once the profile
 * is saved. Until the support console and its ticket queue exist, the alert is a structured log
 * line at {@code WARN}, which the log pipeline routes to the support channel. The patient's name
 * and number are not logged; support finds them by the HealthRam number.
 */
@Slf4j
@Component
public class UnservedAreaSignupListener {

  /**
   * Raises the support alert.
   *
   * @param event the sign-up
   */
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onUnservedAreaSignup(UnservedAreaSignupEvent event) {
    log.warn(
        "support_followup reason=unserved_pincode uhid={} pincode={} city={} sms_requested={}",
        event.uhid(),
        event.pincode(),
        event.city().replaceAll("[\\p{Cntrl}\"\\\\]", "_"),
        event.smsRequested());
  }
}
