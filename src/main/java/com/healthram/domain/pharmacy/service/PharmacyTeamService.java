/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.service;

import java.util.List;
import java.util.UUID;

import com.healthram.common.exception.HealthRamException;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.pharmacy.dto.request.AddTeamMemberRequest;
import com.healthram.domain.pharmacy.dto.response.TeamMemberResponse;

/**
 * A partner pharmacy's team ("My team" in the pharmacy portal): the owner adds and removes their
 * pharmacists and counter staff. Each person gets their own staff account with a role limited to
 * this pharmacy.
 *
 * <p>The caller checks that the user may manage this pharmacy's team; this service checks the rest:
 * the pharmacy is not suspended or closed, the owner is never added or removed here, and a
 * pharmacist has a council registration.
 */
public interface PharmacyTeamService {

  /**
   * Lists the team, current and former members, newest first.
   *
   * @param pharmacyId the pharmacy
   * @return the members
   * @throws HealthRamException with {@code RESOURCE_NOT_FOUND} if the pharmacy does not exist
   */
  List<TeamMemberResponse> team(UUID pharmacyId);

  /**
   * Adds a pharmacist or counter staff member and sends their invitation.
   *
   * @param pharmacyId the pharmacy
   * @param request the person
   * @param actor who adds them
   * @param client the client
   * @return the new member
   * @throws HealthRamException with {@code STAFF_ACCOUNT_EXISTS}, {@code
   *     PHARMACIST_REGISTRATION_REQUIRED}, {@code DUPLICATE_RESOURCE} or {@code
   *     PHARMACY_NOT_OPERATIONAL}
   */
  TeamMemberResponse add(
      UUID pharmacyId, AddTeamMemberRequest request, AuthenticatedUser actor, ClientContext client);

  /**
   * Removes a member: their role at this pharmacy is revoked and their sessions end. An account
   * left with no role is disabled.
   *
   * @param pharmacyId the pharmacy
   * @param userId the member
   * @param actor who removes them
   * @param client the client
   * @throws HealthRamException with {@code RESOURCE_NOT_FOUND} or {@code ROLE_NOT_MANAGEABLE} for
   *     the owner
   */
  void remove(UUID pharmacyId, UUID userId, AuthenticatedUser actor, ClientContext client);

  /**
   * Resets a member's access after a lost phone or forgotten password: they get a new invitation
   * link.
   *
   * @param pharmacyId the pharmacy
   * @param userId the member
   * @param actor who resets it
   * @param client the client
   * @return the member afterwards
   */
  TeamMemberResponse resetAccess(
      UUID pharmacyId, UUID userId, AuthenticatedUser actor, ClientContext client);
}
