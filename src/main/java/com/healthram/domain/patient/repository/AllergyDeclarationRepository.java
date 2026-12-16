/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.patient.entity.AllergyDeclaration;

/** Reads and writes {@code patient.allergy_declaration}, keyed by patient. */
public interface AllergyDeclarationRepository extends JpaRepository<AllergyDeclaration, UUID> {}
