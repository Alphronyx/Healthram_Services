/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.admin.controller;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.response.PageResponse;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.security.Role;
import com.healthram.common.web.ClientContext;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.config.openapi.OpenApiConfig;
import com.healthram.domain.admin.dto.request.CreateStaffRequest;
import com.healthram.domain.admin.dto.request.DisableStaffRequest;
import com.healthram.domain.admin.dto.request.GrantRoleRequest;
import com.healthram.domain.admin.dto.response.StaffResponse;
import com.healthram.domain.admin.service.AdminStaffService;
import com.healthram.domain.auth.enums.AccountStatus;
import com.healthram.domain.auth.model.StaffSearch;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** Users and roles in the admin console. Allowed with {@code admin.users.manage}. */
@Tag(name = "Admin – Staff", description = "HealthRam staff accounts and their roles")
@RestController
@RequestMapping("/v1/admin/staff")
@RequiredArgsConstructor
@PreAuthorize("@access.can(principal, 'admin.users.manage')")
public class AdminStaffController {

  private final AdminStaffService staffService;

  /**
   * Creates a staff member; they receive an invitation by e-mail.
   *
   * @param request the person and their roles
   * @param actor the administrator
   * @param httpRequest the HTTP request, for client details
   * @return the new account
   */
  @Operation(
      operationId = "createStaff",
      summary = "Create a HealthRam staff member",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.ACCESS_DENIED,
    ErrorCode.ROLE_NOT_MANAGEABLE,
    ErrorCode.PHARMACIST_REGISTRATION_REQUIRED,
    ErrorCode.STAFF_ACCOUNT_EXISTS,
    ErrorCode.DUPLICATE_RESOURCE
  })
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public StaffResponse create(
      @Valid @RequestBody CreateStaffRequest request,
      @AuthenticationPrincipal AuthenticatedUser actor,
      HttpServletRequest httpRequest) {
    return staffService.create(request, actor, ClientContext.from(httpRequest));
  }

  /**
   * Lists staff accounts.
   *
   * @param status only accounts in this state
   * @param role only accounts holding this role
   * @param pharmacyId only accounts with a role at this pharmacy
   * @param q only accounts whose name or e-mail contains this text
   * @param page the page, from 0
   * @param size the page size, 1 to 100
   * @return one page, sorted by name
   */
  @Operation(
      operationId = "listStaff",
      summary = "List staff accounts",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.ACCESS_DENIED})
  @GetMapping
  public PageResponse<StaffResponse> search(
      @RequestParam(required = false) AccountStatus status,
      @RequestParam(required = false) Role role,
      @RequestParam(required = false) UUID pharmacyId,
      @RequestParam(required = false) String q,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return staffService.search(new StaffSearch(status, role, pharmacyId, q), page, size);
  }

  /**
   * Returns a staff account.
   *
   * @param userId the account
   * @return the account
   */
  @Operation(
      operationId = "getStaff",
      summary = "Get a staff account",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.ACCESS_DENIED, ErrorCode.ACCOUNT_NOT_FOUND})
  @GetMapping("/{userId}")
  public StaffResponse get(@PathVariable UUID userId) {
    return staffService.get(userId);
  }

  /**
   * Grants a HealthRam role.
   *
   * @param userId the account
   * @param request the role
   * @param actor the administrator
   * @param httpRequest the HTTP request, for client details
   * @return the account afterwards
   */
  @Operation(
      operationId = "grantStaffRole",
      summary = "Grant a role",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.ACCESS_DENIED,
    ErrorCode.ACCOUNT_NOT_FOUND,
    ErrorCode.ROLE_NOT_MANAGEABLE,
    ErrorCode.SELF_MANAGEMENT_FORBIDDEN,
    ErrorCode.PHARMACIST_REGISTRATION_REQUIRED,
    ErrorCode.DUPLICATE_RESOURCE
  })
  @PostMapping("/{userId}/roles")
  public StaffResponse grantRole(
      @PathVariable UUID userId,
      @Valid @RequestBody GrantRoleRequest request,
      @AuthenticationPrincipal AuthenticatedUser actor,
      HttpServletRequest httpRequest) {
    return staffService.grantRole(userId, request, actor, ClientContext.from(httpRequest));
  }

  /**
   * Revokes a HealthRam role; the person is signed out at once.
   *
   * @param userId the account
   * @param role the role
   * @param actor the administrator
   * @param httpRequest the HTTP request, for client details
   * @return the account afterwards
   */
  @Operation(
      operationId = "revokeStaffRole",
      summary = "Revoke a role",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.ACCESS_DENIED,
    ErrorCode.ACCOUNT_NOT_FOUND,
    ErrorCode.RESOURCE_NOT_FOUND,
    ErrorCode.ROLE_NOT_MANAGEABLE,
    ErrorCode.SELF_MANAGEMENT_FORBIDDEN
  })
  @DeleteMapping("/{userId}/roles/{role}")
  public StaffResponse revokeRole(
      @PathVariable UUID userId,
      @PathVariable Role role,
      @AuthenticationPrincipal AuthenticatedUser actor,
      HttpServletRequest httpRequest) {
    return staffService.revokeRole(userId, role, actor, ClientContext.from(httpRequest));
  }

  /**
   * Disables an account; the person is signed out at once.
   *
   * @param userId the account
   * @param request why
   * @param actor the administrator
   * @param httpRequest the HTTP request, for client details
   * @return the account afterwards
   */
  @Operation(
      operationId = "disableStaff",
      summary = "Disable a staff account",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.ACCESS_DENIED,
    ErrorCode.ACCOUNT_NOT_FOUND,
    ErrorCode.SELF_MANAGEMENT_FORBIDDEN,
    ErrorCode.ACCOUNT_STATE_CONFLICT
  })
  @PostMapping("/{userId}/disable")
  public StaffResponse disable(
      @PathVariable UUID userId,
      @Valid @RequestBody DisableStaffRequest request,
      @AuthenticationPrincipal AuthenticatedUser actor,
      HttpServletRequest httpRequest) {
    return staffService.disable(userId, request.reason(), actor, ClientContext.from(httpRequest));
  }

  /**
   * Re-enables a disabled account.
   *
   * @param userId the account
   * @param actor the administrator
   * @param httpRequest the HTTP request, for client details
   * @return the account afterwards
   */
  @Operation(
      operationId = "enableStaff",
      summary = "Re-enable a staff account",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.ACCESS_DENIED,
    ErrorCode.ACCOUNT_NOT_FOUND,
    ErrorCode.SELF_MANAGEMENT_FORBIDDEN,
    ErrorCode.ACCOUNT_STATE_CONFLICT
  })
  @PostMapping("/{userId}/enable")
  public StaffResponse enable(
      @PathVariable UUID userId,
      @AuthenticationPrincipal AuthenticatedUser actor,
      HttpServletRequest httpRequest) {
    return staffService.enable(userId, actor, ClientContext.from(httpRequest));
  }

  /**
   * Resets the password and authenticator; the person gets a new invitation.
   *
   * @param userId the account
   * @param actor the administrator
   * @param httpRequest the HTTP request, for client details
   * @return the account afterwards
   */
  @Operation(
      operationId = "resetStaffAccess",
      summary = "Reset a staff member's password and authenticator",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.ACCESS_DENIED,
    ErrorCode.ACCOUNT_NOT_FOUND,
    ErrorCode.SELF_MANAGEMENT_FORBIDDEN,
    ErrorCode.ACCOUNT_STATE_CONFLICT
  })
  @PostMapping("/{userId}/reset-access")
  public StaffResponse resetAccess(
      @PathVariable UUID userId,
      @AuthenticationPrincipal AuthenticatedUser actor,
      HttpServletRequest httpRequest) {
    return staffService.resetAccess(userId, actor, ClientContext.from(httpRequest));
  }

  /**
   * Sends a new invitation; the previous link stops working.
   *
   * @param userId the account
   * @param actor the administrator
   * @param httpRequest the HTTP request, for client details
   * @return the account afterwards
   */
  @Operation(
      operationId = "resendStaffInvitation",
      summary = "Resend the invitation",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.ACCESS_DENIED,
    ErrorCode.ACCOUNT_NOT_FOUND,
    ErrorCode.SELF_MANAGEMENT_FORBIDDEN,
    ErrorCode.ACCOUNT_STATE_CONFLICT
  })
  @PostMapping("/{userId}/invitation")
  public StaffResponse resendInvitation(
      @PathVariable UUID userId,
      @AuthenticationPrincipal AuthenticatedUser actor,
      HttpServletRequest httpRequest) {
    return staffService.resendInvitation(userId, actor, ClientContext.from(httpRequest));
  }
}
