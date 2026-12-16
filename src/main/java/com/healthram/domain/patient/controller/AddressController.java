/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.controller;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.config.openapi.OpenApiConfig;
import com.healthram.domain.patient.dto.request.AddressRequest;
import com.healthram.domain.patient.dto.response.AddressResponse;
import com.healthram.domain.patient.service.AddressService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Saved addresses (screen 5.3): list, add, edit, make default and remove. For consumers: the
 * account must be linked to the patient.
 */
@Tag(name = "Addresses", description = "A patient's saved delivery addresses")
@RestController
@RequestMapping("/v1/patients/{patientId}/addresses")
@RequiredArgsConstructor
@PreAuthorize("principal.consumer")
public class AddressController {

  private final AddressService addresses;

  /**
   * Lists the patient's addresses, the default first. Needs the patient's own login or VIEW.
   *
   * @param patientId the patient
   * @param user the signed-in consumer
   * @return the addresses
   */
  @Operation(
      operationId = "listAddresses",
      summary = "List a patient's saved addresses",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.ACCESS_DENIED, ErrorCode.RESOURCE_NOT_FOUND})
  @GetMapping
  public List<AddressResponse> list(
      @PathVariable UUID patientId, @AuthenticationPrincipal AuthenticatedUser user) {
    return addresses.list(user.userId(), patientId);
  }

  /**
   * Adds an address ("Add a new address"). The first becomes the default.
   *
   * @param patientId the patient
   * @param request the address
   * @param user the signed-in consumer
   * @return the saved address
   */
  @Operation(
      operationId = "addAddress",
      summary = "Add a saved address",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.VALIDATION_FAILED,
    ErrorCode.ADDRESS_STATE_REQUIRED,
    ErrorCode.PATIENT_MOBILE_REQUIRED,
    ErrorCode.ADDRESS_LIMIT_REACHED,
    ErrorCode.ACCESS_DENIED,
    ErrorCode.RESOURCE_NOT_FOUND
  })
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public AddressResponse add(
      @PathVariable UUID patientId,
      @Valid @RequestBody AddressRequest request,
      @AuthenticationPrincipal AuthenticatedUser user) {
    return addresses.add(user.userId(), patientId, request);
  }

  /**
   * Replaces an address with what was entered on the edit form.
   *
   * @param patientId the patient
   * @param addressId the address
   * @param request the address
   * @param user the signed-in consumer
   * @return the saved address
   */
  @Operation(
      operationId = "updateAddress",
      summary = "Edit a saved address",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.VALIDATION_FAILED,
    ErrorCode.ADDRESS_STATE_REQUIRED,
    ErrorCode.ACCESS_DENIED,
    ErrorCode.RESOURCE_NOT_FOUND
  })
  @PutMapping("/{addressId}")
  public AddressResponse update(
      @PathVariable UUID patientId,
      @PathVariable UUID addressId,
      @Valid @RequestBody AddressRequest request,
      @AuthenticationPrincipal AuthenticatedUser user) {
    return addresses.update(user.userId(), patientId, addressId, request);
  }

  /**
   * Makes an address the default.
   *
   * @param patientId the patient
   * @param addressId the address
   * @param user the signed-in consumer
   * @return the addresses as now saved, the default first
   */
  @Operation(
      operationId = "makeDefaultAddress",
      summary = "Make a saved address the default",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.ACCESS_DENIED, ErrorCode.RESOURCE_NOT_FOUND})
  @PostMapping("/{addressId}/make-default")
  public List<AddressResponse> makeDefault(
      @PathVariable UUID patientId,
      @PathVariable UUID addressId,
      @AuthenticationPrincipal AuthenticatedUser user) {
    return addresses.makeDefault(user.userId(), patientId, addressId);
  }

  /**
   * Removes an address that is not the default.
   *
   * @param patientId the patient
   * @param addressId the address
   * @param user the signed-in consumer
   */
  @Operation(
      operationId = "removeAddress",
      summary = "Remove a saved address",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.DEFAULT_ADDRESS_REMOVAL,
    ErrorCode.ACCESS_DENIED,
    ErrorCode.RESOURCE_NOT_FOUND
  })
  @DeleteMapping("/{addressId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void remove(
      @PathVariable UUID patientId,
      @PathVariable UUID addressId,
      @AuthenticationPrincipal AuthenticatedUser user) {
    addresses.remove(user.userId(), patientId, addressId);
  }
}
