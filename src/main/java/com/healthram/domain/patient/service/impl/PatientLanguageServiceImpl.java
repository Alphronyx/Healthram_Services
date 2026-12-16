/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service.impl;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.domain.patient.repository.DeliveryWaitlistRepository;
import com.healthram.domain.patient.repository.PatientRepository;
import com.healthram.domain.patient.service.PatientLanguageService;

import lombok.RequiredArgsConstructor;

/** Applies an account's language to its own profile and its open waitlist requests. */
@Service
@RequiredArgsConstructor
public class PatientLanguageServiceImpl implements PatientLanguageService {

  private final PatientRepository patients;
  private final DeliveryWaitlistRepository waitlist;

  /** {@inheritDoc} */
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void applyAccountLanguage(UUID accountId, String languageCode) {
    patients.changeOwnProfileLanguage(accountId, languageCode);
    waitlist.changeOpenRequestsLanguage(accountId, languageCode);
  }
}
