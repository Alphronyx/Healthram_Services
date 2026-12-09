/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.healthram.domain.pharmacy.entity.Pharmacy;
import com.healthram.domain.pharmacy.enums.PharmacyStatus;

@Repository
public interface PharmacyRepository extends JpaRepository<Pharmacy, UUID> {

  List<Pharmacy> findByPinCodeAndStatus(String pinCode, PharmacyStatus status);
}
