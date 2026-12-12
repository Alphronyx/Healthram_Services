/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.healthram.domain.auth.enums.AccountStatus;
import com.healthram.domain.pharmacy.enums.StaffPosition;

/**
 * A person on a pharmacy's team (screen "My team").
 *
 * @param userId the person's staff account
 * @param displayName their name
 * @param email their sign-in e-mail address
 * @param mobileNumber their mobile number
 * @param position owner, pharmacist or counter
 * @param active {@code false} once removed from the team
 * @param joinedAt when they were added
 * @param accountStatus pending until they set up their authenticator, then active
 * @param invitationPending whether their invitation link is waiting to be used
 * @param registration pharmacists only: their council registration
 */
public record TeamMemberResponse(
    UUID userId,
    String displayName,
    String email,
    String mobileNumber,
    StaffPosition position,
    boolean active,
    Instant joinedAt,
    AccountStatus accountStatus,
    boolean invitationPending,
    PharmacistRegistrationResponse registration) {}
