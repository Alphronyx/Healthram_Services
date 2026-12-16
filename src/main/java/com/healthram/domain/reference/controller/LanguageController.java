/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.controller;

import java.time.Duration;
import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.domain.reference.dto.response.LanguageResponse;
import com.healthram.domain.reference.service.LanguageService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * The languages for screen 1.1, public because the patient has no account yet. The chosen code is
 * sent as {@code language} to {@code POST /v1/auth/otp/verify}, which saves it on a new account.
 */
@Tag(name = "Languages", description = "The languages the app is offered in")
@RestController
@RequiredArgsConstructor
public class LanguageController {

  /** The list changes rarely; apps and proxies may keep it for an hour. */
  private static final CacheControl CACHE = CacheControl.maxAge(Duration.ofHours(1)).cachePublic();

  private final LanguageService languages;

  /**
   * Lists the languages the app is offered in, English first.
   *
   * @return the languages
   */
  @Operation(operationId = "listLanguages", summary = "Languages for the first screen")
  @GetMapping("/v1/languages")
  public ResponseEntity<List<LanguageResponse>> list() {
    return ResponseEntity.ok().cacheControl(CACHE).body(languages.activeLanguages());
  }
}
