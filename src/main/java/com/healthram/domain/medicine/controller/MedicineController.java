/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.medicine.controller;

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
import com.healthram.domain.medicine.entity.Medicine;
import com.healthram.domain.medicine.service.MedicineService;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping(AppConstants.API_V1 + "/medicines")
@RequiredArgsConstructor
@Tag(name = "Medicine", description = "Medicine catalogue and search")
public class MedicineController {

  private final MedicineService medicineService;

  @GetMapping
  public ResponseEntity<ApiResponse<List<Medicine>>> search(@RequestParam String q) {
    return ResponseEntity.ok(ApiResponse.ok("Search results", medicineService.search(q)));
  }

  @GetMapping("/{id}")
  public ResponseEntity<ApiResponse<Medicine>> getById(@PathVariable UUID id) {
    return ResponseEntity.ok(ApiResponse.ok("Medicine retrieved", medicineService.findById(id)));
  }
}
