/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

import javax.crypto.SecretKey;

import jakarta.annotation.PostConstruct;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.healthram.common.constant.ErrorCodes;
import com.healthram.common.exception.HealthRamException;
import com.healthram.config.AppProperties;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Service responsible for JWT creation and validation in HealthRam.
 *
 * <p>JWT claims:
 *
 * <ul>
 *   <li>{@code sub} – patient UUID
 *   <li>{@code mobile} – masked mobile number
 *   <li>{@code sessionId} – unique session UUID
 *   <li>{@code iat} / {@code exp} – issued-at and expiry
 * </ul>
 *
 * <p>The signing key is an HMAC-SHA256 key loaded from {@code healthram.security.jwt-secret-key} (a
 * base64-encoded 256-bit secret).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class JwtTokenService {

  private static final String CLAIM_SESSION_ID = "sessionId";
  private static final String CLAIM_MOBILE = "mobile";

  private final AppProperties appProperties;

  private SecretKey signingKey;

  @PostConstruct
  public void init() {
    var base64Key = appProperties.security().jwtSecretKey();
    signingKey = Keys.hmacShaKeyFor(Base64.getDecoder().decode(base64Key));
    log.info("JwtTokenService initialised");
  }

  /**
   * Generates a signed JWT for the given patient.
   *
   * @param patientId patient UUID
   * @param maskedMobile masked mobile number (for logging only – never store plain mobile in JWT)
   * @return signed JWT string
   */
  public String generateToken(UUID patientId, String maskedMobile) {
    var ttlDays = appProperties.security().sessionTtlDays();
    var now = Instant.now();
    var expiry = now.plus(Duration.ofDays(ttlDays));

    return Jwts.builder()
        .subject(patientId.toString())
        .claim(CLAIM_MOBILE, maskedMobile)
        .claim(CLAIM_SESSION_ID, UUID.randomUUID().toString())
        .issuedAt(Date.from(now))
        .expiration(Date.from(expiry))
        .signWith(signingKey)
        .compact();
  }

  /**
   * Validates a JWT and returns its claims.
   *
   * @param token raw JWT string (without "Bearer " prefix)
   * @return parsed {@link Claims}
   * @throws HealthRamException with HRAUTH005 if expired, HRAUTH006 if invalid
   */
  public Claims validateAndGetClaims(String token) {
    try {
      return Jwts.parser().verifyWith(signingKey).build().parseSignedClaims(token).getPayload();
    } catch (ExpiredJwtException ex) {
      throw new HealthRamException(
          ErrorCodes.HRAUTH005,
          "Session has expired. Please sign in again.",
          HttpStatus.UNAUTHORIZED,
          ex);
    } catch (JwtException ex) {
      throw new HealthRamException(
          ErrorCodes.HRAUTH006, "Invalid or malformed token.", HttpStatus.UNAUTHORIZED, ex);
    }
  }

  /** Extracts the patient UUID from a valid token's {@code sub} claim. */
  public UUID extractPatientId(String token) {
    return UUID.fromString(validateAndGetClaims(token).getSubject());
  }

  /**
   * Extracts additional claims without re-validating signature (call after {@link
   * #validateAndGetClaims}).
   */
  public Map<String, Object> extractAllClaims(String token) {
    return validateAndGetClaims(token);
  }
}
