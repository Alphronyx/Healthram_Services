/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.billing.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.healthram.domain.billing.entity.Invoice;

@Repository
public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {

  Optional<Invoice> findByOrderId(UUID orderId);

  List<Invoice> findByPatientIdOrderByCreatedAtDesc(UUID patientId);
}
