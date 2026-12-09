/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.exception;

import org.springframework.http.HttpStatus;

import com.healthram.common.constant.ErrorCodes;

/** Thrown when the patient submits an OTP after its 5-minute TTL has elapsed. */
public class OtpExpiredException extends HealthRamException {

  public OtpExpiredException() {
    super(
        ErrorCodes.HRAUTH002, "OTP has expired. Please request a new one.", HttpStatus.BAD_REQUEST);
  }

  public OtpExpiredException(String message) {
    super(ErrorCodes.HRAUTH002, message, HttpStatus.BAD_REQUEST);
  }
}
