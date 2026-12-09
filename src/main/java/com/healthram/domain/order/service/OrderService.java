/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.order.service;

import java.util.List;
import java.util.UUID;

import com.healthram.domain.order.entity.Order;

/** TODO: Define full contract when order placement flow is confirmed. */
public interface OrderService {

  List<Order> findAllByPatientId(UUID patientId);

  Order findById(UUID orderId);
}
