/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.healthram.common.validation.ValidMobileNumber;
import com.healthram.domain.patient.enums.AddressLabel;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The delivery address (screens 1.8, 1.9 and 6.5). A PIN code we do not serve yet is accepted: the
 * patient can still sign up, and support is told.
 *
 * @param label "Save address as"; {@code HOME} if not given
 * @param labelName the words shown for the address, for example "Ravi (son)"; optional
 * @param recipientName who receives the parcel; the patient if not given
 * @param recipientMobile who the delivery person calls, 10 digits; the patient's number (or the
 *     account holder's) if not given
 * @param line1 house, flat or building
 * @param area area and street
 * @param landmark a landmark; optional
 * @param pincode the 6-digit PIN code
 * @param city the city
 * @param state the state; needed only when the PIN code is not in our list (otherwise taken from
 *     it)
 * @param notifyWhenServed "Notify me by SMS when delivery starts here" (1.9)
 * @param location the GPS fix or map pin; optional
 */
public record AddressRequest(
    @Schema(example = "HOME") AddressLabel label,
    @Schema(example = "Ravi (son)") @Pattern(regexp = ".*\\S.*") @Size(max = 40) String labelName,
    @Schema(example = "Ravi Das") @Pattern(regexp = ".*\\S.*") @Size(max = 120)
        String recipientName,
    @Schema(example = "9437000010") @ValidMobileNumber String recipientMobile,
    @Schema(example = "14, 3rd Cross") @NotBlank @Size(max = 200) String line1,
    @Schema(example = "Indiranagar") @NotBlank @Size(max = 200) String area,
    @Schema(example = "Near Indiranagar Post Office") @Size(max = 200) String landmark,
    @Schema(example = "751001") @NotBlank @Pattern(regexp = "[1-9][0-9]{5}") String pincode,
    @Schema(example = "Bhubaneswar") @NotBlank @Size(max = 80) String city,
    @Schema(example = "Odisha") @Size(max = 80) String state,
    @Schema(
            example = "true",
            description =
                "Where we do not deliver yet (1.9): send an SMS when delivery starts here."
                    + " Ignored where we already deliver.")
        Boolean notifyWhenServed,
    @Schema(
            description =
                "From \"Use my current location\" or a map pin, for the delivery rider. Optional.")
        @Valid
        GeoLocationRequest location) {

  /**
   * Returns the label, {@code HOME} by default.
   *
   * @return the label
   */
  public AddressLabel labelOrDefault() {
    return label == null ? AddressLabel.HOME : label;
  }

  /**
   * Whether the patient asked for an SMS when delivery starts.
   *
   * @return {@code true} only if the box was ticked
   */
  public boolean wantsDeliveryNotice() {
    return Boolean.TRUE.equals(notifyWhenServed);
  }

  /** Returns a description without personal data, so it cannot leak into logs. */
  @Override
  public String toString() {
    return "AddressRequest[pincode=" + pincode + "]";
  }
}
