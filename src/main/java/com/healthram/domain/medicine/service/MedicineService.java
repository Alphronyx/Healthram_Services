/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.medicine.service;

import java.util.List;
import java.util.UUID;

import com.healthram.domain.medicine.entity.Medicine;

public interface MedicineService {

  List<Medicine> search(String query);

  Medicine findById(UUID id);
}
