/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.mapper;

import com.healthram.common.util.PhoneNumbers;
import com.healthram.domain.patient.dto.response.AddressResponse;
import com.healthram.domain.patient.entity.Address;

/** Turns a saved {@link Address} into what the apps see: the recipient's number is masked. */
public final class AddressMapper {

  private AddressMapper() {}

  /**
   * Maps a saved address.
   *
   * @param address the address
   * @return the response
   */
  public static AddressResponse toResponse(Address address) {
    return new AddressResponse(
        address.getId(),
        address.getLabel(),
        address.getLabelName(),
        address.getRecipientName(),
        PhoneNumbers.mask(address.getRecipientMobile()),
        address.getLine1(),
        address.getArea(),
        address.getLandmark(),
        address.getCity(),
        address.getState(),
        address.getPincode(),
        address.isDefault(),
        address.location().orElse(null));
  }
}
