/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.healthram.support.SecurityIntegrationTest;

/**
 * Checks the OpenAPI document against the API conventions and exports it as the build artifact
 * {@code target/openapi/openapi.json}: the spec that API consumers, client generators and the docs
 * portal use, since production does not serve {@code /v3/api-docs}.
 */
class OpenApiContractTest extends SecurityIntegrationTest {

  /** Where the build publishes the spec. */
  private static final Path SPEC_FILE = Path.of("target", "openapi", "openapi.json");

  /**
   * Operations callable without a token. Keep in step with {@code SecurityConfig.PUBLIC_ENDPOINTS}:
   * a change here is a change to the attack surface and needs a security review.
   */
  private static final Set<String> PUBLIC_OPERATIONS =
      Set.of(
          "sendSignInOtp",
          "verifySignInOtp",
          "staffLogin",
          "verifyStaffMfa",
          "refreshToken",
          "getJwks",
          "getAppConfig",
          "getAttestationChallenge",
          "registerAppAttestKey",
          "getDeviceSignInPolicy",
          "getDeviceSignInChallenge",
          "verifyDeviceSignIn",
          "acceptStaffInvitation",
          "getLatestLegalDocument",
          "getLegalDocumentPdf",
          "listLanguages");

  private static final Set<String> HTTP_METHODS =
      Set.of("get", "put", "post", "delete", "patch", "head", "options", "trace");

  @Test
  @DisplayName("the spec is OpenAPI 3.1 with a relative server URL, and is exported")
  void exportsSpec() throws IOException {
    var json = fetchSpecJson();
    Files.createDirectories(SPEC_FILE.getParent());
    Files.writeString(SPEC_FILE, json, StandardCharsets.UTF_8);

    var spec = objectMapper.readTree(json);
    assertThat(spec.path("openapi").asText()).startsWith("3.1.");
    assertThat(spec.path("info").path("title").asText()).isEqualTo("HealthRam API");
    assertThat(spec.path("servers").get(0).path("url").asText()).isEqualTo("/healthram/api");
    assertThat(spec.path("paths").has("/error")).as("/error is not part of the API").isFalse();
  }

  @Test
  @DisplayName("every operation has a unique, explicit operationId, a summary and a tag")
  void operationIds() {
    var seen = new HashSet<String>();
    for (var op : operations()) {
      var id = op.node().path("operationId").asText();
      assertThat(id)
          .as("operationId of %s (set it in @Operation; client SDK method names depend on it)", op)
          .matches("^[a-z][A-Za-z0-9]+$");
      assertThat(seen.add(id)).as("duplicate operationId %s", id).isTrue();
      assertThat(op.node().path("summary").asText()).as("summary of %s", op).isNotBlank();
      assertThat(op.node().path("tags")).as("tags of %s", op).isNotEmpty();
    }
  }

  @Test
  @DisplayName("only the reviewed public operations are documented without a bearer token")
  void security() {
    var publicOps = new HashSet<String>();
    for (var op : operations()) {
      var security = op.node().path("security");
      if (security.isEmpty()) {
        publicOps.add(op.node().path("operationId").asText());
      } else {
        assertThat(security.get(0).has(OpenApiConfig.BEARER_AUTH))
            .as("security of %s", op)
            .isTrue();
      }
    }
    assertThat(publicOps).containsExactlyInAnyOrderElementsOf(PUBLIC_OPERATIONS);
  }

  @Test
  @DisplayName("every operation documents its errors as problem details")
  void errorResponses() {
    var spec = spec();
    assertThat(spec.at("/components/schemas/Problem/properties/errorCode").isMissingNode())
        .isFalse();

    for (var op : operations()) {
      var responses = op.node().path("responses");
      assertThat(responses.has("500")).as("500 of %s", op).isTrue();
      if (!op.node().path("security").isEmpty()) {
        assertThat(responses.has("401")).as("401 of %s", op).isTrue();
        assertThat(responses.has("403")).as("403 of %s", op).isTrue();
      }
      if (op.node().has("requestBody")) {
        assertThat(responses.has("400")).as("400 of %s", op).isTrue();
      }
      responses
          .properties()
          .forEach(
              response -> {
                if (!response.getKey().matches("[45]\\d\\d")) {
                  return;
                }
                var content = response.getValue().path("content");
                assertThat(content.has(OpenApiConfig.PROBLEM_JSON))
                    .as("%s %s is problem+json", response.getKey(), op)
                    .isTrue();
                assertThat(
                        content
                            .path(OpenApiConfig.PROBLEM_JSON)
                            .path("schema")
                            .path("$ref")
                            .asText())
                    .isEqualTo("#/components/schemas/Problem");
                if (response.getKey().equals("429")) {
                  assertThat(response.getValue().path("headers").has("Retry-After"))
                      .as("429 of %s has Retry-After", op)
                      .isTrue();
                }
              });
    }
  }

  @Test
  @DisplayName("endpoint-specific errors from @ApiErrors are listed with their codes")
  void declaredErrors() {
    var verify = operation("verifySignInOtp");
    var unauthorized = verify.at("/responses/401");
    assertThat(unauthorized.path("description").asText()).contains("HRAUTH001", "HRAUTH002");
    assertThat(unauthorized.at("/content/application~1problem+json/examples").has("INVALID_OTP"))
        .isTrue();
    assertThat(verify.at("/responses/429/description").asText()).contains("HRGEN006", "HRAUTH007");
  }

  // ── Helpers ───────────────────────────────────────────────────────────

  private record Op(String method, String path, JsonNode node) {
    @Override
    public String toString() {
      return method.toUpperCase() + " " + path;
    }
  }

  private String fetchSpecJson() {
    try {
      return perform(get("/v3/api-docs"))
          .andExpect(status().isOk())
          .andReturn()
          .getResponse()
          .getContentAsString(StandardCharsets.UTF_8);
    } catch (Exception e) {
      throw new AssertionError("Cannot fetch /v3/api-docs", e);
    }
  }

  private JsonNode spec() {
    try {
      return objectMapper.readTree(fetchSpecJson());
    } catch (IOException e) {
      throw new AssertionError(e);
    }
  }

  private List<Op> operations() {
    var ops = new ArrayList<Op>();
    for (Map.Entry<String, JsonNode> path : spec().path("paths").properties()) {
      for (Map.Entry<String, JsonNode> method : path.getValue().properties()) {
        if (HTTP_METHODS.contains(method.getKey())) {
          ops.add(new Op(method.getKey(), path.getKey(), method.getValue()));
        }
      }
    }
    assertThat(ops).as("documented operations").isNotEmpty();
    return ops;
  }

  private JsonNode operation(String operationId) {
    return operations().stream()
        .filter(op -> op.node().path("operationId").asText().equals(operationId))
        .findFirst()
        .orElseThrow(() -> new AssertionError("No operation " + operationId))
        .node();
  }
}
