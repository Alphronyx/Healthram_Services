/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service;

import java.util.UUID;

import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.patient.dto.request.CurrentMedicinesRequest;
import com.healthram.domain.patient.dto.response.CurrentMedicinesResponse;

/**
 * The medicines a patient says they take (screen 1.11, and the Account health screen). They stay
 * "not checked yet" until a pharmacist confirms them; a verified prescription replaces them.
 */
public interface CurrentMedicinesService {

  /**
   * Returns the patient's answers, to fill in 1.11 again. Needs the patient's own login or VIEW.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   * @return the answers
   * @throws HealthRamException with {@code RESOURCE_NOT_FOUND} if not linked, {@code ACCESS_DENIED}
   *     without the scope
   */
  CurrentMedicinesResponse currentMedicines(UUID accountId, UUID patientId);

  /**
   * Saves 1.11. Unchanged medicines keep their row; a changed one is replaced, so the history
   * stays; one left out is removed unless a pharmacist has checked it. Needs the patient's own
   * login, MANAGE_CONSENT or ORDER.
   *
   * @param accountId the signed-in consumer, recorded as who answered
   * @param patientId the patient
   * @param answers the answers
   * @return the answers as now saved
   * @throws HealthRamException with {@code VALIDATION_FAILED} for an unknown medicine, {@code
   *     RESOURCE_NOT_FOUND} or {@code ACCESS_DENIED}
   */
  CurrentMedicinesResponse save(UUID accountId, UUID patientId, CurrentMedicinesRequest answers);

  /**
   * Checks 1.11 answers sent with Create account, before the profile exists: every catalogue id
   * must exist. Saves nothing.
   *
   * @param answers the answers
   * @throws HealthRamException with {@code VALIDATION_FAILED} for an unknown medicine
   */
  void checkNewPatient(CurrentMedicinesRequest answers);
}
