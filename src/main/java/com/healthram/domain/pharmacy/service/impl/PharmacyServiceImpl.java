/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.service.impl;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.constant.ErrorCodes;
import com.healthram.common.exception.PharmacyException;
import com.healthram.domain.pharmacy.entity.Pharmacy;
import com.healthram.domain.pharmacy.enums.PharmacyStatus;
import com.healthram.domain.pharmacy.repository.PharmacyRepository;
import com.healthram.domain.pharmacy.service.PharmacyService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PharmacyServiceImpl implements PharmacyService {

  private final PharmacyRepository pharmacyRepository;

  @Override
  @Transactional(readOnly = true)
  public Pharmacy findById(UUID id) {
    return pharmacyRepository
        .findById(id)
        .orElseThrow(
            () ->
                new PharmacyException(
                    ErrorCodes.HRPHA002, "Pharmacy not found: " + id, HttpStatus.NOT_FOUND));
  }

  @Override
  @Transactional(readOnly = true)
  public List<Pharmacy> findActiveByPinCode(String pinCode) {
    return pharmacyRepository.findByPinCodeAndStatus(pinCode, PharmacyStatus.ACTIVE);
  }
}
