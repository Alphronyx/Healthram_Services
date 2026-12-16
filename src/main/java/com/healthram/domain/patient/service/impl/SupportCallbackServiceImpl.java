/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service.impl;

import java.time.Clock;
import java.util.Map;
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
import com.healthram.domain.patient.dto.request.RecordCallRequest;
import com.healthram.domain.patient.dto.response.SupportCallbackDetail;
import com.healthram.domain.patient.dto.response.SupportCallbackResponse;
import com.healthram.domain.patient.entity.Patient;
import com.healthram.domain.patient.entity.SupportCallback;
import com.healthram.domain.patient.entity.SupportCallbackAttempt;
import com.healthram.domain.patient.enums.CallbackStatus;
import com.healthram.domain.patient.repository.PatientRepository;
import com.healthram.domain.patient.repository.SupportCallbackAttemptRepository;
import com.healthram.domain.patient.repository.SupportCallbackRepository;
import com.healthram.domain.patient.service.SupportCallbackService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** {@inheritDoc} */
@Slf4j
@Service
@RequiredArgsConstructor
public class SupportCallbackServiceImpl implements SupportCallbackService {

  private final SupportCallbackRepository callbacks;
  private final SupportCallbackAttemptRepository attempts;
  private final PatientRepository patients;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public PageResponse<SupportCallbackResponse> list(CallbackStatus status, int page, int size) {
    var order =
        status == CallbackStatus.OPEN
            ? Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id"))
            : Sort.by(Sort.Order.desc("closedAt"), Sort.Order.asc("id"));
    var found =
        callbacks.findByStatus(
            status.dbValue(),
            PageRequest.of(Math.max(page, 0), PageResponse.clampSize(size), order));
    Map<UUID, Patient> byId =
        patients
            .findAllById(found.getContent().stream().map(SupportCallback::getPatientId).toList())
            .stream()
            .collect(Collectors.toMap(Patient::getId, Function.identity()));
    return PageResponse.of(
        found, callback -> SupportCallbackResponse.of(callback, byId.get(callback.getPatientId())));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public SupportCallbackDetail get(UUID id) {
    return detail(callbacks.findById(id).orElseThrow(SupportCallbackServiceImpl::notFound));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public SupportCallbackDetail recordCall(UUID id, RecordCallRequest request, UUID staffId) {
    var callback = callbacks.findForUpdate(id).orElseThrow(SupportCallbackServiceImpl::notFound);
    if (!callback.isOpen()) {
      throw new HealthRamException(ErrorCode.SUPPORT_CALLBACK_CLOSED);
    }
    var now = clock.instant();
    attempts.save(
        SupportCallbackAttempt.of(
            callback.getId(), request.outcome(), blankToNull(request.note()), staffId, now));
    callback.recordCall(request.outcome(), MAX_CALLS, staffId, now);
    log.info(
        "support_callback_call id={} outcome={} attempts={} status={}",
        callback.getId(),
        request.outcome(),
        callback.getAttemptCount(),
        callback.getStatus());
    return detail(callback);
  }

  private SupportCallbackDetail detail(SupportCallback callback) {
    var patient = patients.findById(callback.getPatientId()).orElse(null);
    return new SupportCallbackDetail(
        SupportCallbackResponse.of(callback, patient),
        attempts.findByCallbackIdOrderByAttemptedAtAsc(callback.getId()).stream()
            .map(SupportCallbackDetail.Call::of)
            .toList());
  }

  private static HealthRamException notFound() {
    return new HealthRamException(ErrorCode.RESOURCE_NOT_FOUND);
  }

  private static String blankToNull(String note) {
    return note == null || note.isBlank() ? null : note.strip();
  }
}
