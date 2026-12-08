/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.support.service.impl;

import com.healthram.common.constant.ErrorCodes;
import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.support.entity.SupportTicket;
import com.healthram.domain.support.repository.SupportTicketRepository;
import com.healthram.domain.support.service.SupportTicketService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SupportTicketServiceImpl implements SupportTicketService {

  private final SupportTicketRepository supportTicketRepository;

  @Override
  @Transactional(readOnly = true)
  public List<SupportTicket> findAllByPatientId(UUID patientId) {
    return supportTicketRepository.findByPatientIdOrderByCreatedAtDesc(patientId);
  }

  @Override
  @Transactional(readOnly = true)
  public SupportTicket findById(UUID ticketId) {
    return supportTicketRepository
        .findById(ticketId)
        .orElseThrow(() -> new HealthRamException(ErrorCodes.HRSUP001, "Ticket not found: " + ticketId, HttpStatus.NOT_FOUND));
  }
}
