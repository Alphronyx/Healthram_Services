/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.consent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import com.healthram.support.SecurityIntegrationTest;

/** Legal texts as JSON, their PDFs generated on request, and the languages list (1.1). */
class LegalDocumentTest extends SecurityIntegrationTest {

  private static final String API = "https://api.test.healthram.local/healthram/api/";
  private static final String TERMS_EN = "d0000000-0000-4000-8000-000000000001";
  private static final String PRIVACY_EN = "d0000000-0000-4000-8000-000000000004";
  private static final String PRIVACY_OR = "d0000000-0000-4000-8000-000000000006";

  // ── The text ──────────────────────────────────────────────────────────

  @Test
  @DisplayName("the latest Terms of Use are public, cacheable and come as sections to draw")
  void termsWithoutToken() throws Exception {
    perform(get("/v1/legal-documents/terms/latest"))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("public")))
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, not(containsString("no-store"))))
        .andExpect(header().exists(HttpHeaders.ETAG))
        .andExpect(jsonPath("$.id").value(TERMS_EN))
        .andExpect(jsonPath("$.type").value("terms"))
        .andExpect(jsonPath("$.languageCode").value("en"))
        .andExpect(jsonPath("$.requestedLanguageCode").value("en"))
        .andExpect(jsonPath("$.title").value("Terms of Use"))
        .andExpect(jsonPath("$.sections.length()").value(6))
        .andExpect(jsonPath("$.sections[0].id").value("our-service"))
        .andExpect(jsonPath("$.sections[0].heading").value("1. Our service"))
        .andExpect(jsonPath("$.sections[0].blocks[0].type").value("paragraph"))
        .andExpect(jsonPath("$.sections[4].blocks[1].type").value("link"))
        .andExpect(jsonPath("$.sections[4].blocks[1].href").value("tel:108"))
        .andExpect(jsonPath("$.contentHash").value(matchesPattern("[0-9a-f]{64}")))
        .andExpect(jsonPath("$.pdfUrl").value(API + "v1/legal-documents/" + TERMS_EN + "/pdf"))
        .andExpect(jsonPath("$.contentUrl").doesNotExist());
  }

  @Test
  @DisplayName("lists keep their style and items")
  void privacyList() throws Exception {
    perform(get("/v1/legal-documents/privacy/latest"))
        .andExpect(jsonPath("$.subtitle").value(containsString("Data Protection Act, 2023")))
        .andExpect(jsonPath("$.sections[1].blocks[0].type").value("list"))
        .andExpect(jsonPath("$.sections[1].blocks[0].style").value("bullet"))
        .andExpect(jsonPath("$.sections[1].blocks[0].items.length()").value(3));
  }

  @Test
  @DisplayName("an unchanged text answers 304 to If-None-Match")
  void notModified() throws Exception {
    var etag =
        perform(get("/v1/legal-documents/terms/latest"))
            .andReturn()
            .getResponse()
            .getHeader(HttpHeaders.ETAG);
    perform(get("/v1/legal-documents/terms/latest").header(HttpHeaders.IF_NONE_MATCH, etag))
        .andExpect(status().isNotModified());
  }

  @Test
  @DisplayName("the Privacy Policy comes in the language asked for")
  void privacyInOdia() throws Exception {
    perform(get("/v1/legal-documents/privacy/latest").param("language", "or"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(PRIVACY_OR))
        .andExpect(jsonPath("$.languageCode").value("or"))
        .andExpect(jsonPath("$.title").value("ଗୋପନୀୟତା ନୀତି"));
  }

  @Test
  @DisplayName("a text that is not translated falls back to English, and says so")
  void untranslatedFallsBackToEnglish() throws Exception {
    perform(get("/v1/legal-documents/family_access/latest").param("language", "hi"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.languageCode").value("en"))
        .andExpect(jsonPath("$.requestedLanguageCode").value("hi"))
        .andExpect(jsonPath("$.version").value("1.1"))
        .andExpect(
            jsonPath("$.sections[0].blocks[1].items[3]")
                .value(containsString("allergies and health conditions")));
  }

  @Test
  @DisplayName("a newly published version is the latest; its hash is computed by the database")
  void newVersion() throws Exception {
    jdbc.sql(
            """
            INSERT INTO consent.legal_document
                   (doc_type, version, language_code, title, sections, content_hash)
            VALUES ('terms', '1.1', 'en', 'Terms of Use',
                    '[{"id":"a","heading":"A","blocks":[{"type":"paragraph","text":"New."}]}]',
                    'forged')
            """)
        .update();

    perform(get("/v1/legal-documents/terms/latest"))
        .andExpect(jsonPath("$.version").value("1.1"))
        .andExpect(jsonPath("$.contentHash").value(matchesPattern("[0-9a-f]{64}")));
  }

  @Test
  @DisplayName("a published version cannot be changed")
  void publishedIsFixed() {
    assertThatThrownBy(
            () ->
                jdbc.sql("UPDATE consent.legal_document SET title = 'Changed' WHERE id = ?::uuid")
                    .param(TERMS_EN)
                    .update())
        .isInstanceOf(DataAccessException.class)
        .hasMessageContaining("publish a new version");
  }

  @Test
  @DisplayName("an unknown type or a malformed language is refused")
  void validation() throws Exception {
    perform(get("/v1/legal-documents/cookies/latest"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRGEN001"));
    perform(get("/v1/legal-documents/terms/latest").param("language", "english"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRGEN001"));
  }

  @Test
  @DisplayName("other legal-document routes are not public")
  void onlyLatestAndPdfArePublic() throws Exception {
    perform(get("/v1/legal-documents/terms")).andExpect(status().isUnauthorized());
  }

  // ── The PDF ───────────────────────────────────────────────────────────

  @Test
  @DisplayName("the PDF is generated from the text, public, and cacheable for good")
  void pdf() throws Exception {
    var response =
        perform(get("/v1/legal-documents/" + PRIVACY_EN + "/pdf"))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_PDF))
            .andExpect(
                header()
                    .string(
                        HttpHeaders.CONTENT_DISPOSITION,
                        containsString("healthram-privacy-1.0-en.pdf")))
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("immutable")))
            .andReturn()
            .getResponse();
    var bytes = response.getContentAsByteArray();
    assertThat(new String(bytes, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    try (var pdf = Loader.loadPDF(bytes)) {
      assertThat(pdf.getNumberOfPages()).isPositive();
      assertThat(pdf.getDocumentInformation().getTitle()).isEqualTo("Privacy Policy");
      assertThat(pdf.getDocumentCatalog().getLanguage()).isEqualTo("en");
      assertThat(linkTargets(pdf)).contains("mailto:grievance@healthram.example");
    }

    perform(
            get("/v1/legal-documents/" + PRIVACY_EN + "/pdf")
                .header(HttpHeaders.IF_NONE_MATCH, response.getHeader(HttpHeaders.ETAG)))
        .andExpect(status().isNotModified());
  }

  @Test
  @DisplayName("the PDF works in Odia and Hindi too, and an unknown version is not found")
  void pdfOtherLanguages() throws Exception {
    for (var id : new String[] {PRIVACY_OR, "d0000000-0000-4000-8000-000000000002"}) {
      var bytes =
          perform(get("/v1/legal-documents/" + id + "/pdf"))
              .andExpect(status().isOk())
              .andReturn()
              .getResponse()
              .getContentAsByteArray();
      try (var pdf = Loader.loadPDF(bytes)) {
        assertThat(pdf.getNumberOfPages()).isPositive();
      }
    }
    perform(get("/v1/legal-documents/d0000000-0000-4000-8000-00000000ffff/pdf"))
        .andExpect(status().isNotFound());
  }

  // ── Languages (1.1) ───────────────────────────────────────────────────

  @Test
  @DisplayName("the languages for 1.1 are public, English first, with native names")
  void languages() throws Exception {
    perform(get("/v1/languages"))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("public")))
        .andExpect(jsonPath("$[0].code").value("en"))
        .andExpect(jsonPath("$[*].code").value(contains("en", "hi", "or")))
        .andExpect(jsonPath("$[2].name").value("Odia"))
        .andExpect(jsonPath("$[2].nativeName").value("ଓଡ଼ିଆ"));
  }

  private static List<String> linkTargets(PDDocument pdf) throws IOException {
    var targets = new ArrayList<String>();
    for (var page : pdf.getPages()) {
      for (var annotation : page.getAnnotations()) {
        if (annotation instanceof PDAnnotationLink link
            && link.getAction() instanceof PDActionURI uri) {
          targets.add(uri.getURI());
        }
      }
    }
    return targets;
  }
}
