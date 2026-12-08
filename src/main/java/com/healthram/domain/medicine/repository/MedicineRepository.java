/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.medicine.repository;

import com.healthram.domain.medicine.entity.Medicine;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MedicineRepository extends JpaRepository<Medicine, UUID> {

  List<Medicine> findByNameContainingIgnoreCaseAndIsActiveTrue(String name);
}
