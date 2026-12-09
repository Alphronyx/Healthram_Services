/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.exception;

import org.springframework.http.HttpStatus;

import com.healthram.common.constant.ErrorCodes;

/** Thrown for order business-rule violations (refill too early, payment failure, etc.). */
public class OrderException extends HealthRamException {

  public OrderException(String message) {
    super(ErrorCodes.HRORD001, message, HttpStatus.UNPROCESSABLE_ENTITY);
  }

  public OrderException(String errorCode, String message) {
    super(errorCode, message, HttpStatus.UNPROCESSABLE_ENTITY);
  }

  public OrderException(String errorCode, String message, HttpStatus httpStatus) {
    super(errorCode, message, httpStatus);
  }
}
