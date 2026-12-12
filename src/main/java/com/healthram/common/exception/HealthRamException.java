/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.exception;

import java.util.Objects;

/**
 * Base class of every business exception thrown by HealthRam.
 *
 * <p>An exception carries an {@link ErrorCode}, which decides the HTTP status and the client-facing
 * message, plus optional message arguments. {@link GlobalExceptionHandler} turns it into an RFC
 * 9457 problem detail. The {@linkplain #getMessage() exception message} is for logs only and is
 * never sent to clients.
 */
public class HealthRamException extends RuntimeException {

  private final transient ErrorCode errorCode;
  private final transient Object[] messageArgs;

  /**
   * Creates an exception whose log message is the error code name.
   *
   * @param errorCode the error to report; must not be {@code null}
   * @param messageArgs arguments substituted into the localized client message
   */
  public HealthRamException(ErrorCode errorCode, Object... messageArgs) {
    this(errorCode, errorCode.name(), messageArgs);
  }

  /**
   * Creates an exception with a log message that explains the failure.
   *
   * @param errorCode the error to report; must not be {@code null}
   * @param logMessage message written to server logs; never shown to clients
   * @param messageArgs arguments substituted into the localized client message
   */
  public HealthRamException(ErrorCode errorCode, String logMessage, Object... messageArgs) {
    super(logMessage);
    this.errorCode = Objects.requireNonNull(errorCode, "errorCode");
    this.messageArgs = messageArgs == null ? new Object[0] : messageArgs.clone();
  }

  /**
   * Returns the error to report to the client.
   *
   * @return the error code
   */
  public ErrorCode getErrorCode() {
    return errorCode;
  }

  /**
   * Returns the arguments for the localized client message.
   *
   * @return a copy of the message arguments; never {@code null}
   */
  public Object[] getMessageArgs() {
    return messageArgs.clone();
  }
}
