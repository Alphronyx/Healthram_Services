/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.reference.entity.PincodeServiceArea;

/** Reads {@code ref.pincode_service_area}. */
public interface PincodeServiceAreaRepository extends JpaRepository<PincodeServiceArea, String> {}
