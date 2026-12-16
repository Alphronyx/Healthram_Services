/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.patient.entity.Guardian;

/** Reads and writes {@code patient.guardian}. */
public interface GuardianRepository extends JpaRepository<Guardian, UUID> {}
