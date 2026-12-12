/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.openapi;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import com.healthram.common.exception.ErrorCode;

/**
 * Lists the business errors an endpoint can return, so that the OpenAPI document shows every error
 * code with its HTTP status and message.
 *
 * <p>List only errors specific to the endpoint. These are added to every operation automatically:
 *
 * <ul>
 *   <li>{@link ErrorCode#VALIDATION_FAILED} when the operation takes input, and {@link
 *       ErrorCode#MALFORMED_REQUEST} when it takes a request body;
 *   <li>{@link ErrorCode#AUTHENTICATION_REQUIRED} and {@link ErrorCode#ACCESS_DENIED} when it needs
 *       a token;
 *   <li>{@link ErrorCode#INTERNAL_ERROR} always.
 * </ul>
 *
 * @see OpenApiConfig#errorResponses
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ApiErrors {

  /**
   * The errors this endpoint can return.
   *
   * @return the error codes
   */
  ErrorCode[] value();
}
