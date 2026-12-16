/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import com.healthram.domain.patient.dto.response.WaitlistDelivery;

/**
 * The patients waiting for an SMS when delivery starts in their PIN code (screen 1.9), as a send
 * queue for the notification job. Each method is its own short transaction; the SMS itself is sent
 * between {@link #claimDue} and the outcome, outside any transaction.
 */
public interface DeliveryWaitlistService {

  /**
   * Claims the entries whose PIN code is now served, so that no other instance sends them.
   *
   * @param limit the most to claim
   * @param maxAttempts entries already tried this often are left alone
   * @param lease how long the claim holds if no outcome is reported
   * @return the SMS messages to send
   */
  List<WaitlistDelivery> claimDue(int limit, int maxAttempts, Duration lease);

  /**
   * Reports that the SMS was sent; the entry is closed.
   *
   * @param id the entry
   */
  void markSent(UUID id);

  /**
   * Reports a failed attempt.
   *
   * @param id the entry
   * @param retryAfter how long to wait before the next attempt
   * @param error what went wrong, without personal data
   */
  void markFailed(UUID id, Duration retryAfter, String error);
}
