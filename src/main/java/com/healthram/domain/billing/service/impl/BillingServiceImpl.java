/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.billing.service.impl;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.constant.ErrorCodes;
import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.billing.entity.Invoice;
import com.healthram.domain.billing.repository.InvoiceRepository;
import com.healthram.domain.billing.service.BillingService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class BillingServiceImpl implements BillingService {

  private final InvoiceRepository invoiceRepository;

  @Override
  @Transactional(readOnly = true)
  public Invoice findByOrderId(UUID orderId) {
    return invoiceRepository
        .findByOrderId(orderId)
        .orElseThrow(
            () ->
                new HealthRamException(
                    ErrorCodes.HRBIL001,
                    "Invoice not found for order: " + orderId,
                    HttpStatus.NOT_FOUND));
  }

  @Override
  @Transactional(readOnly = true)
  public List<Invoice> findAllByPatientId(UUID patientId) {
    return invoiceRepository.findByPatientIdOrderByCreatedAtDesc(patientId);
  }
}
