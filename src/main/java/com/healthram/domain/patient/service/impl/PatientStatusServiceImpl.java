/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service.impl;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.patient.dto.response.PatientStatusResponse;
import com.healthram.domain.patient.entity.Patient;
import com.healthram.domain.patient.entity.PatientStatusHistory;
import com.healthram.domain.patient.enums.EnrollmentStatus;
import com.healthram.domain.patient.repository.PatientRepository;
import com.healthram.domain.patient.repository.PatientStatusHistoryRepository;
import com.healthram.domain.patient.service.PatientStatusService;

import lombok.RequiredArgsConstructor;

/**
 * Implements {@link PatientStatusService}. Each change locks the patient row, tells the database
 * who and why, and returns to the status recorded before a suspension or closure when undone.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class PatientStatusServiceImpl implements PatientStatusService {

  /** The statuses in which a patient may order, so may be suspended. */
  private static final Set<EnrollmentStatus> SUSPENDABLE =
      Set.of(EnrollmentStatus.PENDING_PHARMACIST, EnrollmentStatus.ACTIVE);

  private static final String REOPENED = "reopened";

  private final PatientAccessGuard guard;
  private final PatientRepository patients;
  private final PatientStatusHistoryRepository history;
  private final StatusChangeContext context;

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public void checkClose(UUID accountId, UUID patientId) {
    requireNotClosed(patientForCloser(accountId, patientId, false));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public void checkReopen(UUID accountId, UUID patientId) {
    requireClosed(patientForCloser(accountId, patientId, false));
  }

  /** {@inheritDoc} */
  @Override
  public PatientStatusResponse close(UUID accountId, UUID patientId, String reason) {
    var patient = patientForCloser(accountId, patientId, true);
    requireNotClosed(patient);
    return change(patient, EnrollmentStatus.CLOSED, accountId, reason);
  }

  /** {@inheritDoc} */
  @Override
  public PatientStatusResponse reopen(UUID accountId, UUID patientId) {
    var patient = patientForCloser(accountId, patientId, true);
    requireClosed(patient);
    return change(patient, statusBefore(patient), accountId, REOPENED);
  }

  /** {@inheritDoc} */
  @Override
  public PatientStatusResponse suspend(UUID staffId, UUID patientId, String reason) {
    var patient = guard.patientForUpdate(patientId);
    if (!SUSPENDABLE.contains(patient.getEnrollmentStatus())) {
      throw conflict(patient);
    }
    return change(patient, EnrollmentStatus.PAUSED, staffId, reason);
  }

  /** {@inheritDoc} */
  @Override
  public PatientStatusResponse unsuspend(UUID staffId, UUID patientId, String reason) {
    var patient = guard.patientForUpdate(patientId);
    if (patient.getEnrollmentStatus() != EnrollmentStatus.PAUSED) {
      throw conflict(patient);
    }
    return change(patient, statusBefore(patient), staffId, reason);
  }

  /**
   * The patient's own login, or a family member with MANAGE_CONSENT, may close and reopen. A
   * suspended patient cannot close: staff must lift the suspension first, so a dispute is not ended
   * by closing the account.
   */
  private Patient patientForCloser(UUID accountId, UUID patientId, boolean lock) {
    guard.require(accountId, patientId, PatientAccessGuard.MANAGE_CONSENTS);
    return lock ? guard.patientForUpdate(patientId) : guard.patient(patientId);
  }

  private static void requireNotClosed(Patient patient) {
    var status = patient.getEnrollmentStatus();
    if (status == EnrollmentStatus.CLOSED || status == EnrollmentStatus.PAUSED) {
      throw conflict(patient);
    }
  }

  private static void requireClosed(Patient patient) {
    if (patient.getEnrollmentStatus() != EnrollmentStatus.CLOSED) {
      throw conflict(patient);
    }
  }

  /**
   * The status the patient had before the current one. If the history cannot tell, the one that
   * still lets them order but asks a pharmacist to check, never more.
   */
  private EnrollmentStatus statusBefore(Patient patient) {
    return history
        .findFirstByPatientIdOrderByIdDesc(patient.getId())
        .filter(change -> change.getToStatus() == patient.getEnrollmentStatus())
        .map(PatientStatusHistory::getFromStatus)
        .orElse(EnrollmentStatus.PENDING_PHARMACIST);
  }

  private PatientStatusResponse change(
      Patient patient, EnrollmentStatus to, UUID actorId, String reason) {
    context.set(actorId, reason.strip());
    patient.changeStatus(to);
    var saved = patients.saveAndFlush(patient);
    return new PatientStatusResponse(
        saved.getId(), saved.getEnrollmentStatus(), saved.getEnrollmentStatus().accountState());
  }

  private static HealthRamException conflict(Patient patient) {
    return new HealthRamException(
        ErrorCode.PATIENT_STATUS_CONFLICT,
        "status " + patient.getEnrollmentStatus(),
        patient.getEnrollmentStatus().accountState().name().toLowerCase(Locale.ROOT));
  }
}
