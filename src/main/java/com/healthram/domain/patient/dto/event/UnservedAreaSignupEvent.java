/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.event;

import java.util.UUID;

/**
 * A patient signed up with a PIN code we do not deliver to yet (screen 1.9). Published after the
 * profile is saved; support calls the patient about other ways to get their medicines.
 *
 * @param patientId the patient
 * @param uhid the HealthRam patient number, for support to find the record
 * @param pincode the PIN code
 * @param city the city entered
 * @param smsRequested whether the patient asked for an SMS when delivery starts
 */
public record UnservedAreaSignupEvent(
    UUID patientId, String uhid, String pincode, String city, boolean smsRequested) {}
