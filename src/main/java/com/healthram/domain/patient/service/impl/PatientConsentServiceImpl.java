/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service.impl;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.consent.dto.command.ConsentChange;
import com.healthram.domain.consent.dto.command.ConsentGrant;
import com.healthram.domain.consent.dto.response.PatientConsentsResponse;
import com.healthram.domain.consent.enums.ConsentKind;
import com.healthram.domain.consent.service.ConsentService;
import com.healthram.domain.patient.dto.request.ConsentChangeRequest;
import com.healthram.domain.patient.service.PatientConsentService;

import lombok.RequiredArgsConstructor;

/** {@link PatientConsentService}: the access check here, the ledger in {@link ConsentService}. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PatientConsentServiceImpl implements PatientConsentService {

  private final PatientAccessGuard guard;
  private final ConsentService consentService;

  /** {@inheritDoc} */
  @Override
  public PatientConsentsResponse consents(UUID accountId, UUID patientId) {
    guard.require(accountId, patientId, PatientAccessGuard.MANAGE_CONSENTS);
    var patient = guard.patient(patientId);
    return consentService.patientConsents(patientId, patient.getLanguageCode());
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public PatientConsentsResponse change(
      AuthenticatedUser user,
      UUID patientId,
      ConsentKind kind,
      ConsentChangeRequest change,
      ClientContext client) {
    guard.require(user.userId(), patientId, PatientAccessGuard.MANAGE_CONSENTS);
    // Locked, so two switches flipped at once are recorded one after the other.
    var patient = guard.patientForUpdate(patientId);
    consentService.changePurpose(
        new ConsentChange(
            patientId,
            user.userId(),
            kind,
            change.granted(),
            change.textId(),
            new ConsentGrant.Evidence(
                change.channelOrApp().captureMethod(),
                null,
                "session:" + user.sessionId(),
                client.ipAddress())));
    return consentService.patientConsents(patientId, patient.getLanguageCode());
  }
}
