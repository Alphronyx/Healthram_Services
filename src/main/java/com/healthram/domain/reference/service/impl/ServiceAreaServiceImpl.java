/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.service.impl;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.domain.reference.dto.request.ServiceAreaUpdateRequest;
import com.healthram.domain.reference.dto.response.ServiceAreaResponse;
import com.healthram.domain.reference.entity.PincodeServiceArea;
import com.healthram.domain.reference.repository.PincodeServiceAreaRepository;
import com.healthram.domain.reference.service.ServiceAreaService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Reads and maintains the PIN code table. */
@Slf4j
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

  /** {@inheritDoc} */
  @Override
  public ServiceAreaResponse lookup(String pincode) {
    return pincodes
        .findById(pincode)
        .map(ServiceAreaServiceImpl::toResponse)
        .orElseGet(() -> ServiceAreaResponse.unknown(pincode));
  }

  @Override
  @Transactional
  public ServiceAreaResponse update(
      String pincode, ServiceAreaUpdateRequest request, UUID actorId) {
    var area = pincodes.findById(pincode).orElseGet(() -> PincodeServiceArea.create(pincode));
    var wasServiceable = area.getCity() != null && area.isServiceable();
    area.update(
        request.city().strip(),
        request.state().strip(),
        request.serviceable(),
        request.expressAvailable(),
        request.coldChainAvailable());
    var saved = pincodes.saveAndFlush(area);
    log.info(
        "service_area_changed pincode={} serviceable={}->{} express={} cold_chain={} by={}",
        pincode,
        wasServiceable,
        saved.isServiceable(),
        saved.isExpressAvailable(),
        saved.isColdChainAvailable(),
        actorId);
    return toResponse(saved);
  }

  private static ServiceAreaResponse toResponse(PincodeServiceArea area) {
    return new ServiceAreaResponse(
        area.getPincode(),
        true,
        area.isServiceable(),
        area.getCity(),
        area.getState(),
        area.isExpressAvailable(),
        area.isColdChainAvailable());
  }
}
