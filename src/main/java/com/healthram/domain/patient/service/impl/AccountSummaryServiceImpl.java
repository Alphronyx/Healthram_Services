/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service.impl;

import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.util.IndianTime;
import com.healthram.common.util.PhoneNumbers;
import com.healthram.domain.patient.dto.response.AccountSummaryResponse;
import com.healthram.domain.patient.dto.response.HealthProfileResponse;
import com.healthram.domain.patient.dto.response.NotificationPreferenceResponse;
import com.healthram.domain.patient.enums.NotificationChannel;
import com.healthram.domain.patient.repository.AccountPatientAccessRepository;
import com.healthram.domain.patient.repository.AddressRepository;
import com.healthram.domain.patient.service.AccountSummaryService;
import com.healthram.domain.patient.service.CurrentMedicinesService;
import com.healthram.domain.patient.service.HealthProfileService;
import com.healthram.domain.patient.service.NotificationPreferenceService;

import lombok.RequiredArgsConstructor;

/**
 * Implements {@link AccountSummaryService} from the services that own each part, so the summary and
 * the screens behind each row cannot disagree.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AccountSummaryServiceImpl implements AccountSummaryService {

  private final PatientAccessGuard guard;
  private final HealthProfileService healthProfiles;
  private final CurrentMedicinesService currentMedicines;
  private final NotificationPreferenceService notifications;
  private final AddressRepository addresses;
  private final AccountPatientAccessRepository access;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  public AccountSummaryResponse summary(UUID accountId, UUID patientId) {
    var link = guard.require(accountId, patientId, PatientAccessGuard.READ_HEALTH);
    var patient = guard.patient(patientId);
    var health = healthProfiles.healthProfile(accountId, patientId);
    var medicines = currentMedicines.currentMedicines(accountId, patientId);
    var managesConsents = PatientAccessGuard.allows(link, PatientAccessGuard.MANAGE_CONSENTS);
    return new AccountSummaryResponse(
        patientId,
        patient.getFullName(),
        patient.getMobileE164() == null ? null : PhoneNumbers.mask(patient.getMobileE164()),
        IndianTime.ageInYears(patient.getDateOfBirth(), clock),
        patient.getEnrollmentStatus().accountState(),
        health.allergies().stream().map(HealthProfileResponse.AllergyItem::name).toList(),
        health.conditions().stream().map(HealthProfileResponse.ConditionItem::description).toList(),
        medicines.medicines().size(),
        patient.getLanguageCode(),
        patient.getTextSize(),
        patient.isHighContrast(),
        patient.isScreenReaderLabels(),
        channelsInUse(notifications.preferences(accountId, patientId)),
        (int) addresses.countByPatientIdAndDeletedAtIsNull(patientId),
        managesConsents ? caregivers(patientId) : null,
        managesConsents);
  }

  /** The channels in use, in the order WhatsApp, app, SMS; never {@code OFF}. */
  private static List<NotificationChannel> channelsInUse(NotificationPreferenceResponse prefs) {
    var used = EnumSet.noneOf(NotificationChannel.class);
    prefs.messages().forEach(message -> used.add(message.channel()));
    if (prefs.smsBackup()) {
      used.add(NotificationChannel.SMS);
    }
    used.remove(NotificationChannel.OFF);
    return List.copyOf(used);
  }

  private List<AccountSummaryResponse.Caregiver> caregivers(UUID patientId) {
    return access.findByPatientIdAndIsSelfFalseOrderByAccountNameAsc(patientId).stream()
        .map(
            other ->
                new AccountSummaryResponse.Caregiver(
                    other.getAccountId(),
                    other.getAccountName(),
                    other.getRelationship(),
                    other.scope()))
        .toList();
  }
}
