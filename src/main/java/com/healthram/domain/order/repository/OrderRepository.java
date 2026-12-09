/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.order.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.healthram.domain.order.entity.Order;

@Repository
public interface OrderRepository extends JpaRepository<Order, UUID> {

  List<Order> findByPatientIdOrderByCreatedAtDesc(UUID patientId);

  Optional<Order> findByOrderNumber(String orderNumber);
}
