/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.notification.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import com.healthram.domain.notification.service.DeliveryNoticeService;

import lombok.RequiredArgsConstructor;

/**
 * Runs the "delivery has started" SMS job every {@code interval}. Every instance runs it; the
 * waitlist claim keeps them from sending the same message. Off when {@code
 * healthram.notification.delivery-waitlist.enabled} is false.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "healthram.notification.delivery-waitlist", name = "enabled")
@RequiredArgsConstructor
public class DeliveryNoticeSchedule {

  private final DeliveryNoticeService deliveryNotices;

  /** Sends one batch. A failure is logged by the scheduler and the next run tries again. */
  @Scheduled(
      initialDelayString = "${healthram.notification.delivery-waitlist.interval}",
      fixedDelayString = "${healthram.notification.delivery-waitlist.interval}")
  public void run() {
    deliveryNotices.sendDue();
  }
}
