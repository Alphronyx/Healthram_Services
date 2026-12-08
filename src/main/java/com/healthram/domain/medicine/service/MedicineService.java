/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.medicine.service;

import com.healthram.domain.medicine.entity.Medicine;
import java.util.List;
import java.util.UUID;

public interface MedicineService {

  List<Medicine> search(String query);

  Medicine findById(UUID id);
}
