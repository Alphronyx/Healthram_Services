/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service.impl;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.domain.patient.dto.response.LinkedPatientResponse;
import com.healthram.domain.patient.repository.AccountPatientAccessRepository;
import com.healthram.domain.patient.service.PatientAccessService;

import lombok.RequiredArgsConstructor;

/** {@link PatientAccessService} over the view {@code patient.v_account_patient_access}. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PatientAccessServiceImpl implements PatientAccessService {

  private final AccountPatientAccessRepository accessRepository;

  /** {@inheritDoc} */
  @Override
  public List<LinkedPatientResponse> linkedPatients(UUID accountId) {
    return accessRepository.findByAccountIdOrderByIsSelfDescPatientNameAsc(accountId).stream()
        .map(
            access ->
                new LinkedPatientResponse(
                    access.getPatientId(),
                    access.getUhid(),
                    access.getPatientName(),
                    access.getRelationship(),
                    access.isSelf(),
                    access.scope()))
        .toList();
  }

  /** {@inheritDoc} */
  @Override
  public boolean hasLinkedPatients(UUID accountId) {
    return accessRepository.existsByAccountId(accountId);
  }

  /** {@inheritDoc} */
  @Override
  public boolean hasOwnProfile(UUID accountId) {
    return accessRepository.existsByAccountIdAndIsSelfTrue(accountId);
  }
}
