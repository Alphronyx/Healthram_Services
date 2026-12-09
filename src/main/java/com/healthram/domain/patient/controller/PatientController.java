/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.controller;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.constant.AppConstants;
import com.healthram.common.response.ApiResponse;
import com.healthram.domain.patient.dto.request.RegisterPatientRequest;
import com.healthram.domain.patient.dto.response.PatientProfileResponse;
import com.healthram.domain.patient.service.PatientService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** Patient profile endpoints. */
@RestController
@RequestMapping(AppConstants.API_V1 + "/patients")
@RequiredArgsConstructor
@Tag(name = "Patient", description = "Patient profile management")
public class PatientController {

  private final PatientService patientService;

  @GetMapping("/me")
  @Operation(summary = "Get current patient profile")
  public ResponseEntity<ApiResponse<PatientProfileResponse>> getMyProfile(
      Authentication authentication) {
    var patientId = UUID.fromString(authentication.getName());
    return ResponseEntity.ok(
        ApiResponse.ok("Profile retrieved", patientService.findById(patientId)));
  }

  @PutMapping("/me")
  @Operation(summary = "Create or update patient profile (steps 1–5 of sign-up)")
  public ResponseEntity<ApiResponse<PatientProfileResponse>> updateMyProfile(
      Authentication authentication, @Valid @RequestBody RegisterPatientRequest request) {
    var patientId = UUID.fromString(authentication.getName());
    var result = patientService.registerOrUpdateProfile(patientId, request);
    return ResponseEntity.ok(ApiResponse.ok("Profile updated", result));
  }
}
