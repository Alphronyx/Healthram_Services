/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.domain.reference.entity.PincodeServiceArea;
import com.healthram.domain.reference.repository.PincodeServiceAreaRepository;
import com.healthram.domain.reference.service.ServiceAreaService;

import lombok.RequiredArgsConstructor;

/** Reads the PIN code table. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ServiceAreaServiceImpl implements ServiceAreaService {

  private final PincodeServiceAreaRepository pincodes;

  /** {@inheritDoc} */
  @Override
  public boolean isServiceable(String pincode) {
    return pincode != null
        && pincodes.findById(pincode).map(PincodeServiceArea::isServiceable).orElse(false);
  }
}
