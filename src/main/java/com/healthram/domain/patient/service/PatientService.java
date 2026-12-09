/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service;

import java.util.UUID;

import com.healthram.domain.patient.dto.request.RegisterPatientRequest;
import com.healthram.domain.patient.dto.response.PatientProfileResponse;

/** Service contract for the Patient domain. */
public interface PatientService {

  PatientProfileResponse registerOrUpdateProfile(UUID patientId, RegisterPatientRequest request);

  PatientProfileResponse findById(UUID patientId);
}
