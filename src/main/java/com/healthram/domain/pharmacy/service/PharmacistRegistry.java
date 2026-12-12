/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.service;

import java.util.Optional;
import java.util.UUID;

import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.pharmacy.dto.request.PharmacistRegistrationRequest;
import com.healthram.domain.pharmacy.dto.response.PharmacistRegistrationResponse;

/**
 * Pharmacists' council registrations ({@code pharmacy.pharmacist}). A registration belongs to the
 * person; HealthRam's own reviewing pharmacists have no pharmacy.
 */
public interface PharmacistRegistry {

  /**
   * Records a registration, in the caller's transaction.
   *
   * @param userId the pharmacist's staff account
   * @param pharmacyId the partner pharmacy, or {@code null} for HealthRam pharmacists
   * @param fullName the name as registered
   * @param registration the council registration
   * @throws HealthRamException with {@code DUPLICATE_RESOURCE} if the registration or the person is
   *     already on record
   */
  void register(
      UUID userId, UUID pharmacyId, String fullName, PharmacistRegistrationRequest registration);

  /**
   * Returns a person's registration.
   *
   * @param userId the staff account
   * @return the registration, if any
   */
  Optional<PharmacistRegistrationResponse> find(UUID userId);
}
