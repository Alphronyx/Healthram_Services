/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service.impl;

import org.springframework.stereotype.Component;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.patient.dto.request.AddressRequest;
import com.healthram.domain.reference.dto.response.ServiceAreaResponse;
import com.healthram.domain.reference.service.ServiceAreaService;

import lombok.RequiredArgsConstructor;

/**
 * Works out the state of an entered address from its PIN code, the same way at sign-up (1.8) and in
 * Saved addresses (5.3). For a PIN code in our list the state comes from the list and the one typed
 * is ignored; for any other the patient must type it.
 */
@Component
@RequiredArgsConstructor
class AddressAreaResolver {

  /**
   * The service area of an address and the state to save.
   *
   * @param area what we know about the PIN code
   * @param state the state to save
   */
  record Resolved(ServiceAreaResponse area, String state) {}

  private final ServiceAreaService serviceAreas;

  /**
   * Resolves the state of an address.
   *
   * @param address the address entered
   * @return the area and state
   * @throws HealthRamException {@link ErrorCode#ADDRESS_STATE_REQUIRED} for a PIN code not in our
   *     list with no state typed
   */
  Resolved resolve(AddressRequest address) {
    var area = serviceAreas.lookup(address.pincode());
    var typed = address.state();
    var state =
        area.known() ? area.state() : typed == null || typed.isBlank() ? null : typed.strip();
    if (state == null) {
      throw new HealthRamException(ErrorCode.ADDRESS_STATE_REQUIRED);
    }
    return new Resolved(area, state);
  }
}
