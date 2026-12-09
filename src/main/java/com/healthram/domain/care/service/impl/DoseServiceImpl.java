/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.care.service.impl;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.domain.care.entity.DoseSchedule;
import com.healthram.domain.care.repository.DoseScheduleRepository;
import com.healthram.domain.care.service.DoseService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DoseServiceImpl implements DoseService {

  private final DoseScheduleRepository doseScheduleRepository;

  @Override
  @Transactional(readOnly = true)
  public List<DoseSchedule> getTodaysDoses(UUID patientId) {
    return doseScheduleRepository.findByPatientIdAndIsActiveTrue(patientId);
  }
}
