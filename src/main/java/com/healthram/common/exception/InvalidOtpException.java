/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.exception;

import org.springframework.http.HttpStatus;

import com.healthram.common.constant.ErrorCodes;

/** Thrown when the OTP provided by the patient does not match the stored value. */
public class InvalidOtpException extends HealthRamException {

  public InvalidOtpException(String message) {
    super(ErrorCodes.HRAUTH001, message, HttpStatus.BAD_REQUEST);
  }

  public InvalidOtpException(String message, int attemptsRemaining) {
    super(
        ErrorCodes.HRAUTH001,
        message + " – " + attemptsRemaining + " attempt(s) remaining",
        HttpStatus.BAD_REQUEST);
  }
}
