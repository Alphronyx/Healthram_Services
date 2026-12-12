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
 * @param language the language chosen on the welcome screen; used only when the account is created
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
    @Valid DeviceRequest device) {

  /** Returns a description without the mobile number or OTP, so they cannot leak into logs. */
  @Override
  public String toString() {
    return "VerifyOtpRequest[mobileNumber=****, otp=****, language="
        + language
        + ", device="
        + device
        + "]";
  }
}
