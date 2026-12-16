/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service;

/**
 * Sends the "delivery has started" SMS to patients who asked for it on screen 1.9, once their PIN
 * code is opened for delivery. Run on a schedule; safe to run on several instances at once.
 */
public interface DeliveryNoticeService {

  /**
   * Sends one batch of due messages, if it is daytime in India.
   *
   * @return how many were sent
   */
  int sendDue();
}
