/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.controller;

import java.util.List;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.web.ClientContext;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.config.openapi.OpenApiConfig;
import com.healthram.domain.pharmacy.dto.request.AddTeamMemberRequest;
import com.healthram.domain.pharmacy.dto.response.TeamMemberResponse;
import com.healthram.domain.pharmacy.service.PharmacyTeamService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * "My team" in the pharmacy portal. Allowed for the pharmacy's owner ({@code pharmacy.staff.manage}
 * at this pharmacy) and for HealthRam administrators.
 */
@Tag(name = "Pharmacy – Team", description = "A partner pharmacy's pharmacists and counter staff")
@RestController
@RequestMapping("/v1/pharmacies/{pharmacyId}/team")
@RequiredArgsConstructor
@PreAuthorize(
    "@access.canAt(principal, 'pharmacy.staff.manage', #pharmacyId)"
        + " or @access.can(principal, 'admin.users.manage')")
public class PharmacyTeamController {

  private final PharmacyTeamService teamService;

  /**
   * Lists the team.
   *
   * @param pharmacyId the pharmacy
   * @return current and former members, newest first
   */
  @Operation(
      operationId = "listPharmacyTeam",
      summary = "List the pharmacy's team",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.ACCESS_DENIED, ErrorCode.RESOURCE_NOT_FOUND})
  @GetMapping
  public List<TeamMemberResponse> team(@PathVariable UUID pharmacyId) {
    return teamService.team(pharmacyId);
  }

  /**
   * Adds a pharmacist or counter staff member; they receive an invitation by e-mail.
   *
   * @param pharmacyId the pharmacy
   * @param request the person
   * @param actor the signed-in owner or administrator
   * @param httpRequest the HTTP request, for client details
   * @return the new member
   */
  @Operation(
      operationId = "addPharmacyTeamMember",
      summary = "Add a pharmacist or counter staff member",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.ACCESS_DENIED,
    ErrorCode.RESOURCE_NOT_FOUND,
    ErrorCode.STAFF_ACCOUNT_EXISTS,
    ErrorCode.PHARMACIST_REGISTRATION_REQUIRED,
    ErrorCode.DUPLICATE_RESOURCE,
    ErrorCode.PHARMACY_NOT_OPERATIONAL
  })
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public TeamMemberResponse add(
      @PathVariable UUID pharmacyId,
      @Valid @RequestBody AddTeamMemberRequest request,
      @AuthenticationPrincipal AuthenticatedUser actor,
      HttpServletRequest httpRequest) {
    return teamService.add(pharmacyId, request, actor, ClientContext.from(httpRequest));
  }

  /**
   * Removes a member; they are signed out at once.
   *
   * @param pharmacyId the pharmacy
   * @param userId the member
   * @param actor the signed-in owner or administrator
   * @param httpRequest the HTTP request, for client details
   */
  @Operation(
      operationId = "removePharmacyTeamMember",
      summary = "Remove a team member",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.ACCESS_DENIED,
    ErrorCode.RESOURCE_NOT_FOUND,
    ErrorCode.ROLE_NOT_MANAGEABLE,
    ErrorCode.SELF_MANAGEMENT_FORBIDDEN
  })
  @DeleteMapping("/{userId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void remove(
      @PathVariable UUID pharmacyId,
      @PathVariable UUID userId,
      @AuthenticationPrincipal AuthenticatedUser actor,
      HttpServletRequest httpRequest) {
    teamService.remove(pharmacyId, userId, actor, ClientContext.from(httpRequest));
  }

  /**
   * Resets a member's access (lost phone or forgotten password): they get a new invitation.
   *
   * @param pharmacyId the pharmacy
   * @param userId the member
   * @param actor the signed-in owner or administrator
   * @param httpRequest the HTTP request, for client details
   * @return the member afterwards
   */
  @Operation(
      operationId = "resetPharmacyTeamMemberAccess",
      summary = "Reset a team member's password and authenticator",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.ACCESS_DENIED,
    ErrorCode.RESOURCE_NOT_FOUND,
    ErrorCode.SELF_MANAGEMENT_FORBIDDEN,
    ErrorCode.ACCOUNT_STATE_CONFLICT,
    ErrorCode.PHARMACY_NOT_OPERATIONAL
  })
  @PostMapping("/{userId}/reset-access")
  public TeamMemberResponse resetAccess(
      @PathVariable UUID pharmacyId,
      @PathVariable UUID userId,
      @AuthenticationPrincipal AuthenticatedUser actor,
      HttpServletRequest httpRequest) {
    return teamService.resetAccess(pharmacyId, userId, actor, ClientContext.from(httpRequest));
  }
}
