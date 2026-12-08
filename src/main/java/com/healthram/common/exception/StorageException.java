/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.exception;

import com.healthram.common.constant.ErrorCodes;
import org.springframework.http.HttpStatus;

/** Thrown when an S3 upload, download, or pre-signed URL generation fails. */
public class StorageException extends HealthRamException {

  public StorageException(String message) {
    super(ErrorCodes.HRS3001, message, HttpStatus.INTERNAL_SERVER_ERROR);
  }

  public StorageException(String message, Throwable cause) {
    super(ErrorCodes.HRS3001, message, HttpStatus.INTERNAL_SERVER_ERROR, cause);
  }

  public StorageException(String errorCode, String message, Throwable cause) {
    super(errorCode, message, HttpStatus.INTERNAL_SERVER_ERROR, cause);
  }
}
