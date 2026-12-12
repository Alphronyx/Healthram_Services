/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.admin.dto.response;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.healthram.common.security.Role;
import com.healthram.domain.auth.enums.AccountStatus;
import com.healthram.domain.auth.model.StaffAccountView;
import com.healthram.domain.pharmacy.dto.response.PharmacistRegistrationResponse;

/**
 * A staff account in the admin console.
 *
 * @param id the account id
 * @param displayName the person's name
 * @param email the sign-in e-mail address
 * @param mobileNumber the mobile number, or {@code null}
 * @param status {@code PENDING} until the authenticator is set up, then {@code ACTIVE}, or {@code
 *     DISABLED}
 * @param roles the live roles; pharmacy roles carry their pharmacy
 * @param authenticatorEnrolled whether an authenticator app is set up
 * @param invitationPending whether an invitation link is waiting to be used
 * @param lastLoginAt the last completed sign-in, or {@code null}
 * @param createdAt when the account was created
 * @param registration pharmacists: council registration; left out of lists
 */
public record StaffResponse(
    UUID id,
    String displayName,
    String email,
    String mobileNumber,
    AccountStatus status,
    List<RoleResponse> roles,
    boolean authenticatorEnrolled,
    boolean invitationPending,
    Instant lastLoginAt,
    Instant createdAt,
    PharmacistRegistrationResponse registration) {

  /**
   * A role grant.
   *
   * @param role the role
   * @param pharmacyId the pharmacy, for pharmacy roles; otherwise {@code null}
   */
  public record RoleResponse(Role role, UUID pharmacyId) {}

  /**
   * Creates the response.
   *
   * @param view the account
   * @param registration the pharmacist registration, or {@code null}
   * @return the response
   */
  public static StaffResponse from(
      StaffAccountView view, PharmacistRegistrationResponse registration) {
    var roles =
        view.roles().stream()
            .map(grant -> new RoleResponse(grant.role(), grant.pharmacyId()))
            .sorted(Comparator.comparing(RoleResponse::role))
            .toList();
    return new StaffResponse(
        view.id(),
        view.displayName(),
        view.email(),
        view.mobileE164(),
        view.status(),
        roles,
        view.authenticatorEnrolled(),
        view.invitationPending(),
        view.lastLoginAt(),
        view.createdAt(),
        registration);
  }
}
