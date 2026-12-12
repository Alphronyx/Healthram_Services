/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.service.impl;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.security.RoleGrant;
import com.healthram.common.util.PhoneNumbers;
import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.model.NewStaffAccount;
import com.healthram.domain.auth.model.StaffAccountView;
import com.healthram.domain.auth.service.StaffAccountService;
import com.healthram.domain.pharmacy.dto.request.AddTeamMemberRequest;
import com.healthram.domain.pharmacy.dto.response.TeamMemberResponse;
import com.healthram.domain.pharmacy.entity.Pharmacist;
import com.healthram.domain.pharmacy.entity.Pharmacy;
import com.healthram.domain.pharmacy.entity.PharmacyStaff;
import com.healthram.domain.pharmacy.enums.StaffPosition;
import com.healthram.domain.pharmacy.repository.PharmacistRepository;
import com.healthram.domain.pharmacy.repository.PharmacyRepository;
import com.healthram.domain.pharmacy.repository.PharmacyStaffRepository;
import com.healthram.domain.pharmacy.service.PharmacistRegistry;
import com.healthram.domain.pharmacy.service.PharmacyTeamService;

import lombok.RequiredArgsConstructor;

/** A pharmacy's team; see {@link PharmacyTeamService} for the rules. */
@Service
@RequiredArgsConstructor
@Transactional
public class PharmacyTeamServiceImpl implements PharmacyTeamService {

  static final String DEFAULT_LANGUAGE = "en";

  private final PharmacyRepository pharmacies;
  private final PharmacyStaffRepository staff;
  private final PharmacistRepository pharmacists;
  private final PharmacistRegistry pharmacistRegistry;
  private final StaffAccountService staffAccounts;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public List<TeamMemberResponse> team(UUID pharmacyId) {
    load(pharmacyId);
    var members = staff.findByPharmacyIdOrderByJoinedAtDesc(pharmacyId);
    var ids = members.stream().map(PharmacyStaff::getUserId).toList();
    var accounts = staffAccounts.getAll(ids);
    Map<UUID, Pharmacist> registrations =
        pharmacists.findByUserIdIn(ids).stream()
            .collect(Collectors.toMap(Pharmacist::getUserId, Function.identity()));
    return members.stream()
        .filter(member -> accounts.containsKey(member.getUserId()))
        .flatMap(
            member ->
                StaffPosition.fromDb(member.getStaffRole())
                    .map(
                        position ->
                            toResponse(
                                member,
                                position,
                                accounts.get(member.getUserId()),
                                registrations.get(member.getUserId())))
                    .stream())
        .toList();
  }

  /** {@inheritDoc} */
  @Override
  public TeamMemberResponse add(
      UUID pharmacyId,
      AddTeamMemberRequest request,
      AuthenticatedUser actor,
      ClientContext client) {
    requireOpen(load(pharmacyId));
    var position = request.position();
    if (!position.isManagedByOwner()) {
      throw new HealthRamException(ErrorCode.ROLE_NOT_MANAGEABLE);
    }
    if (position == StaffPosition.PHARMACIST && request.registration() == null) {
      throw new HealthRamException(ErrorCode.PHARMACIST_REGISTRATION_REQUIRED);
    }
    var account =
        staffAccounts.create(
            new NewStaffAccount(
                request.email().strip(),
                mobile(request.mobileNumber()),
                request.fullName().strip(),
                language(request.language()),
                Set.of(new RoleGrant(position.role(), pharmacyId))),
            actor,
            client);
    var member =
        staff.save(
            PharmacyStaff.join(pharmacyId, account.id(), position.dbValue(), clock.instant()));
    if (position == StaffPosition.PHARMACIST) {
      pharmacistRegistry.register(
          account.id(), pharmacyId, account.displayName(), request.registration());
    }
    return toResponse(
        member, position, account, pharmacists.findByUserId(account.id()).orElse(null));
  }

  /** {@inheritDoc} */
  @Override
  public void remove(UUID pharmacyId, UUID userId, AuthenticatedUser actor, ClientContext client) {
    var pharmacy = load(pharmacyId);
    var member = activeMember(pharmacyId, userId);
    var position = positionOf(member);
    switch (position) {
      case OWNER -> throw new HealthRamException(ErrorCode.ROLE_NOT_MANAGEABLE);
      case PHARMACIST ->
          pharmacists
              .findByUserId(userId)
              .filter(p -> pharmacyId.equals(p.getPharmacyId()))
              .ifPresent(Pharmacist::leavePharmacy);
      case COUNTER -> {
        // Nothing beyond the role and the staff record.
      }
    }
    member.leave();
    var grant = new RoleGrant(position.role(), pharmacy.getId());
    var account = staffAccounts.get(userId);
    if (account.roles().contains(grant)) {
      account = staffAccounts.revokeRole(userId, grant, actor, client);
    }
    if (account.roles().isEmpty()) {
      staffAccounts.disable(userId, "removed from pharmacy " + pharmacyId, actor, client);
    }
  }

  /** {@inheritDoc} */
  @Override
  public TeamMemberResponse resetAccess(
      UUID pharmacyId, UUID userId, AuthenticatedUser actor, ClientContext client) {
    requireOpen(load(pharmacyId));
    var member = activeMember(pharmacyId, userId);
    var account = staffAccounts.resetAccess(userId, actor, client);
    return toResponse(
        member, positionOf(member), account, pharmacists.findByUserId(userId).orElse(null));
  }

  // ── Helpers ─────────────────────────────────────────────────────────────

  private Pharmacy load(UUID pharmacyId) {
    return pharmacies
        .findById(pharmacyId)
        .orElseThrow(() -> new HealthRamException(ErrorCode.RESOURCE_NOT_FOUND));
  }

  private static void requireOpen(Pharmacy pharmacy) {
    if (!pharmacy.acceptsTeamChanges()) {
      throw new HealthRamException(ErrorCode.PHARMACY_NOT_OPERATIONAL);
    }
  }

  private PharmacyStaff activeMember(UUID pharmacyId, UUID userId) {
    return staff
        .findByPharmacyIdAndUserId(pharmacyId, userId)
        .filter(PharmacyStaff::isActive)
        .orElseThrow(() -> new HealthRamException(ErrorCode.RESOURCE_NOT_FOUND));
  }

  private static StaffPosition positionOf(PharmacyStaff member) {
    return StaffPosition.fromDb(member.getStaffRole())
        .orElseThrow(() -> new HealthRamException(ErrorCode.ROLE_NOT_MANAGEABLE));
  }

  static String mobile(String raw) {
    return PhoneNumbers.normalize(raw)
        .orElseThrow(() -> new HealthRamException(ErrorCode.VALIDATION_FAILED));
  }

  static String language(String code) {
    return code == null || code.isBlank() ? DEFAULT_LANGUAGE : code;
  }

  static TeamMemberResponse toResponse(
      PharmacyStaff member,
      StaffPosition position,
      StaffAccountView account,
      Pharmacist registration) {
    return new TeamMemberResponse(
        account.id(),
        account.displayName(),
        account.email(),
        account.mobileE164(),
        position,
        member.isActive(),
        member.getJoinedAt(),
        account.status(),
        account.invitationPending(),
        registration == null ? null : PharmacistRegistryImpl.toResponse(registration));
  }
}
