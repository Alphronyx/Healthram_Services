/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.consent.entity.ConsentType;

/** Reads {@code consent.consent_type}. */
public interface ConsentTypeRepository extends JpaRepository<ConsentType, String> {}
