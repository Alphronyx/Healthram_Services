/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.response;

import java.util.UUID;

import com.healthram.domain.patient.enums.AccountState;
import com.healthram.domain.patient.enums.EnrollmentStatus;

/**
 * A patient's status after a change (screen 5.11).
 *
 * @param patientId the patient
 * @param enrollmentStatus the detailed status
 * @param accountState the status the patient sees
 */
public record PatientStatusResponse(
    UUID patientId, EnrollmentStatus enrollmentStatus, AccountState accountState) {}
