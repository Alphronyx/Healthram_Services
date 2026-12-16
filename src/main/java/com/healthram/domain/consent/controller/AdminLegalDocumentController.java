/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.controller;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.config.openapi.ApiErrors;
import com.healthram.config.openapi.OpenApiConfig;
import com.healthram.domain.consent.dto.request.PublishLegalDocumentRequest;
import com.healthram.domain.consent.dto.response.LegalDocumentResponse;
import com.healthram.domain.consent.dto.response.LegalDocumentSummary;
import com.healthram.domain.consent.enums.LegalDocumentType;
import com.healthram.domain.consent.service.LegalDocumentPublishingService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** Admin screen 9.6: new versions of the Terms of Use, Privacy Policy and consent texts. */
@Tag(name = "Admin – Legal documents", description = "Publish the Terms of Use and Privacy Policy")
@RestController
@Validated
@PreAuthorize("@access.can(principal, 'compliance.legal_document.publish')")
@RequiredArgsConstructor
public class AdminLegalDocumentController {

  private final LegalDocumentPublishingService publishing;

  /**
   * Publishes a new version in English, or a translation of the current English version. It is in
   * force at once; apps pick it up within the cache time of {@code GET
   * /v1/legal-documents/{type}/latest} (10 minutes).
   *
   * @param request the text
   * @param user the staff member
   * @return the published version
   */
  @Operation(
      operationId = "publishLegalDocument",
      summary = "Publish a new version of a legal text, or a translation",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({
    ErrorCode.VALIDATION_FAILED,
    ErrorCode.ACCESS_DENIED,
    ErrorCode.LEGAL_DOCUMENT_VERSION_EXISTS,
    ErrorCode.LEGAL_DOCUMENT_VERSION_NOT_NEWER,
    ErrorCode.LEGAL_DOCUMENT_NOT_CURRENT_VERSION
  })
  @PostMapping("/v1/admin/legal-documents")
  @ResponseStatus(HttpStatus.CREATED)
  public LegalDocumentResponse publish(
      @Valid @RequestBody PublishLegalDocumentRequest request,
      @AuthenticationPrincipal AuthenticatedUser user) {
    return publishing.publish(request, user.userId());
  }

  /**
   * Lists every published version and language of a legal text, newest first.
   *
   * @param type {@code terms}, {@code privacy}, {@code family_access} or {@code guardian_consent}
   * @return the versions
   */
  @Operation(
      operationId = "listLegalDocumentVersions",
      summary = "Published versions of a legal text",
      security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH))
  @ApiErrors({ErrorCode.VALIDATION_FAILED, ErrorCode.ACCESS_DENIED})
  @GetMapping("/v1/admin/legal-documents")
  public List<LegalDocumentSummary> versions(
      @Parameter(example = "terms") @RequestParam @Pattern(regexp = LegalDocumentType.PATH_PATTERN)
          String type) {
    return publishing.versions(
        LegalDocumentType.fromDbValue(type)
            .orElseThrow(() -> new HealthRamException(ErrorCode.VALIDATION_FAILED, type)));
  }
}
