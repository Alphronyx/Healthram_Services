/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.service.impl;

import java.time.Clock;

import org.springframework.stereotype.Service;

import com.healthram.common.util.IndianTime;
import com.healthram.domain.notification.config.DeliveryWaitlistProperties;
import com.healthram.domain.notification.service.DeliveryNoticeService;
import com.healthram.domain.notification.service.SmsService;
import com.healthram.domain.patient.dto.response.WaitlistDelivery;
import com.healthram.domain.patient.service.DeliveryWaitlistService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * {@link DeliveryNoticeService}: claims a batch from the delivery waitlist, sends each SMS outside
 * any transaction, and reports each outcome. A failure waits with exponential backoff; after the
 * last allowed attempt the message is given up and logged for support.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeliveryNoticeServiceImpl implements DeliveryNoticeService {

  private final DeliveryWaitlistService waitlist;
  private final SmsService sms;
  private final DeliveryWaitlistProperties properties;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  public int sendDue() {
    if (!properties.isSendingTime(IndianTime.timeOfDay(clock))) {
      return 0;
    }
    var due =
        waitlist.claimDue(properties.batchSize(), properties.maxAttempts(), properties.lease());
    int sent = 0;
    for (var delivery : due) {
      if (send(delivery)) {
        sent++;
      }
    }
    if (!due.isEmpty()) {
      log.info("delivery_notice batch claimed={} sent={}", due.size(), sent);
    }
    return sent;
  }

  private boolean send(WaitlistDelivery delivery) {
    try {
      sms.sendDeliveryAvailable(delivery.mobileE164(), delivery.languageCode(), delivery.pincode());
    } catch (RuntimeException e) {
      var error = e.getClass().getSimpleName() + ": " + e.getMessage();
      waitlist.markFailed(delivery.id(), properties.backoffAfter(delivery.attempt()), error);
      if (delivery.attempt() >= properties.maxAttempts()) {
        log.error("delivery_notice given_up {} after {} attempts", delivery, delivery.attempt());
      } else {
        log.warn("delivery_notice failed {}: {}", delivery, e.getClass().getSimpleName());
      }
      return false;
    }
    waitlist.markSent(delivery.id());
    return true;
  }
}
