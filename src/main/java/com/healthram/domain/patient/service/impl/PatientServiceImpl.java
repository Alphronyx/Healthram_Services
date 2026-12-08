/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service.impl;

import com.healthram.common.exception.PatientNotFoundException;
import com.healthram.domain.patient.dto.request.RegisterPatientRequest;
import com.healthram.domain.patient.dto.response.PatientProfileResponse;
import com.healthram.domain.patient.mapper.PatientMapper;
import com.healthram.domain.patient.repository.PatientRepository;
import com.healthram.domain.patient.service.PatientService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Default implementation of {@link PatientService}. */
@Slf4j
@Service
@RequiredArgsConstructor
public class PatientServiceImpl implements PatientService {

  private final PatientRepository patientRepository;
  private final PatientMapper patientMapper;

  @Override
  @Transactional
  public PatientProfileResponse registerOrUpdateProfile(
      UUID patientId, RegisterPatientRequest request) {
    var patient =
        patientRepository
            .findById(patientId)
            .orElseThrow(
                () -> new PatientNotFoundException("Patient not found: " + patientId));

    patient.setFullName(request.fullName());
    patient.setDateOfBirth(request.dateOfBirth());
    patient.setGender(request.gender());
    patient.setEmail(request.email());
    patient.setLanguagePreference(request.languagePreference());
    patient.setIsProfileComplete(true);

    var saved = patientRepository.save(patient);
    log.info("Patient profile updated: patientId={}", patientId);
    return patientMapper.toResponse(saved);
  }

  @Override
  @Transactional(readOnly = true)
  public PatientProfileResponse findById(UUID patientId) {
    return patientRepository
        .findById(patientId)
        .map(patientMapper::toResponse)
        .orElseThrow(() -> new PatientNotFoundException("Patient not found: " + patientId));
  }
}
