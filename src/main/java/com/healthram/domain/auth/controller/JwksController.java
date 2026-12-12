/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.controller;

import java.time.Duration;
import java.util.Map;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.config.security.JwtKeys;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Publishes the public keys that verify access tokens (RFC 7517).
 *
 * <p>Services split out of this monolith later can verify tokens with these keys alone, without
 * sharing a secret.
 */
@Tag(name = "Auth – Keys", description = "Public keys for access-token verification")
@RestController
@RequiredArgsConstructor
public class JwksController {

  private final JwtKeys jwtKeys;

  /**
   * Returns the JSON Web Key Set with the current and any still-accepted previous public keys.
   *
   * @return the JWKS; cacheable for five minutes
   */
  @Operation(operationId = "getJwks", summary = "JSON Web Key Set")
  @GetMapping("/.well-known/jwks.json")
  public ResponseEntity<Map<String, Object>> jwks() {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic())
        .body(jwtKeys.publicJwks());
  }
}
