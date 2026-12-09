/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.billing.service;

import java.util.List;
import java.util.UUID;

import com.healthram.domain.billing.entity.Invoice;

public interface BillingService {

  Invoice findByOrderId(UUID orderId);

  List<Invoice> findAllByPatientId(UUID patientId);
}
