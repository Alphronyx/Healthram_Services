/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.delivery.service;

import java.util.UUID;

import com.healthram.domain.delivery.entity.Delivery;

public interface DeliveryService {

  Delivery findByOrderId(UUID orderId);

  void confirmDelivery(UUID orderId, String otp);
}
