/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.order.service;

import com.healthram.domain.order.entity.Order;
import java.util.List;
import java.util.UUID;

/** TODO: Define full contract when order placement flow is confirmed. */
public interface OrderService {

  List<Order> findAllByPatientId(UUID patientId);

  Order findById(UUID orderId);
}
