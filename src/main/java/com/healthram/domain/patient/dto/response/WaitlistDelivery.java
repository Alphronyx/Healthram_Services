/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.response;

import java.util.UUID;

import com.healthram.common.util.PhoneNumbers;

/**
 * One "delivery has started" SMS to send, claimed from the delivery waitlist.
 *
 * @param id the waitlist entry, to report the outcome against
 * @param mobileE164 the recipient
 * @param languageCode the language of the message
 * @param pincode the PIN code now served
 * @param attempt which attempt this is, from 1
 */
public record WaitlistDelivery(
    UUID id, String mobileE164, String languageCode, String pincode, int attempt) {

  @Override
  public String toString() {
    return "WaitlistDelivery[id="
        + id
        + ", mobile="
        + PhoneNumbers.mask(mobileE164)
        + ", pincode="
        + pincode
        + ", attempt="
        + attempt
        + "]";
  }
}
