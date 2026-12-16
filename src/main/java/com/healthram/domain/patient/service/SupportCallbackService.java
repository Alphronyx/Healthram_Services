/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service;

import java.util.UUID;

import com.healthram.common.response.PageResponse;
import com.healthram.domain.patient.dto.request.RecordCallRequest;
import com.healthram.domain.patient.dto.response.SupportCallbackDetail;
import com.healthram.domain.patient.dto.response.SupportCallbackResponse;
import com.healthram.domain.patient.enums.CallbackStatus;

/** The support team's call-back worklist (screen 1.9: "our support team will call you"). */
public interface SupportCallbackService {

  /** Unanswered calls after which a call-back is closed as unreachable. */
  int MAX_CALLS = 3;

  /**
   * Lists call-backs: open ones oldest first, closed ones most recently closed first.
   *
   * @param status open or closed
   * @param page the page, from 0
   * @param size the page size
   * @return the page
   */
  PageResponse<SupportCallbackResponse> list(CallbackStatus status, int page, int size);

  /**
   * Returns a call-back with its calls.
   *
   * @param id the call-back
   * @return the call-back
   */
  SupportCallbackDetail get(UUID id);

  /**
   * Records a call.
   *
   * @param id the call-back
   * @param request what happened
   * @param staffId who called
   * @return the call-back afterwards
   */
  SupportCallbackDetail recordCall(UUID id, RecordCallRequest request, UUID staffId);
}
