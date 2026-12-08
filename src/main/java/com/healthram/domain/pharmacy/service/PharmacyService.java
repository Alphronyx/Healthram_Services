/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.service;

import com.healthram.domain.pharmacy.entity.Pharmacy;
import java.util.List;
import java.util.UUID;

public interface PharmacyService {

  Pharmacy findById(UUID id);

  List<Pharmacy> findActiveByPinCode(String pinCode);
}
