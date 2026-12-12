/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.service.impl;

import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.pharmacy.dto.request.PharmacistRegistrationRequest;
import com.healthram.domain.pharmacy.dto.response.PharmacistRegistrationResponse;
import com.healthram.domain.pharmacy.entity.Pharmacist;
import com.healthram.domain.pharmacy.repository.PharmacistRepository;
import com.healthram.domain.pharmacy.service.PharmacistRegistry;

import lombok.RequiredArgsConstructor;

/** Stores pharmacists' council registrations. */
@Service
@RequiredArgsConstructor
@Transactional
public class PharmacistRegistryImpl implements PharmacistRegistry {

  private final PharmacistRepository pharmacists;

  /** {@inheritDoc} */
  @Override
  public void register(
      UUID userId, UUID pharmacyId, String fullName, PharmacistRegistrationRequest registration) {
    var council = registration.council().strip();
    var number = registration.registrationNo().strip();
    if (pharmacists.findByUserId(userId).isPresent()
        || pharmacists.existsByCouncilAndRegistrationNo(council, number)) {
      throw new HealthRamException(ErrorCode.DUPLICATE_RESOURCE);
    }
    pharmacists.save(
        Pharmacist.register(
            userId, pharmacyId, fullName, council, number, registration.registrationExpiry()));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public Optional<PharmacistRegistrationResponse> find(UUID userId) {
    return pharmacists.findByUserId(userId).map(PharmacistRegistryImpl::toResponse);
  }

  static PharmacistRegistrationResponse toResponse(Pharmacist pharmacist) {
    return new PharmacistRegistrationResponse(
        pharmacist.getCouncil(),
        pharmacist.getRegistrationNo(),
        pharmacist.getRegistrationExpiry(),
        pharmacist.getHprId());
  }
}
