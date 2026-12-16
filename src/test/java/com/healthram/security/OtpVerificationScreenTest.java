/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.security.KeyPairGenerator;
import java.security.spec.ECGenParameterSpec;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

import com.fasterxml.jackson.databind.JsonNode;
import com.healthram.support.SecurityIntegrationTest;

/**
 * Screens 1.3 (verify OTP) and 1.4 (wrong OTP), BR-ENR-003, BR-GAP-036: the countdowns, the
 * attempts left, the 15-minute pause, and "Keep me signed in on this phone".
 */
class OtpVerificationScreenTest extends SecurityIntegrationTest {

  private static final String SEND = "/v1/auth/otp";
  private static final String VERIFY = "/v1/auth/otp/verify";
  private static final String REFRESH = "/v1/auth/token/refresh";
  private static final String SUNITA = "9437000001";

  // ── 1.3 Verify OTP ──────────────────────────────────────────────────────

  @Test
  @DisplayName("the app counts down from seconds given by the server, not from its own clock")
  void countdowns() throws Exception {
    var sent = body(expectOk(post(SEND, Map.of("mobileNumber", SUNITA))));

    assertThat(sent.get("expiresInSeconds").asLong()).isEqualTo(300);
    assertThat(sent.get("resendAfterSeconds").asLong()).isEqualTo(30);
    assertThat(sent.get("expiresAt").asText()).isNotBlank();
  }

  @Test
  @DisplayName("Resend too early: the seconds to wait are in the body as well as Retry-After")
  void resendTooEarly() throws Exception {
    clock.set(clock.instant().truncatedTo(java.time.temporal.ChronoUnit.SECONDS).plusSeconds(1));
    requestOtp(SUNITA);
    clock.advance(Duration.ofSeconds(6));

    post(SEND, Map.of("mobileNumber", SUNITA))
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH008"))
        .andExpect(jsonPath("$.retryAfterSeconds").value(24))
        .andExpect(header().string(HttpHeaders.RETRY_AFTER, "24"));
  }

  @Test
  @DisplayName("ticked (the default): the phone is remembered and the session lasts")
  void keepSignedIn() throws Exception {
    var tokens = verify(requestOtp(SUNITA), null);

    assertThat(tokens.get("refreshExpiresIn").asLong())
        .isGreaterThan(Duration.ofDays(1).toSeconds());
    enablePin(tokens).andExpect(status().isCreated());
  }

  @Test
  @DisplayName("unticked: a short session, and PIN or fingerprint cannot be set up on the phone")
  void notKeptSignedIn() throws Exception {
    var tokens = verify(requestOtp(SUNITA), false);

    assertThat(tokens.get("refreshExpiresIn").asLong()).isLessThanOrEqualTo(3600);
    enablePin(tokens).andExpect(status().isBadRequest());

    clock.advance(Duration.ofMinutes(61));
    post(REFRESH, Map.of("refreshToken", tokens.get("refreshToken").asText()))
        .andExpect(status().isUnauthorized());
  }

  // ── 1.4 Wrong OTP ───────────────────────────────────────────────────────

  @Test
  @DisplayName(
      "a wrong OTP: \"The OTP does not match. You have 2 attempts left.\", as a number too")
  void attemptsLeft() throws Exception {
    var otp = requestOtp(SUNITA);

    wrong(otp)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH001"))
        .andExpect(jsonPath("$.attemptsLeft").value(2))
        .andExpect(jsonPath("$.detail").value("The OTP does not match. You have 2 attempts left."));
    wrong(otp)
        .andExpect(jsonPath("$.attemptsLeft").value(1))
        .andExpect(jsonPath("$.detail").value("The OTP does not match. You have 1 attempt left."));
  }

  @Test
  @DisplayName("the third wrong OTP pauses sign-in for 15 minutes, with the time left in the body")
  void pause() throws Exception {
    clock.set(clock.instant().truncatedTo(java.time.temporal.ChronoUnit.SECONDS).plusSeconds(1));
    var otp = requestOtp(SUNITA);
    wrong(otp);
    wrong(otp);

    wrong(otp)
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH007"))
        .andExpect(jsonPath("$.retryAfterSeconds").value(900))
        .andExpect(
            jsonPath("$.detail")
                .value(
                    "Too many wrong attempts. Sign-in is paused for 15 minutes to protect your"
                        + " account."));

    clock.advance(Duration.ofMinutes(5));
    clearOtpCooldowns();
    post(SEND, Map.of("mobileNumber", SUNITA))
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH007"))
        .andExpect(jsonPath("$.retryAfterSeconds").value(569));
  }

  @Test
  @DisplayName("Resend does not give 3 new attempts: the count is per number")
  void resendKeepsCount() throws Exception {
    wrong(requestOtp(SUNITA)).andExpect(jsonPath("$.attemptsLeft").value(2));
    clearOtpCooldowns();
    var second = requestOtp(SUNITA);

    wrong(second).andExpect(jsonPath("$.attemptsLeft").value(1));
    wrong(second).andExpect(status().isTooManyRequests());
  }

  @Test
  @DisplayName("the right code after a wrong one signs in and resets the count")
  void tryAgain() throws Exception {
    var otp = requestOtp(SUNITA);
    wrong(otp);

    verify(otp, null);
    clearOtpCooldowns();
    wrong(requestOtp(SUNITA)).andExpect(jsonPath("$.attemptsLeft").value(2));
  }

  // ── Helpers ─────────────────────────────────────────────────────────────

  private ResultActions wrong(String otp) {
    return post(VERIFY, Map.of("mobileNumber", SUNITA, "otp", wrongCode(otp)));
  }

  private JsonNode verify(String otp, Boolean keepSignedIn) {
    var request = new HashMap<String, Object>();
    request.put("mobileNumber", SUNITA);
    request.put("otp", otp);
    request.put("device", device("install-otp-screen"));
    if (keepSignedIn != null) {
      request.put("keepSignedIn", keepSignedIn);
    }
    return body(expectOk(post(VERIFY, request)));
  }

  private ResultActions enablePin(JsonNode tokens) throws Exception {
    var generator = KeyPairGenerator.getInstance("EC");
    generator.initialize(new ECGenParameterSpec("secp256r1"));
    var key =
        Base64.getEncoder().encodeToString(generator.generateKeyPair().getPublic().getEncoded());
    return post(
        "/v1/auth/device-sign-in",
        tokens.get("accessToken").asText(),
        Map.of("pin", "4826", "deviceKey", key));
  }
}
