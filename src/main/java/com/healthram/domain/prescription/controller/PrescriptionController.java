/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.prescription.controller;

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
import com.healthram.domain.prescription.dto.response.PrescriptionResponse;
import com.healthram.domain.prescription.service.PrescriptionService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** Prescription management endpoints. TODO: Add upload endpoint when S3 integration is ready. */
@RestController
@RequestMapping(AppConstants.API_V1 + "/prescriptions")
@RequiredArgsConstructor
@Tag(name = "Prescription", description = "Prescription upload, review and verification")
public class PrescriptionController {

  private final PrescriptionService prescriptionService;

  @GetMapping
  @Operation(summary = "Get all prescriptions for the authenticated patient")
  public ResponseEntity<ApiResponse<List<PrescriptionResponse>>> getMyPrescriptions(
      Authentication authentication) {
    var patientId = UUID.fromString(authentication.getName());
    return ResponseEntity.ok(
        ApiResponse.ok(
            "Prescriptions retrieved", prescriptionService.findAllByPatientId(patientId)));
  }

  @GetMapping("/{id}")
  @Operation(summary = "Get a single prescription by ID")
  public ResponseEntity<ApiResponse<PrescriptionResponse>> getById(@PathVariable UUID id) {
    return ResponseEntity.ok(
        ApiResponse.ok("Prescription retrieved", prescriptionService.findById(id)));
  }
}
