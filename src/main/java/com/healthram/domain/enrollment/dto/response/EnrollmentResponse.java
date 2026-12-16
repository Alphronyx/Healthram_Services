/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.enrollment.dto.response;

import com.healthram.domain.auth.dto.response.NextStep;
import com.healthram.domain.patient.dto.response.RegisteredPatientResponse;

/**
 * The result of Create account.
 *
 * @param patient the new profile
 * @param nextStep {@code HOME}: screen 1.14, Home for a new patient, with the "Your account is
 *     ready" banner
 * @param refreshTokens {@code true}: the account got a new role ({@code patient} or {@code
 *     caregiver}); call {@code POST /v1/auth/token/refresh} so the access token carries it
 */
public record EnrollmentResponse(
    RegisteredPatientResponse patient, NextStep nextStep, boolean refreshTokens) {

  /**
   * Wraps a newly registered patient.
   *
   * @param patient the new profile
   * @return the response
   */
  public static EnrollmentResponse created(RegisteredPatientResponse patient) {
    return new EnrollmentResponse(patient, NextStep.HOME, true);
  }
}
