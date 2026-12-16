/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.domain.patient.dto.response.WaitlistDelivery;
import com.healthram.domain.patient.repository.DeliveryWaitlistQueue;
import com.healthram.domain.patient.service.DeliveryWaitlistService;

import lombok.RequiredArgsConstructor;

/** {@link DeliveryWaitlistService} over {@code patient.delivery_waitlist}. */
@Service
@RequiredArgsConstructor
public class DeliveryWaitlistServiceImpl implements DeliveryWaitlistService {

  private final DeliveryWaitlistQueue queue;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  @Transactional
  public List<WaitlistDelivery> claimDue(int limit, int maxAttempts, Duration lease) {
    var now = clock.instant();
    return queue.claim(limit, maxAttempts, now, now.plus(lease));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void markSent(UUID id) {
    queue.markSent(id, clock.instant());
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void markFailed(UUID id, Duration retryAfter, String error) {
    queue.markFailed(id, clock.instant().plus(retryAfter), error);
  }
}
