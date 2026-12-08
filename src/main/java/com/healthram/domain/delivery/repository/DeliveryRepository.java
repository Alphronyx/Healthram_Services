/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.delivery.repository;

import com.healthram.domain.delivery.entity.Delivery;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface DeliveryRepository extends JpaRepository<Delivery, UUID> {

  Optional<Delivery> findByOrderId(UUID orderId);
}
