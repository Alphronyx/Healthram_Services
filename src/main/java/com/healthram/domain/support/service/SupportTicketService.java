/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.support.service;

import com.healthram.domain.support.entity.SupportTicket;
import java.util.List;
import java.util.UUID;

public interface SupportTicketService {

  List<SupportTicket> findAllByPatientId(UUID patientId);

  SupportTicket findById(UUID ticketId);
}
