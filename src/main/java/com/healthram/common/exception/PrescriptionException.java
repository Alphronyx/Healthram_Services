/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.exception;

import org.springframework.http.HttpStatus;

import com.healthram.common.constant.ErrorCodes;

/** Thrown for prescription business-rule violations (expired Rx, unreadable image, etc.). */
public class PrescriptionException extends HealthRamException {

  public PrescriptionException(String message) {
    super(ErrorCodes.HRPRES001, message, HttpStatus.UNPROCESSABLE_ENTITY);
  }

  public PrescriptionException(String errorCode, String message) {
    super(errorCode, message, HttpStatus.UNPROCESSABLE_ENTITY);
  }

  public PrescriptionException(String errorCode, String message, HttpStatus httpStatus) {
    super(errorCode, message, httpStatus);
  }
}
