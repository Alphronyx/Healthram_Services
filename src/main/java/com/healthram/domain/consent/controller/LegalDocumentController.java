/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.controller;

import java.time.Duration;
import java.util.UUID;

import jakarta.validation.constraints.Pattern;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.domain.consent.config.LegalDocumentProperties;
import com.healthram.domain.consent.dto.response.LegalDocumentResponse;
import com.healthram.domain.consent.enums.LegalDocumentType;
import com.healthram.domain.consent.service.ConsentService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * The legal texts, public because they must be readable before sign-up (DPDP Act 2023; app store
 * rules). The text is JSON that the apps draw natively; the PDF is generated from it on request.
 */
@Tag(name = "Legal documents", description = "Terms of Use, Privacy Policy and consent texts")
@RestController
@Validated
@RequiredArgsConstructor
public class LegalDocumentController {

  /** A version never changes, so its PDF may be kept for as long as caches like. */
  private static final CacheControl PDF_CACHE =
      CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable();

  private final ConsentService consents;
  private final LegalDocumentProperties properties;

  /**
   * Returns the latest version of a legal text, with its full text as sections. Send {@code
   * If-None-Match} with the last {@code ETag} to get {@code 304} when nothing has changed.
   *
   * @param type {@code terms}, {@code privacy}, {@code family_access} or {@code guardian_consent}
   * @param language the language wanted; English when the text is not translated
   * @param request the request, for the {@code ETag} check
   * @return the version, or {@code 304 Not Modified}
   */
  @Operation(
      operationId = "getLatestLegalDocument",
      summary = "Latest Terms of Use, Privacy Policy or consent text")
  @ApiErrors(ErrorCode.VALIDATION_FAILED)
  @GetMapping("/v1/legal-documents/{type}/latest")
  public ResponseEntity<LegalDocumentResponse> latest(
      @Parameter(example = "terms") @PathVariable @Pattern(regexp = LegalDocumentType.PATH_PATTERN)
          String type,
      @Parameter(example = "or") @RequestParam(defaultValue = "en") @Pattern(regexp = "[a-z]{2}")
          String language,
      WebRequest request) {
    var documentType =
        LegalDocumentType.fromDbValue(type)
            .orElseThrow(() -> new HealthRamException(ErrorCode.VALIDATION_FAILED, type));
    var document = consents.latestDocument(documentType, language);
    // The same text in English answers both "en" and an untranslated language: tag both.
    var etag = document.contentHash() + "-" + language;
    if (request.checkNotModified(etag)) {
      return null;
    }
    return ResponseEntity.ok()
        .cacheControl(CacheControl.maxAge(properties.cacheMaxAge()).cachePublic())
        .eTag(etag)
        .body(document);
  }

  /**
   * Returns one version of a legal text as a PDF, generated from its text.
   *
   * @param documentId the version, from {@code pdfUrl} or {@code id}
   * @param request the request, for the {@code ETag} check
   * @return the PDF, or {@code 304 Not Modified}
   */
  @Operation(
      operationId = "getLegalDocumentPdf",
      summary = "A legal text as a PDF",
      responses =
          @ApiResponse(
              responseCode = "200",
              description = "The PDF",
              content =
                  @Content(
                      mediaType = MediaType.APPLICATION_PDF_VALUE,
                      schema = @Schema(type = "string", format = "binary"))))
  @ApiErrors(ErrorCode.RESOURCE_NOT_FOUND)
  @GetMapping(value = "/v1/legal-documents/{documentId}/pdf")
  public ResponseEntity<byte[]> pdf(@PathVariable UUID documentId, WebRequest request) {
    if (request.checkNotModified(consents.document(documentId).contentHash())) {
      return null;
    }
    var pdf = consents.pdf(documentId);
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_PDF)
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.inline().filename(pdf.fileName()).build().toString())
        .cacheControl(PDF_CACHE)
        .eTag(pdf.contentHash())
        .body(pdf.content());
  }
}
