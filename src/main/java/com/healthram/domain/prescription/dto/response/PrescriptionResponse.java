/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.prescription.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.healthram.domain.prescription.enums.PrescriptionStatus;

/** TODO: Extend when full domain model is confirmed. */
public record PrescriptionResponse(
    UUID id,
    UUID patientId,
    PrescriptionStatus status,
    String doctorName,
    LocalDate validUntil,
    Integer refillsAllowed,
    Integer refillsUsed,
    String referenceNumber,
    Instant uploadedAt) {}
