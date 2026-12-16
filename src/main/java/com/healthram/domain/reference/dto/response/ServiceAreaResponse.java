/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.dto.response;

/**
 * Whether HealthRam delivers to a PIN code (screens 1.8, 1.9 and 6.5). An unknown PIN code is
 * reported as not served, with no city or state: the patient may still sign up, and support is
 * told.
 *
 * @param pincode the 6-digit PIN code
 * @param known {@code true} if the PIN code is in our list
 * @param serviceable {@code true} if we deliver there
 * @param city the city, or {@code null} for an unknown PIN code
 * @param state the state, or {@code null} for an unknown PIN code
 * @param expressAvailable {@code true} if express delivery is offered
 * @param coldChainAvailable {@code true} if cold-chain medicines can be delivered
 */
public record ServiceAreaResponse(
    String pincode,
    boolean known,
    boolean serviceable,
    String city,
    String state,
    boolean expressAvailable,
    boolean coldChainAvailable) {

  /**
   * Describes a PIN code that is not in our list.
   *
   * @param pincode the PIN code
   * @return an unknown, unserved area
   */
  public static ServiceAreaResponse unknown(String pincode) {
    return new ServiceAreaResponse(pincode, false, false, null, null, false, false);
  }
}
