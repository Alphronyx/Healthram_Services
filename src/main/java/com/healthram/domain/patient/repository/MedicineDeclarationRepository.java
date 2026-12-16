/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.patient.entity.MedicineDeclaration;

/** Reads and writes {@code patient.medicine_declaration}, one row per patient. */
public interface MedicineDeclarationRepository extends JpaRepository<MedicineDeclaration, UUID> {}
