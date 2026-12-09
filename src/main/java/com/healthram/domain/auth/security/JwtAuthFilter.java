/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.security;

import java.io.IOException;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthram.common.constant.AppConstants;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.response.ApiResponse;
import com.healthram.config.AppProperties;
import com.healthram.domain.auth.service.JwtTokenService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * JWT authentication filter for HealthRam.
 *
 * <p>Executed once per request. For every non-exempted endpoint:
 *
 * <ol>
 *   <li>Extracts the {@code Authorization: Bearer <token>} header.
 *   <li>Validates the JWT via {@link JwtTokenService}.
 *   <li>Sets a {@link UsernamePasswordAuthenticationToken} in the {@link SecurityContextHolder}.
 * </ol>
 *
 * <p>On failure, writes a JSON {@link ApiResponse} error response directly (no redirect).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

  private final JwtTokenService jwtTokenService;
  private final AppProperties appProperties;
  private final ObjectMapper objectMapper;

  private final AntPathMatcher pathMatcher = new AntPathMatcher();

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
      return true;
    }
    var exempted = appProperties.security().exemptedUrls();
    if (exempted == null) {
      return false;
    }
    var path = request.getRequestURI();
    return exempted.stream().anyMatch(pattern -> pathMatcher.match(pattern, path));
  }

  @Override
  protected void doFilterInternal(
      @NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull FilterChain filterChain)
      throws ServletException, IOException {

    var authHeader = request.getHeader(AppConstants.HEADER_AUTHORIZATION);

    if (authHeader == null || !authHeader.startsWith(AppConstants.HEADER_BEARER_PREFIX)) {
      filterChain.doFilter(request, response);
      return;
    }

    var token = authHeader.substring(AppConstants.HEADER_BEARER_PREFIX.length());

    try {
      var claims = jwtTokenService.validateAndGetClaims(token);
      var patientId = claims.getSubject();

      if (patientId != null && SecurityContextHolder.getContext().getAuthentication() == null) {
        var authToken = new UsernamePasswordAuthenticationToken(patientId, null, List.of());
        authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authToken);
      }

      filterChain.doFilter(request, response);

    } catch (HealthRamException ex) {
      SecurityContextHolder.clearContext();
      log.warn(
          "JWT validation failed: errorCode={}, message={}", ex.getErrorCode(), ex.getMessage());
      writeErrorResponse(response, ex.getHttpStatus().value(), ex.getErrorCode(), ex.getMessage());
    }
  }

  private void writeErrorResponse(
      HttpServletResponse response, int status, String errorCode, String message)
      throws IOException {
    response.setStatus(status);
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response
        .getWriter()
        .write(objectMapper.writeValueAsString(ApiResponse.error(status, errorCode, message)));
  }
}
