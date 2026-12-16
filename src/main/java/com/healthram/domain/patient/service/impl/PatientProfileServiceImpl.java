/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service.impl;

import java.util.Set;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.util.PhoneNumbers;
import com.healthram.domain.patient.dto.event.OwnProfileLanguageChangedEvent;
import com.healthram.domain.patient.dto.event.OwnProfileRenamedEvent;
import com.healthram.domain.patient.dto.request.UpdateProfileRequest;
import com.healthram.domain.patient.dto.response.PatientProfileResponse;
import com.healthram.domain.patient.entity.AccountPatientAccess;
import com.healthram.domain.patient.entity.Patient;
import com.healthram.domain.patient.enums.LinkScope;
import com.healthram.domain.patient.mapper.AddressMapper;
import com.healthram.domain.patient.repository.AddressRepository;
import com.healthram.domain.patient.repository.DeliveryWaitlistRepository;
import com.healthram.domain.patient.repository.PatientRepository;
import com.healthram.domain.patient.service.PatientProfileService;
import com.healthram.domain.reference.service.LanguageService;

import lombok.RequiredArgsConstructor;

/** {@link PatientProfileService} over the {@code patient} schema. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PatientProfileServiceImpl implements PatientProfileService {

  private static final Set<LinkScope> READ = Set.of(LinkScope.VIEW);
  private static final Set<LinkScope> WRITE = Set.of(LinkScope.MANAGE_CONSENT);

  private final PatientAccessGuard guard;
  private final PatientRepository patients;
  private final AddressRepository addresses;
  private final LanguageService languages;
  private final DeliveryWaitlistRepository waitlist;
  private final ApplicationEventPublisher events;

  /** {@inheritDoc} */
  @Override
  public PatientProfileResponse profile(UUID accountId, UUID patientId) {
    var link = guard.require(accountId, patientId, READ);
    return toResponse(guard.patient(patientId), link);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public PatientProfileResponse update(
      UUID accountId, UUID patientId, UpdateProfileRequest changes) {
    var link = guard.require(accountId, patientId, WRITE);
    var patient = guard.patient(patientId);
    var previousLanguage = patient.getLanguageCode();
    var previousName = patient.getFullName();
    var language =
        changes.languageCode() == null
            ? null
            : languages.resolve(changes.languageCode(), previousLanguage);
    patient.updateDetails(changes, language);
    var saved = patients.saveAndFlush(patient);
    if (link.isSelf() && language != null && !language.equals(previousLanguage)) {
      // The account holder's own profile: the app and every SMS follow it.
      waitlist.changeOpenRequestsLanguage(accountId, language);
      events.publishEvent(new OwnProfileLanguageChangedEvent(accountId, language));
    }
    if (link.isSelf() && !saved.getFullName().equals(previousName)) {
      // The account's name follows the own profile (1.15 "Welcome back", caregiver lists).
      events.publishEvent(new OwnProfileRenamedEvent(accountId, saved.getFullName()));
    }
    return toResponse(saved, link);
  }

  private PatientProfileResponse toResponse(Patient patient, AccountPatientAccess link) {
    var address =
        addresses
            .findFirstByPatientIdAndIsDefaultTrueAndDeletedAtIsNull(patient.getId())
            .map(AddressMapper::toResponse)
            .orElse(null);
    return new PatientProfileResponse(
        patient.getId(),
        patient.getUhid(),
        patient.getFullName(),
        patient.getDateOfBirth(),
        patient.getGender(),
        patient.getEmail(),
        patient.getMobileE164() == null ? null : PhoneNumbers.mask(patient.getMobileE164()),
        patient.getLanguageCode(),
        patient.getTextSize(),
        patient.isHighContrast(),
        patient.isScreenReaderLabels(),
        patient.getEnrollmentStatus(),
        patient.getEnrollmentStatus().accountState(),
        link.getRelationship(),
        link.isSelf(),
        link.scope(),
        address);
  }
}
