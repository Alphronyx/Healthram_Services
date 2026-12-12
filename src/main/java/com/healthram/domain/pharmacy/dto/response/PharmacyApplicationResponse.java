/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.dto.response;

import java.util.UUID;

import com.healthram.domain.pharmacy.enums.PharmacyStatus;

/**
 * A created pharmacy application.
 *
 * @param pharmacyId the pharmacy id
 * @param pharmacyCode the readable code, for example {@code PH-103}
 * @param status {@code APPLIED}
 * @param owner the owner, who has been sent an invitation
 */
public record PharmacyApplicationResponse(
    UUID pharmacyId, String pharmacyCode, PharmacyStatus status, TeamMemberResponse owner) {}
