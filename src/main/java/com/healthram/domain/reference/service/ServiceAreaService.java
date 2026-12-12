/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.service;

/** Where HealthRam operates ({@code ref.pincode_service_area}). */
public interface ServiceAreaService {

  /**
   * Reports whether a PIN code is known and served.
   *
   * @param pincode a 6-digit PIN code
   * @return {@code true} if served
   */
  boolean isServiceable(String pincode);
}
