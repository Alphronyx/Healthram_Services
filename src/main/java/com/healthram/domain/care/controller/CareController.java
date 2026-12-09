/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.care.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.constant.AppConstants;
import com.healthram.common.response.ApiResponse;
import com.healthram.domain.care.entity.DoseSchedule;
import com.healthram.domain.care.service.DoseService;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** Care / daily doses – MVP1B. */
@RestController
@RequestMapping(AppConstants.API_V1 + "/care")
@RequiredArgsConstructor
@Tag(name = "Care", description = "Daily dose schedule and adherence tracking (MVP1B)")
public class CareController {

  private final DoseService doseService;

  @GetMapping("/doses/today")
  public ResponseEntity<ApiResponse<List<DoseSchedule>>> getTodaysDoses(
      Authentication authentication) {
    var patientId = UUID.fromString(authentication.getName());
    return ResponseEntity.ok(
        ApiResponse.ok("Today's doses", doseService.getTodaysDoses(patientId)));
  }
}
