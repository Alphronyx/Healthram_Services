/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.prescription.service;

import java.util.List;
import java.util.UUID;

import com.healthram.domain.prescription.dto.response.PrescriptionResponse;

/** Service contract for the Prescription domain. TODO: Extend as requirements are confirmed. */
public interface PrescriptionService {

  List<PrescriptionResponse> findAllByPatientId(UUID patientId);

  PrescriptionResponse findById(UUID prescriptionId);
}
