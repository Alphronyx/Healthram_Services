/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.pharmacy.entity.Pharmacy;

/** Reads and writes {@code pharmacy.pharmacy}. */
public interface PharmacyRepository extends JpaRepository<Pharmacy, UUID> {}
