/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.service;

import java.util.List;
import java.util.UUID;

import com.healthram.domain.pharmacy.entity.Pharmacy;

public interface PharmacyService {

  Pharmacy findById(UUID id);

  List<Pharmacy> findActiveByPinCode(String pinCode);
}
