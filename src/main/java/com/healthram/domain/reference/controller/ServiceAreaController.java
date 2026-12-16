/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.controller;

import jakarta.validation.constraints.Pattern;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.exception.ErrorCode;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.config.openapi.OpenApiConfig;
import com.healthram.domain.reference.dto.response.ServiceAreaResponse;
import com.healthram.domain.reference.service.ServiceAreaService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** Delivery areas: the PIN code check on the address step (1.8, 1.9, 6.5) and at checkout. */
@Tag(name = "Service areas", description = "Where HealthRam delivers")
@RestController
@Validated
@RequiredArgsConstructor
public class ServiceAreaController {

  private final ServiceAreaService serviceAreas;

  /**
   * Checks a PIN code as the patient types it. An unknown PIN code is not an error: it is reported
   * as not served, and the patient may still sign up.
   *
   * @param pincode a 6-digit PIN code
   * @return whether we deliver there, and the city and state when known
   */
  @Operation(
      operationId = "getServiceArea",
      summary = "Check whether a PIN code is served",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors(ErrorCode.VALIDATION_FAILED)
  @GetMapping("/v1/service-areas/{pincode}")
  public ServiceAreaResponse lookup(
      @PathVariable @Pattern(regexp = "[1-9][0-9]{5}") String pincode) {
    return serviceAreas.lookup(pincode);
  }
}
