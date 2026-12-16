/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.medicine.controller;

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
import com.healthram.domain.medicine.dto.response.MedicineResponse;
import com.healthram.domain.medicine.service.MedicineService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Medicine suggestions for screen 1.11 ("search by medicine name"). The catalogue is the same for
 * everyone, so the app may keep an answer for a few minutes.
 */
@Tag(name = "Medicines", description = "The medicine catalogue")
@RestController
@Validated
@RequiredArgsConstructor
public class MedicineController {

  private static final CacheControl CACHE =
      CacheControl.maxAge(Duration.ofMinutes(5)).cachePrivate();

  private final MedicineService medicines;

  /**
   * Suggests medicines as the patient types: brand name ("Glycomet"), other name ("Metformin 500")
   * or generic name ("metformin"). Case, spaces and punctuation are ignored. An empty list is not
   * an error: the app then offers to add the typed name.
   *
   * @param q what the patient typed
   * @param limit the most suggestions
   * @return the suggestions, best match first
   */
  @Operation(
      operationId = "searchMedicines",
      summary = "Suggest medicines as the patient types",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors(ErrorCode.VALIDATION_FAILED)
  @GetMapping("/v1/medicines")
  public ResponseEntity<List<MedicineResponse>> search(
      @Parameter(description = "What the patient typed", example = "glyco")
          @RequestParam
          @NotBlank
          @Size(max = MedicineService.MAX_QUERY_LENGTH)
          String q,
      @Parameter(description = "The most suggestions")
          @RequestParam(defaultValue = "10")
          @Min(1)
          @Max(MedicineService.MAX_LIMIT)
          int limit) {
    return ResponseEntity.ok().cacheControl(CACHE).body(medicines.search(q, limit));
  }
}
