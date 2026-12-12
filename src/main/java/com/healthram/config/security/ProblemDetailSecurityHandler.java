/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.security;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthram.common.exception.ErrorCode;
import com.healthram.common.response.ProblemDetailFactory;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Writes 401 and 403 responses raised by the security filter chain, before any controller runs.
 *
 * <p>The status and the RFC 6750 {@code WWW-Authenticate: Bearer ...} header come from Spring's
 * bearer-token handlers; the body is the same RFC 9457 problem detail that controllers return. The
 * reason a token was rejected is logged but not returned, so attackers learn nothing from it.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProblemDetailSecurityHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

  private final BearerTokenAuthenticationEntryPoint bearerEntryPoint =
      new BearerTokenAuthenticationEntryPoint();
  private final BearerTokenAccessDeniedHandler bearerAccessDeniedHandler =
      new BearerTokenAccessDeniedHandler();

  private final ProblemDetailFactory problemDetailFactory;
  private final ObjectMapper objectMapper;

  /** {@inheritDoc} Responds 401 with a problem detail. */
  @Override
  public void commence(
      HttpServletRequest request,
      HttpServletResponse response,
      AuthenticationException authException)
      throws IOException {
    log.debug(
        "Authentication failed on {}: {}", request.getRequestURI(), authException.getMessage());
    bearerEntryPoint.commence(request, response, authException);
    write(response, request, ErrorCode.AUTHENTICATION_REQUIRED);
  }

  /** {@inheritDoc} Responds 403 with a problem detail. */
  @Override
  public void handle(
      HttpServletRequest request,
      HttpServletResponse response,
      AccessDeniedException accessDeniedException)
      throws IOException {
    log.debug("Access denied on {}", request.getRequestURI());
    bearerAccessDeniedHandler.handle(request, response, accessDeniedException);
    write(response, request, ErrorCode.ACCESS_DENIED);
  }

  private void write(HttpServletResponse response, HttpServletRequest request, ErrorCode errorCode)
      throws IOException {
    var problem =
        problemDetailFactory.create(errorCode, request.getRequestURI(), request.getLocale());
    response.setStatus(errorCode.status().value());
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    objectMapper.writeValue(response.getOutputStream(), problem);
  }
}
