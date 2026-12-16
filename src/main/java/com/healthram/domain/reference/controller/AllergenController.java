/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.controller;

import java.time.Duration;
import java.util.List;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.exception.ErrorCode;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.config.openapi.OpenApiConfig;
import com.healthram.domain.reference.dto.response.AllergenResponse;
import com.healthram.domain.reference.enums.AllergenCategory;
import com.healthram.domain.reference.service.AllergenService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Allergen suggestions for screen 1.10. The list is the same for everyone, so the app may keep an
 * answer for a few minutes.
 */
@Tag(name = "Allergens", description = "The allergen master list")
@RestController
@Validated
@RequiredArgsConstructor
public class AllergenController {

  private static final CacheControl CACHE =
      CacheControl.maxAge(Duration.ofMinutes(5)).cachePrivate();

  private final AllergenService allergens;

  /**
   * Suggests allergens as the patient types on a tab. An empty list is not an error: the app then
   * offers to add the typed text.
   *
   * @param category the tab: {@code MEDICINE}, {@code FOOD} or {@code OTHER}
   * @param q what the patient typed
   * @param limit the most suggestions
   * @return the suggestions, best match first
   */
  @Operation(
      operationId = "searchAllergens",
      summary = "Suggest allergens as the patient types",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors(ErrorCode.VALIDATION_FAILED)
  @GetMapping("/v1/allergens")
  public ResponseEntity<List<AllergenResponse>> search(
      @Parameter(description = "The tab being typed on", example = "MEDICINE") @RequestParam
          AllergenCategory category,
      @Parameter(description = "What the patient typed", example = "peni")
          @RequestParam
          @NotBlank
          @Size(min = AllergenService.MIN_QUERY_LENGTH, max = AllergenService.MAX_QUERY_LENGTH)
          String q,
      @Parameter(description = "The most suggestions")
          @RequestParam(defaultValue = "10")
          @Min(1)
          @Max(AllergenService.MAX_LIMIT)
          int limit) {
    return ResponseEntity.ok().cacheControl(CACHE).body(allergens.search(category, q, limit));
  }
}
