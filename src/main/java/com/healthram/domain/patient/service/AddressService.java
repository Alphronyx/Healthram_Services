/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service;

import java.util.List;
import java.util.UUID;

import com.healthram.domain.patient.dto.request.AddressRequest;
import com.healthram.domain.patient.dto.response.AddressResponse;

/**
 * A patient's saved delivery addresses (screen 5.3). Reading needs the patient's own login or VIEW;
 * changing needs the own login, MANAGE_CONSENT or ORDER.
 *
 * <p>Rules: at most {@link #MAX_ADDRESSES} live addresses; exactly one is the default; the default
 * cannot be removed (make another the default first); a removed address is kept for past orders.
 */
public interface AddressService {

  /** The most live addresses a patient may have. */
  int MAX_ADDRESSES = 10;

  /**
   * Lists the patient's addresses, the default first.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   * @return the addresses
   */
  List<AddressResponse> list(UUID accountId, UUID patientId);

  /**
   * Adds an address. The first one becomes the default.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   * @param request the address
   * @return the saved address
   */
  AddressResponse add(UUID accountId, UUID patientId, AddressRequest request);

  /**
   * Replaces an address with what was entered on the edit form.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   * @param addressId the address
   * @param request the address
   * @return the saved address
   */
  AddressResponse update(UUID accountId, UUID patientId, UUID addressId, AddressRequest request);

  /**
   * Makes an address the default ("Make default"); the old default stops being one.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   * @param addressId the address
   * @return the addresses as now saved, the default first
   */
  List<AddressResponse> makeDefault(UUID accountId, UUID patientId, UUID addressId);

  /**
   * Removes an address that is not the default.
   *
   * @param accountId the signed-in consumer
   * @param patientId the patient
   * @param addressId the address
   */
  void remove(UUID accountId, UUID patientId, UUID addressId);
}
