/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service;

import java.util.UUID;

import com.healthram.domain.patient.dto.response.AccountSummaryResponse;

/** The Account screen (5.1) for one patient. */
public interface AccountSummaryService {

  /**
   * Returns the header card, health chips and settings summaries. Needs the patient's own login or
   * VIEW; caregivers are listed only for the own login or MANAGE_CONSENT.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   * @return the summary
   */
  AccountSummaryResponse summary(UUID accountId, UUID patientId);
}
