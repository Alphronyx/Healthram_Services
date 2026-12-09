/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.delivery.service.impl;

import java.time.Instant;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.constant.ErrorCodes;
import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.delivery.entity.Delivery;
import com.healthram.domain.delivery.repository.DeliveryRepository;
import com.healthram.domain.delivery.service.DeliveryService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeliveryServiceImpl implements DeliveryService {

  private final DeliveryRepository deliveryRepository;

  @Override
  @Transactional(readOnly = true)
  public Delivery findByOrderId(UUID orderId) {
    return deliveryRepository
        .findByOrderId(orderId)
        .orElseThrow(
            () ->
                new HealthRamException(
                    ErrorCodes.HRDEL002,
                    "Delivery not found for order: " + orderId,
                    HttpStatus.NOT_FOUND));
  }

  @Override
  @Transactional
  public void confirmDelivery(UUID orderId, String otp) {
    var delivery = findByOrderId(orderId);

    if (Boolean.TRUE.equals(delivery.getIsOtpVerified())) {
      throw new HealthRamException(
          ErrorCodes.HRDEL003, "Delivery already confirmed", HttpStatus.CONFLICT);
    }
    if (!otp.equals(delivery.getOtp())) {
      throw new HealthRamException(
          ErrorCodes.HRDEL001, "Invalid delivery OTP", HttpStatus.BAD_REQUEST);
    }

    delivery.setIsOtpVerified(true);
    delivery.setVerifiedAt(Instant.now());
    deliveryRepository.save(delivery);
    log.info("Delivery confirmed for orderId={}", orderId);
  }
}
