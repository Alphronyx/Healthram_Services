/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.config.openapi.OpenApiConfig;
import com.healthram.domain.reference.dto.request.ServiceAreaUpdateRequest;
import com.healthram.domain.reference.dto.response.ServiceAreaResponse;
import com.healthram.domain.reference.service.ServiceAreaService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Admin console: where HealthRam delivers. Opening a PIN code also sends the "delivery has started"
 * SMS to patients there who asked for it (screen 1.9), within a minute, in the daytime.
 */
@Tag(name = "Admin – Service areas", description = "Open and close PIN codes for delivery")
@RestController
@RequestMapping("/v1/admin/service-areas")
@Validated
@PreAuthorize("@access.can(principal, 'ops.service_area.manage')")
@RequiredArgsConstructor
public class AdminServiceAreaController {

  private final ServiceAreaService serviceAreas;

  /**
   * Opens, closes or changes delivery to a PIN code; a PIN code not in the list is added.
   *
   * @param pincode a 6-digit PIN code
   * @param request where it is and how we deliver there
   * @param user the staff member
   * @return the area as it now is
   */
  @Operation(
      operationId = "updateServiceArea",
      summary = "Open, close or change delivery to a PIN code",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.VALIDATION_FAILED, ErrorCode.ACCESS_DENIED})
  @PutMapping("/{pincode}")
  public ServiceAreaResponse update(
      @PathVariable @Pattern(regexp = "[1-9][0-9]{5}") String pincode,
      @Valid @RequestBody ServiceAreaUpdateRequest request,
      @AuthenticationPrincipal AuthenticatedUser user) {
    return serviceAreas.update(pincode, request, user.userId());
  }
}
