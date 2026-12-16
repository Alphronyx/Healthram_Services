/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.controller;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.config.openapi.OpenApiConfig;
import com.healthram.domain.reference.dto.request.SupportContactUpdateRequest;
import com.healthram.domain.reference.dto.response.SupportContactResponse;
import com.healthram.domain.reference.service.SupportContactService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Admin console: the support number shown to patients on screens 1.2 and 1.4. A change reaches the
 * apps within 5 minutes, without an app release.
 */
@Tag(name = "Admin – Support number", description = "The phone number patients can call for help")
@RestController
@PreAuthorize("@access.can(principal, 'ops.support_contact.manage')")
@RequiredArgsConstructor
public class AdminSupportContactController {

  private final SupportContactService supportContacts;

  /**
   * Sets the patients' helpline number and hours, or hides it.
   *
   * @param request the number and hours
   * @param user the staff member
   * @return the helpline as it now is
   */
  @Operation(
      operationId = "updatePatientHelpline",
      summary = "Set the patients' helpline number and hours",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.VALIDATION_FAILED, ErrorCode.ACCESS_DENIED})
  @PutMapping("/v1/admin/support-contact")
  public SupportContactResponse update(
      @Valid @RequestBody SupportContactUpdateRequest request,
      @AuthenticationPrincipal AuthenticatedUser user) {
    return supportContacts.updatePatientHelpline(request, user.userId());
  }
}
