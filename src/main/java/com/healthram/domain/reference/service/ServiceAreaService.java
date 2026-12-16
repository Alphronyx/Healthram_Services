/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.service;

import java.util.UUID;

import com.healthram.domain.reference.dto.request.ServiceAreaUpdateRequest;
import com.healthram.domain.reference.dto.response.ServiceAreaResponse;

/** Where HealthRam operates ({@code ref.pincode_service_area}). */
public interface ServiceAreaService {

  /**
   * Reports whether a PIN code is known and served.
   *
   * @param pincode a 6-digit PIN code
   * @return {@code true} if served
   */
  boolean isServiceable(String pincode);

  /**
   * Looks up a PIN code: served or not, and its city and state when known.
   *
   * @param pincode a 6-digit PIN code
   * @return the area; {@link ServiceAreaResponse#unknown} if it is not in our list
   */
  ServiceAreaResponse lookup(String pincode);

  /**
   * Opens, closes or changes delivery to a PIN code, adding it if it is not in the list. Opening it
   * is what makes the waiting patients' "delivery has started" SMS due.
   *
   * @param pincode a 6-digit PIN code
   * @param request where it is and how we deliver there
   * @param actorId the staff member making the change, for the log
   * @return the area as it now is
   */
  ServiceAreaResponse update(String pincode, ServiceAreaUpdateRequest request, UUID actorId);
}
