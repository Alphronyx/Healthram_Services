/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.prescription.service.impl;

import com.healthram.common.exception.PrescriptionException;
import com.healthram.domain.prescription.dto.response.PrescriptionResponse;
import com.healthram.domain.prescription.mapper.PrescriptionMapper;
import com.healthram.domain.prescription.repository.PrescriptionRepository;
import com.healthram.domain.prescription.service.PrescriptionService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PrescriptionServiceImpl implements PrescriptionService {

  private final PrescriptionRepository prescriptionRepository;
  private final PrescriptionMapper prescriptionMapper;

  @Override
  @Transactional(readOnly = true)
  public List<PrescriptionResponse> findAllByPatientId(UUID patientId) {
    return prescriptionRepository.findByPatientIdOrderByCreatedAtDesc(patientId).stream()
        .map(prescriptionMapper::toResponse)
        .toList();
  }

  @Override
  @Transactional(readOnly = true)
  public PrescriptionResponse findById(UUID prescriptionId) {
    return prescriptionRepository
        .findById(prescriptionId)
        .map(prescriptionMapper::toResponse)
        .orElseThrow(
            () -> new PrescriptionException("Prescription not found: " + prescriptionId));
  }
}
