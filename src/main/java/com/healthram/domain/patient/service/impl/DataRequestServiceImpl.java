/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service.impl;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.response.PageResponse;
import com.healthram.domain.patient.config.PrivacyProperties;
import com.healthram.domain.patient.dto.request.CloseDataRequestRequest;
import com.healthram.domain.patient.dto.response.DataRequestAdminResponse;
import com.healthram.domain.patient.dto.response.DataRequestResponse;
import com.healthram.domain.patient.dto.response.PrivacyOverviewResponse;
import com.healthram.domain.patient.entity.DataRequest;
import com.healthram.domain.patient.entity.Patient;
import com.healthram.domain.patient.enums.DataRequestKind;
import com.healthram.domain.patient.enums.DataRequestStatus;
import com.healthram.domain.patient.repository.DataRequestRepository;
import com.healthram.domain.patient.repository.PatientRepository;
import com.healthram.domain.patient.service.DataRequestService;

import lombok.RequiredArgsConstructor;

/** Implements {@link DataRequestService}. */
@Service
@RequiredArgsConstructor
@Transactional
public class DataRequestServiceImpl implements DataRequestService {

  /** "See what we hold": the records kept for every patient. */
  private static final List<String> DATA_HELD =
      List.of("profile", "health_details", "prescriptions", "orders", "consents", "addresses");

  private final PatientAccessGuard guard;
  private final DataRequestRepository requests;
  private final PatientRepository patients;
  private final PrivacyProperties properties;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public PrivacyOverviewResponse overview(UUID accountId, UUID patientId) {
    guard.require(accountId, patientId, PatientAccessGuard.MANAGE_CONSENTS);
    guard.patient(patientId);
    return new PrivacyOverviewResponse(
        DATA_HELD,
        properties.retention().stream()
            .map(r -> new PrivacyOverviewResponse.RetentionPeriod(r.record(), r.period()))
            .toList(),
        requests.findByPatientIdOrderByRequestedAtDesc(patientId).stream()
            .map(DataRequestResponse::of)
            .toList(),
        properties.grievanceEmail());
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public void checkOpen(UUID accountId, UUID patientId, DataRequestKind kind, String details) {
    check(accountId, patientId, kind, textOf(details), false);
  }

  /** {@inheritDoc} */
  @Override
  public DataRequestResponse open(
      UUID accountId, UUID patientId, DataRequestKind kind, String details, UUID otpChallengeId) {
    if (kind.needsOtp() && otpChallengeId == null) {
      throw new IllegalArgumentException(kind + " needs a verified OTP");
    }
    var text = textOf(details);
    // Locked: two taps on "Request deletion" must not open two requests.
    check(accountId, patientId, kind, text, true);
    var now = clock.instant();
    var request =
        DataRequest.open(
            patientId,
            kind,
            text,
            accountId,
            otpChallengeId,
            now,
            now.plus(properties.within(kind)));
    return DataRequestResponse.of(requests.saveAndFlush(request));
  }

  /**
   * The checks shared by {@link #checkOpen} and {@link #open}: access, the words of a correction,
   * an e-mail address for a download, and no open request of the same kind.
   */
  private void check(
      UUID accountId, UUID patientId, DataRequestKind kind, String text, boolean lock) {
    Objects.requireNonNull(kind, "kind");
    if (kind == DataRequestKind.CORRECTION && text == null) {
      throw new HealthRamException(ErrorCode.VALIDATION_FAILED, "correction without details")
          .withDetail("field", "details");
    }
    guard.require(accountId, patientId, PatientAccessGuard.MANAGE_CONSENTS);
    var patient = lock ? guard.patientForUpdate(patientId) : guard.patient(patientId);
    if (kind == DataRequestKind.DOWNLOAD && patient.getEmail() == null) {
      // "We email a copy within 72 hours": there must be somewhere to send it.
      throw new HealthRamException(ErrorCode.DATA_DOWNLOAD_EMAIL_REQUIRED);
    }
    if (requests.existsByPatientIdAndKindAndStatus(patientId, kind, DataRequestStatus.OPEN)) {
      throw new HealthRamException(ErrorCode.DATA_REQUEST_ALREADY_OPEN);
    }
  }

  private static String textOf(String details) {
    return details == null || details.isBlank() ? null : details.strip();
  }

  /** {@inheritDoc} */
  @Override
  public DataRequestResponse cancel(UUID accountId, UUID patientId, UUID requestId) {
    guard.require(accountId, patientId, PatientAccessGuard.MANAGE_CONSENTS);
    var request =
        requests
            .findForUpdate(requestId)
            .filter(r -> r.getPatientId().equals(patientId))
            .orElseThrow(() -> new HealthRamException(ErrorCode.RESOURCE_NOT_FOUND));
    return closeOpen(request, DataRequestStatus.CANCELLED, accountId, null);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public PageResponse<DataRequestAdminResponse> list(DataRequestStatus status, int page, int size) {
    var order =
        status == DataRequestStatus.OPEN
            ? Sort.by(Sort.Order.asc("dueAt"), Sort.Order.asc("id"))
            : Sort.by(Sort.Order.desc("closedAt"), Sort.Order.asc("id"));
    var found =
        requests.findByStatus(
            status, PageRequest.of(Math.max(page, 0), PageResponse.clampSize(size), order));
    Map<UUID, Patient> byId =
        patients
            .findAllById(found.getContent().stream().map(DataRequest::getPatientId).toList())
            .stream()
            .collect(Collectors.toMap(Patient::getId, Function.identity()));
    return PageResponse.of(
        found,
        request -> {
          var patient = byId.get(request.getPatientId());
          return new DataRequestAdminResponse(
              DataRequestResponse.of(request), patient.getUhid(), patient.getFullName());
        });
  }

  /** {@inheritDoc} */
  @Override
  public DataRequestResponse close(UUID requestId, CloseDataRequestRequest close, UUID staffId) {
    if (close.outcome() != DataRequestStatus.COMPLETED
        && close.outcome() != DataRequestStatus.REJECTED) {
      throw new HealthRamException(ErrorCode.VALIDATION_FAILED, "outcome " + close.outcome())
          .withDetail("field", "outcome");
    }
    var request =
        requests
            .findForUpdate(requestId)
            .orElseThrow(() -> new HealthRamException(ErrorCode.RESOURCE_NOT_FOUND));
    return closeOpen(request, close.outcome(), staffId, close.resolution().strip());
  }

  private DataRequestResponse closeOpen(
      DataRequest request, DataRequestStatus outcome, UUID by, String resolution) {
    if (!request.isOpen()) {
      throw new HealthRamException(ErrorCode.DATA_REQUEST_CLOSED);
    }
    request.close(outcome, by, resolution, clock.instant());
    return DataRequestResponse.of(requests.saveAndFlush(request));
  }
}
