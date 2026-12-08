/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.prescription.service;

import com.healthram.domain.prescription.dto.response.PrescriptionResponse;
import java.util.List;
import java.util.UUID;

/** Service contract for the Prescription domain. TODO: Extend as requirements are confirmed. */
public interface PrescriptionService {

  List<PrescriptionResponse> findAllByPatientId(UUID patientId);

  PrescriptionResponse findById(UUID prescriptionId);
}
