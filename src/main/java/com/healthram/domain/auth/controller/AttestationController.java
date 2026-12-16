/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.web.ClientContext;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.domain.auth.dto.request.AppAttestKeyRequest;
import com.healthram.domain.auth.dto.response.AttestationChallengeResponse;
import com.healthram.domain.auth.service.AttestationService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Proof that "send OTP" comes from the genuine app or a person on the website (screen 1.2). Public:
 * the patient has no account yet. See {@code docs/backend-design/app-attestation.md}.
 */
@Tag(name = "App attestation", description = "Prove a request comes from the genuine app")
@RestController
@RequestMapping("/v1/auth/attestation")
@RequiredArgsConstructor
public class AttestationController {

  private final AttestationService attestationService;

  /**
   * Issues a one-time challenge to bind a proof to.
   *
   * @param httpRequest the HTTP request
   * @return the challenge
   */
  @Operation(operationId = "getAttestationChallenge", summary = "Get a one-time challenge")
  @ApiErrors({ErrorCode.RATE_LIMITED})
  @PostMapping("/challenge")
  public AttestationChallengeResponse challenge(HttpServletRequest httpRequest) {
    return attestationService.challenge(ClientContext.from(httpRequest));
  }

  /**
   * Registers an iPhone app installation's App Attest key, once, before its first "send OTP".
   *
   * @param request the key id, attestation and challenge
   * @param httpRequest the HTTP request
   */
  @Operation(operationId = "registerAppAttestKey", summary = "Register an Apple App Attest key")
  @ApiErrors({ErrorCode.APP_NOT_VERIFIED, ErrorCode.VALIDATION_FAILED, ErrorCode.RATE_LIMITED})
  @PostMapping("/apple-keys")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void registerAppleKey(
      @Valid @RequestBody AppAttestKeyRequest request, HttpServletRequest httpRequest) {
    attestationService.registerAppleKey(request, ClientContext.from(httpRequest));
  }
}
