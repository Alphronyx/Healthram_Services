/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.response;

import java.util.UUID;

import com.healthram.domain.patient.enums.AddressLabel;

/**
 * A saved delivery address.
 *
 * @param addressId the address id
 * @param label home, work or other
 * @param labelName the words to show, for example "Ravi (son)"; omitted to show the label
 * @param recipientName who receives the parcel
 * @param recipientMobile who the delivery person calls, masked
 * @param line1 house, flat or building
 * @param area area and street
 * @param landmark a landmark, or {@code null}
 * @param city the city
 * @param state the state
 * @param pincode the PIN code
 * @param isDefault {@code true} for the default address
 * @param location the GPS fix or map pin; omitted if none was given
 */
public record AddressResponse(
    UUID addressId,
    AddressLabel label,
    String labelName,
    String recipientName,
    String recipientMobile,
    String line1,
    String area,
    String landmark,
    String city,
    String state,
    String pincode,
    boolean isDefault,
    GeoLocationResponse location) {}
