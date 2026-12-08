/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.billing.service;

import com.healthram.domain.billing.entity.Invoice;
import java.util.List;
import java.util.UUID;

public interface BillingService {

  Invoice findByOrderId(UUID orderId);

  List<Invoice> findAllByPatientId(UUID patientId);
}
