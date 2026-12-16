/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import com.healthram.common.validation.ValidMobileNumber;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Completes consumer sign-in with the OTP received by SMS. The first sign-in with a number creates
 * the account.
 *
 * @param mobileNumber the mobile number the OTP was sent to
 * @param otp the OTP
 * @param language the language chosen on screen 1.1. A new account is created in it; an existing
 *     account switches to it, with its own profile and its SMS. Optional: leave it out when screen
 *     1.1 was not shown, to keep the saved language.
 * @param device the device signing in; recommended, so that the user can see and end the session
 */
public record VerifyOtpRequest(
    @Schema(example = "9437000001") @NotBlank @ValidMobileNumber String mobileNumber,
    @Schema(example = "123456")
        @NotBlank
        @Pattern(regexp = "\\d{4,8}", message = "must be 4 to 8 digits")
        String otp,
    @Schema(example = "or") @Pattern(regexp = "[a-z]{2}", message = "must be a language code")
        String language,
    @Valid DeviceRequest device,
    @Schema(
            description =
                "\"Keep me signed in on this phone\" (screen 1.3). false: a short session and the"
                    + " phone is not remembered. Omitted: true.",
            example = "true")
        Boolean keepSignedIn) {

  /**
   * Reports whether the patient keeps this phone signed in; ticked unless the app says otherwise.
   *
   * @return {@code false} only if the box was unticked
   */
  public boolean keepsSignedIn() {
    return !Boolean.FALSE.equals(keepSignedIn);
  }

  /** Returns a description without the mobile number or OTP, so they cannot leak into logs. */
  @Override
  public String toString() {
    return "VerifyOtpRequest[mobileNumber=****, otp=****, language="
        + language
        + ", device="
        + device
        + ", keepSignedIn="
        + keepSignedIn
        + "]";
  }
}
