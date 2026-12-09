/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.constant.AppConstants;
import com.healthram.common.response.ApiResponse;
import com.healthram.domain.pharmacy.entity.Pharmacy;
import com.healthram.domain.pharmacy.service.PharmacyService;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** TODO: Add onboarding, fulfilment and delivery-handover endpoints. */
@RestController
@RequestMapping(AppConstants.API_V1 + "/pharmacies")
@RequiredArgsConstructor
@Tag(name = "Pharmacy", description = "Partner pharmacy onboarding and fulfilment")
public class PharmacyController {

  private final PharmacyService pharmacyService;

  @GetMapping("/{id}")
  public ResponseEntity<ApiResponse<Pharmacy>> getById(@PathVariable UUID id) {
    return ResponseEntity.ok(ApiResponse.ok("Pharmacy retrieved", pharmacyService.findById(id)));
  }

  @GetMapping
  public ResponseEntity<ApiResponse<List<Pharmacy>>> findByPin(@RequestParam String pinCode) {
    return ResponseEntity.ok(
        ApiResponse.ok("Pharmacies retrieved", pharmacyService.findActiveByPinCode(pinCode)));
  }
}
