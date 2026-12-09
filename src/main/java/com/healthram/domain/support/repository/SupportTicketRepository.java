/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.support.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.healthram.domain.support.entity.SupportTicket;

@Repository
public interface SupportTicketRepository extends JpaRepository<SupportTicket, UUID> {

  List<SupportTicket> findByPatientIdOrderByCreatedAtDesc(UUID patientId);
}
