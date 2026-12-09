/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.exception;

import org.springframework.http.HttpStatus;

import com.healthram.common.constant.ErrorCodes;

/** Thrown when a patient record cannot be found by the given criteria. */
public class PatientNotFoundException extends HealthRamException {

  public PatientNotFoundException(String message) {
    super(ErrorCodes.HRPAT001, message, HttpStatus.NOT_FOUND);
  }

  public PatientNotFoundException(String errorCode, String message) {
    super(errorCode, message, HttpStatus.NOT_FOUND);
  }
}
