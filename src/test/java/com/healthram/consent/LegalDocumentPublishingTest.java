/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.consent;

import static com.healthram.support.SignUpRequests.adultDob;
import static com.healthram.support.SignUpRequests.consents;
import static com.healthram.support.SignUpRequests.selfRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import com.healthram.support.SecurityIntegrationTest;
import com.healthram.support.SignUpRequests;

/**
 * Screens 1.5, 1.6 and 9.6: the Terms of Use and Privacy Policy change without an app release.
 * English is published first; a reader of a language whose translation is behind gets the current
 * English text, never an outdated translation.
 */
class LegalDocumentPublishingTest extends SecurityIntegrationTest {

  private static final String ADMIN_API = "/v1/admin/legal-documents";
  private static final String ADMIN = "sanjay.mishra@healthram.in";
  private static final String OPS = "deepak.rath@healthram.in";

  /** A Hindi wording of the marketing purpose, version 1.0, added by a test. */
  private static final String MARKETING_HI_1_0 = "d1000000-0000-4000-8000-00000000a001";

  /** The seeded Hindi Terms of Use, version 1.0. */
  private static final String TERMS_HI_1_0 = "d0000000-0000-4000-8000-000000000002";

  // ── Publishing ──────────────────────────────────────────────────────────

  @Test
  @DisplayName("a new English version is in force at once, with its hash and its publisher")
  void publish() throws Exception {
    var admin = staffToken(ADMIN);

    var published =
        body(
            publish(admin, "terms", "1.1", "en", "Refunds now within 3 working days.")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value("1.1"))
                .andExpect(jsonPath("$.contentHash").value(matchesPattern("[0-9a-f]{64}")))
                .andExpect(jsonPath("$.pdfUrl").exists()));

    perform(get("/v1/legal-documents/terms/latest"))
        .andExpect(jsonPath("$.id").value(published.get("id").asText()))
        .andExpect(
            jsonPath("$.sections[0].blocks[0].text").value("Refunds now within 3 working days."));
    assertThat(
            jdbc.sql(
                    """
                    SELECT a.email FROM consent.legal_document d
                      JOIN identity.user_account a ON a.id = d.published_by
                     WHERE d.id = ?::uuid
                    """)
                .param(published.get("id").asText())
                .query(String.class)
                .single())
        .isEqualTo(ADMIN);
  }

  @Test
  @DisplayName("a translation that is behind is not shown: Hindi readers get the new English text")
  void translationBehind() throws Exception {
    var admin = staffToken(ADMIN);
    expectCreated(publish(admin, "terms", "1.1", "en", "New English text."));

    perform(get("/v1/legal-documents/terms/latest").param("language", "hi"))
        .andExpect(jsonPath("$.version").value("1.1"))
        .andExpect(jsonPath("$.languageCode").value("en"))
        .andExpect(jsonPath("$.requestedLanguageCode").value("hi"));

    expectCreated(publish(admin, "terms", "1.1", "hi", "नया हिंदी पाठ।"));

    perform(get("/v1/legal-documents/terms/latest").param("language", "hi"))
        .andExpect(jsonPath("$.version").value("1.1"))
        .andExpect(jsonPath("$.languageCode").value("hi"))
        .andExpect(jsonPath("$.sections[0].blocks[0].text").value("नया हिंदी पाठ।"));
  }

  @Test
  @DisplayName("accepting the outdated Hindi translation asks the app to show the current text")
  void outdatedTranslationNotAccepted() throws Exception {
    expectCreated(publish(staffToken(ADMIN), "terms", "1.1", "en", "New English text."));
    var token = signInConsumer("9876543210").get("accessToken").asText();
    var request = selfRequest(adultDob(), "751001", null);
    consents(request).put("termsDocumentId", TERMS_HI_1_0);

    post("/v1/enrollment/self", token, request)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("HRCNS002"));
  }

  @Test
  @DisplayName("versions only go forward, compared as numbers (1.10 is after 1.9)")
  void versionOrder() throws Exception {
    var admin = staffToken(ADMIN);

    publish(admin, "privacy", "1.0", "en", "Again.")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("HRCNS005"));
    publish(admin, "privacy", "0.9", "en", "Older.")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("HRCNS006"));

    expectCreated(publish(admin, "privacy", "1.9", "en", "Nine."));
    clock.advance(java.time.Duration.ofSeconds(1));
    expectCreated(publish(admin, "privacy", "1.10", "en", "Ten."));
    publish(admin, "privacy", "1.2", "en", "Two.")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("HRCNS006"))
        .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("1.10")));

    perform(get("/v1/legal-documents/privacy/latest"))
        .andExpect(jsonPath("$.version").value("1.10"));
  }

  @Test
  @DisplayName("a translation must be of the current English version")
  void translationOfCurrentOnly() throws Exception {
    var admin = staffToken(ADMIN);

    publish(admin, "terms", "1.1", "or", "ଓଡ଼ିଆ।")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("HRCNS007"));
    publish(admin, "terms", "1.0", "or", "ଓଡ଼ିଆ।")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("HRCNS005"));
  }

  @Test
  @DisplayName("admins see every version and language, newest first")
  void versions() throws Exception {
    var admin = staffToken(ADMIN);
    expectCreated(publish(admin, "terms", "1.1", "en", "New."));

    var versions = body(expectOk(getAs(ADMIN_API + "?type=terms", admin)));

    assertThat(versions.get(0).get("version").asText()).isEqualTo("1.1");
    assertThat(versions).hasSize(4);
  }

  // ── Consent wording (1.12): the same rule ──────────────────────────────

  @Test
  @DisplayName("consent wording: an outdated translation is neither shown nor accepted")
  void consentTranslationBehind() throws Exception {
    insertConsentText(
        MARKETING_HI_1_0, "1.0", "hi", "स्वास्थ्य सुझाव और ऑफ़र", "2026-02-01T00:00:00Z");
    var token = signInConsumer("9876543210").get("accessToken").asText();

    assertThat(marketingOption(token, "hi").get("textId").asText()).isEqualTo(MARKETING_HI_1_0);

    insertConsentText(
        "d1000000-0000-4000-8000-00000000a002",
        "1.1",
        "en",
        "Health tips and offers by SMS and app",
        "2026-03-01T00:00:00Z");

    var shown = marketingOption(token, "hi");
    assertThat(shown.get("textId").asText()).isEqualTo("d1000000-0000-4000-8000-00000000a002");
    assertThat(shown.get("languageCode").asText()).isEqualTo("en");

    var request = selfRequest(adultDob(), "751001", null);
    var texts = new java.util.ArrayList<>(SignUpRequests.OPTION_TEXTS_EN);
    texts.set(5, MARKETING_HI_1_0);
    consents(request).put("optionTextIds", texts);
    post("/v1/enrollment/self", token, request)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.errorCode").value("HRCNS003"));
  }

  private void insertConsentText(
      String id, String version, String language, String title, String publishedAt) {
    jdbc.sql(
            """
            INSERT INTO consent.consent_type_text
                   (id, consent_type, version, language_code, title, explanation, published_at,
                    content_hash)
            VALUES (?::uuid, 'marketing', ?, ?, ?, 'Optional', ?::timestamptz, '')
            """)
        .params(id, version, language, title, publishedAt)
        .update();
  }

  private com.fasterxml.jackson.databind.JsonNode marketingOption(String token, String language)
      throws Exception {
    var step = body(expectOk(getAs("/v1/enrollment/consents?language=" + language, token)));
    for (var option : step.get("options")) {
      if ("MARKETING".equals(option.get("kind").asText())) {
        return option;
      }
    }
    throw new AssertionError("no MARKETING option");
  }

  // ── Checks ──────────────────────────────────────────────────────────────

  @Test
  @DisplayName("only staff allowed to publish may: not ops, not patients, not anonymous")
  void permission() throws Exception {
    publish(staffToken(OPS), "terms", "1.1", "en", "No.").andExpect(status().isForbidden());
    var patient = signInConsumer("9437000001").get("accessToken").asText();
    publish(patient, "terms", "1.1", "en", "No.").andExpect(status().isForbidden());
    post(ADMIN_API, request("terms", "1.1", "en", "No.")).andExpect(status().isUnauthorized());
    getAs(ADMIN_API + "?type=terms", staffToken(OPS)).andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("malformed texts are refused: unsafe links, repeated sections, unknown language")
  void validation() throws Exception {
    var admin = staffToken(ADMIN);

    var unsafeLink = request("terms", "1.1", "en", "Text.");
    sections(unsafeLink)
        .add(
            Map.of(
                "id",
                "more",
                "heading",
                "More",
                "blocks",
                List.of(Map.of("type", "link", "text", "Click", "href", "javascript:alert(1)"))));
    post(ADMIN_API, admin, unsafeLink).andExpect(status().isBadRequest());

    var repeated = request("terms", "1.1", "en", "Text.");
    sections(repeated).add(sections(repeated).getFirst());
    post(ADMIN_API, admin, repeated)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errorCode").value("HRGEN001"));

    publish(admin, "terms", "1.1", "ta", "Text.").andExpect(status().isBadRequest());
    publish(admin, "terms", "v2", "en", "Text.").andExpect(status().isBadRequest());
    publish(admin, "cookies", "1.1", "en", "Text.").andExpect(status().isBadRequest());

    perform(get("/v1/legal-documents/terms/latest")).andExpect(jsonPath("$.version").value("1.0"));
  }

  // ── Helpers ─────────────────────────────────────────────────────────────

  private ResultActions publish(
      String token, String type, String version, String language, String text) {
    return post(ADMIN_API, token, request(type, version, language, text));
  }

  private static Map<String, Object> request(
      String type, String version, String language, String text) {
    var section = new HashMap<String, Object>();
    section.put("id", "changes");
    section.put("heading", "What changed");
    section.put("blocks", List.of(Map.of("type", "paragraph", "text", text)));
    var request = new HashMap<String, Object>();
    request.put("type", type);
    request.put("version", version);
    request.put("languageCode", language);
    request.put("title", "Terms of Use");
    request.put("sections", new java.util.ArrayList<>(List.of(section)));
    return request;
  }

  @SuppressWarnings("unchecked")
  private static List<Object> sections(Map<String, Object> request) {
    return (List<Object>) request.get("sections");
  }

  private static ResultActions expectCreated(ResultActions result) throws Exception {
    return result.andExpect(status().isCreated());
  }
}
