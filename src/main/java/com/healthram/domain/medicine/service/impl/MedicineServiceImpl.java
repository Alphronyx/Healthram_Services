/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.medicine.service.impl;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.constant.ErrorCodes;
import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.medicine.entity.Medicine;
import com.healthram.domain.medicine.repository.MedicineRepository;
import com.healthram.domain.medicine.service.MedicineService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MedicineServiceImpl implements MedicineService {

  private final MedicineRepository medicineRepository;

  @Override
  @Transactional(readOnly = true)
  public List<Medicine> search(String query) {
    return medicineRepository.findByNameContainingIgnoreCaseAndIsActiveTrue(query);
  }

  @Override
  @Transactional(readOnly = true)
  public Medicine findById(UUID id) {
    return medicineRepository
        .findById(id)
        .orElseThrow(
            () ->
                new HealthRamException(
                    ErrorCodes.HRMED001, "Medicine not found: " + id, HttpStatus.NOT_FOUND));
  }
}
