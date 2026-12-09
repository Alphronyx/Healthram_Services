/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.support.service;

import java.util.List;
import java.util.UUID;

import com.healthram.domain.support.entity.SupportTicket;

public interface SupportTicketService {

  List<SupportTicket> findAllByPatientId(UUID patientId);

  SupportTicket findById(UUID ticketId);
}
