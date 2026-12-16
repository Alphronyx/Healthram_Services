/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.healthram.domain.auth.dto.request.StaffLoginRequest;
import com.healthram.domain.auth.dto.request.VerifyOtpRequest;
import com.healthram.support.SecurityIntegrationTest;

/** Response headers, CORS, actuator access, error bodies and audit logging. */
class HttpHardeningTest extends SecurityIntegrationTest {

  private static final String MOBILE = "9876543210";

  @Test
  @DisplayName("every response carries the security headers")
  void securityHeaders() throws Exception {
    perform(get("/.well-known/jwks.json"))
        .andExpect(status().isOk())
        .andExpect(
            header()
                .string("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'"))
        .andExpect(header().string("X-Content-Type-Options", "nosniff"))
        .andExpect(header().string("X-Frame-Options", "DENY"))
        .andExpect(header().string("Referrer-Policy", "no-referrer"));

    post("/v1/auth/otp", Map.of("mobileNumber", MOBILE))
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")));
  }

  @Test
  @DisplayName("HSTS is sent on HTTPS only")
  void hsts() throws Exception {
    perform(get("/.well-known/jwks.json").secure(true))
        .andExpect(header().string("Strict-Transport-Security", containsString("max-age=31536000")))
        .andExpect(
            header().string("Strict-Transport-Security", containsString("includeSubDomains")));
    perform(get("/.well-known/jwks.json"))
        .andExpect(header().doesNotExist("Strict-Transport-Security"));
  }

  @Test
  @DisplayName("CORS: the configured origin passes, without credentials; others are refused")
  void cors() throws Exception {
    perform(
            options("/v1/auth/otp")
                .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Content-Type"))
        .andExpect(status().isOk())
        .andExpect(
            header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000"))
        .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));

    perform(
            options("/v1/auth/otp")
                .header(HttpHeaders.ORIGIN, "https://evil.example")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
        .andExpect(status().isForbidden())
        .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
  }

  @Test
  @DisplayName("actuator: health and info are public; everything else needs ADMIN")
  void actuator() throws Exception {
    perform(get("/actuator/health")).andExpect(status().isOk());
    perform(get("/actuator/info")).andExpect(status().isOk());
    perform(get("/actuator/prometheus")).andExpect(status().isUnauthorized());
    perform(get("/actuator/env")).andExpect(status().isUnauthorized());

    var patient = signInConsumer(MOBILE).get("accessToken").asText();
    perform(get("/actuator/prometheus").header(HttpHeaders.AUTHORIZATION, "Bearer " + patient))
        .andExpect(status().isForbidden());

    // Sanjay Mishra, the sample administrator
    var admin = signInStaff("sanjay.mishra@healthram.in").get("accessToken").asText();
    perform(get("/actuator/prometheus").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin))
        .andExpect(status().isOk());
  }

  @Test
  @DisplayName("health shows no component details to anonymous callers")
  void healthHidesDetails() throws Exception {
    perform(get("/actuator/health"))
        .andExpect(jsonPath("$.status").exists())
        .andExpect(jsonPath("$.components").doesNotExist());
  }

  @Test
  @DisplayName("malformed JSON gives a clean 400 without internals")
  void malformedJson() throws Exception {
    var response =
        perform(
                MockMvcRequestBuilders.post("/v1/auth/otp")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"mobileNumber\": "))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errorCode").value("HRGEN004"))
            .andReturn()
            .getResponse()
            .getContentAsString();
    assertThat(response)
        .doesNotContain("Exception")
        .doesNotContain("jackson")
        .doesNotContain("at com.");
  }

  @Test
  @DisplayName(
      "an unknown route gives 401 to anonymous callers and 404 to signed-in users, no stack trace")
  void unknownRoute() throws Exception {
    perform(get("/v1/does-not-exist")).andExpect(status().isUnauthorized());

    var patient = signInConsumer(MOBILE).get("accessToken").asText();
    var response =
        perform(get("/v1/does-not-exist").header(HttpHeaders.AUTHORIZATION, "Bearer " + patient))
            .andExpect(status().isNotFound())
            .andReturn()
            .getResponse()
            .getContentAsString();
    assertThat(response).doesNotContain("Exception").doesNotContain("trace\":\"");
  }

  @Test
  @DisplayName("the audit log records sign-in events with masked numbers and no secrets")
  void auditLog() throws Exception {
    var otp = requestOtp(MOBILE);
    post("/v1/auth/otp/verify", Map.of("mobileNumber", MOBILE, "otp", wrongCode(otp)));
    post("/v1/auth/otp/verify", Map.of("mobileNumber", MOBILE, "otp", otp));
    post(
        "/v1/auth/staff/login",
        Map.of("email", "laxmi@jagannathmedical.in", "password", "Tr0ub4dor&3-guess"));

    var lines = String.join("\n", auditLines());
    assertThat(lines)
        .contains("OTP_SENT")
        .contains("OTP_FAILED")
        .contains("ACCOUNT_REGISTERED")
        .contains("LOGIN_SUCCEEDED")
        .contains("LOGIN_FAILED")
        .contains("+91******3210")
        .doesNotContain(MOBILE)
        .doesNotContain("laxmi@jagannathmedical.in")
        .doesNotContain("Tr0ub4dor&3-guess")
        .doesNotContain("otp=" + otp);
  }

  @Test
  @DisplayName("request DTOs never print secrets in logs")
  void dtoToStringIsMasked() {
    assertThat(new VerifyOtpRequest(MOBILE, "123456", "en", null, null).toString())
        .doesNotContain(MOBILE)
        .doesNotContain("123456");
    assertThat(new StaffLoginRequest("a@b.test", "secret password").toString())
        .doesNotContain("a@b.test")
        .doesNotContain("secret password");
  }
}
