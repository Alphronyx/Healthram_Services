/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.service.impl;

import java.time.Clock;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.domain.reference.dto.request.SupportContactUpdateRequest;
import com.healthram.domain.reference.dto.response.SupportContactResponse;
import com.healthram.domain.reference.entity.SupportContact;
import com.healthram.domain.reference.repository.SupportContactRepository;
import com.healthram.domain.reference.service.SupportContactService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Reads and maintains {@code ref.support_contact}. */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SupportContactServiceImpl implements SupportContactService {

  /** Opening hours are India time, wherever the server runs. */
  static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

  private final SupportContactRepository contacts;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  public Optional<SupportContactResponse> patientHelpline() {
    return contacts
        .findByPurposeAndIsActiveTrue(SupportContact.PATIENT_HELPLINE)
        .map(this::toResponse);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public SupportContactResponse updatePatientHelpline(
      SupportContactUpdateRequest request, UUID actorId) {
    var contact =
        contacts
            .findById(SupportContact.PATIENT_HELPLINE)
            .orElseGet(() -> SupportContact.create(SupportContact.PATIENT_HELPLINE));
    contact.update(
        request.phoneE164(),
        request.displayNumber().strip(),
        request.opensAt(),
        request.closesAt(),
        request.active(),
        actorId);
    var saved = contacts.saveAndFlush(contact);
    log.info(
        "support_contact_changed purpose={} display={} hours={}-{} active={} by={}",
        saved.getPurpose(),
        saved.getDisplayNumber(),
        saved.getOpensAt(),
        saved.getClosesAt(),
        saved.isActive(),
        actorId);
    return toResponse(saved);
  }

  private SupportContactResponse toResponse(SupportContact contact) {
    return new SupportContactResponse(
        contact.getPhoneE164(),
        contact.getDisplayNumber(),
        contact.getOpensAt(),
        contact.getClosesAt(),
        INDIA.getId(),
        contact.isActive() && contact.isAnsweredAt(LocalTime.ofInstant(clock.instant(), INDIA)),
        contact.isActive());
  }
}
