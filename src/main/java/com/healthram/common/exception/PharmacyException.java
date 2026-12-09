/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.exception;

import org.springframework.http.HttpStatus;

import com.healthram.common.constant.ErrorCodes;

/** Thrown for pharmacy business-rule violations (no stock, licence expired, etc.). */
public class PharmacyException extends HealthRamException {

  public PharmacyException(String message) {
    super(ErrorCodes.HRPHA001, message, HttpStatus.UNPROCESSABLE_ENTITY);
  }

  public PharmacyException(String errorCode, String message) {
    super(errorCode, message, HttpStatus.UNPROCESSABLE_ENTITY);
  }

  public PharmacyException(String errorCode, String message, HttpStatus httpStatus) {
    super(errorCode, message, httpStatus);
  }
}
