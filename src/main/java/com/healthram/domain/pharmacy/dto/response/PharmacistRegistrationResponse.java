/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.dto.response;

import java.time.LocalDate;

/**
 * A pharmacist's council registration.
 *
 * @param council the council
 * @param registrationNo the registration number
 * @param registrationExpiry when it expires
 * @param hprId the Healthcare Professionals Registry id, once verified; otherwise {@code null}
 */
public record PharmacistRegistrationResponse(
    String council, String registrationNo, LocalDate registrationExpiry, String hprId) {}
