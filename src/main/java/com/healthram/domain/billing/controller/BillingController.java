/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.billing.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.constant.AppConstants;
import com.healthram.common.response.ApiResponse;
import com.healthram.domain.billing.entity.Invoice;
import com.healthram.domain.billing.service.BillingService;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping(AppConstants.API_V1 + "/billing")
@RequiredArgsConstructor
@Tag(name = "Billing", description = "Invoices and payment history")
public class BillingController {

  private final BillingService billingService;

  @GetMapping("/invoices")
  public ResponseEntity<ApiResponse<List<Invoice>>> getMyInvoices(Authentication authentication) {
    var patientId = UUID.fromString(authentication.getName());
    return ResponseEntity.ok(
        ApiResponse.ok("Invoices retrieved", billingService.findAllByPatientId(patientId)));
  }

  @GetMapping("/invoices/orders/{orderId}")
  public ResponseEntity<ApiResponse<Invoice>> getByOrderId(@PathVariable UUID orderId) {
    return ResponseEntity.ok(
        ApiResponse.ok("Invoice retrieved", billingService.findByOrderId(orderId)));
  }
}
