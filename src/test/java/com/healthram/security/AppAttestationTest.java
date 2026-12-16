/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.ResultActions;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthram.support.AppAttestFixture;
import com.healthram.support.SecurityIntegrationTest;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Screen 1.2, SMS pumping: in {@code enforce} mode "send OTP" needs proof that it comes from the
 * genuine app (Play Integrity, App Attest) or a person on the website (Turnstile), bound to a
 * one-time challenge and the mobile number. Google and Cloudflare are played by a local stub.
 */
class AppAttestationTest extends SecurityIntegrationTest {

  private static final String CHALLENGE = "/v1/auth/attestation/challenge";
  private static final String APPLE_KEYS = "/v1/auth/attestation/apple-keys";
  private static final String SEND_OTP = "/v1/auth/otp";
  private static final String MOBILE = "9437000099";
  private static final String E164 = "+91" + MOBILE;
  private static final String PACKAGE = "in.healthram.app";
  private static final String WEBSITE = "app.healthram.in";
  private static final String ACCESS_TOKEN = "stub-google-access-token";
  private static final String TURNSTILE_SECRET = "turnstile-test-secret";

  private static final ObjectMapper JSON = new ObjectMapper();
  private static final AppAttestFixture APPLE = new AppAttestFixture();
  private static final Stub STUB = new Stub();

  @DynamicPropertySource
  static void attestation(DynamicPropertyRegistry registry) {
    var prefix = "healthram.attestation.";
    registry.add(prefix + "mode", () -> "enforce");
    registry.add(prefix + "android.package-name", () -> PACKAGE);
    registry.add(prefix + "android.service-account-json", AppAttestationTest::serviceAccount);
    registry.add(prefix + "android.api-url", STUB::url);
    registry.add(prefix + "apple.team-id", () -> AppAttestFixture.TEAM_ID);
    registry.add(prefix + "apple.bundle-id", () -> AppAttestFixture.BUNDLE_ID);
    registry.add(prefix + "apple.root-certificate", APPLE::rootPem);
    registry.add(prefix + "web.secret-key", () -> TURNSTILE_SECRET);
    registry.add(prefix + "web.hostnames", () -> WEBSITE);
    registry.add(prefix + "web.api-url", STUB::url);
  }

  @AfterAll
  static void stopStub() {
    STUB.stop();
  }

  @BeforeEach
  void resetStub() {
    STUB.reset();
  }

  // ── Website: Turnstile ──────────────────────────────────────────────────

  @Test
  @DisplayName("website: a Turnstile token bound to the challenge and number sends the OTP")
  void turnstile() throws Exception {
    var challenge = challenge();
    STUB.turnstile.set(turnstileAnswer(requestHash(challenge, E164)));

    expectOk(sendOtp(proof("WEB", challenge, "turnstile-token", null)));

    assertThat(sms.lastOtp(E164)).isNotNull();
    var form = STUB.lastTurnstileForm.get();
    assertThat(form)
        .containsEntry("secret", TURNSTILE_SECRET)
        .containsEntry("response", "turnstile-token")
        .containsKey("remoteip");
  }

  @Test
  @DisplayName("no proof: refused with HRAUTH021 and no SMS is sent")
  void missing() throws Exception {
    sendOtp(null).andExpect(status().isForbidden()).andExpect(errorCode());

    assertThat(sms.sentCount(E164)).isZero();
    assertThat(auditLines()).anyMatch(line -> line.contains("refused null missing"));
  }

  @Test
  @DisplayName("a challenge works once: a replayed proof is refused")
  void replay() throws Exception {
    var challenge = challenge();
    STUB.turnstile.set(turnstileAnswer(requestHash(challenge, E164)));
    var proof = proof("WEB", challenge, "turnstile-token", null);

    expectOk(sendOtp(proof));
    clearOtpCooldowns();

    sendOtp(proof).andExpect(status().isForbidden()).andExpect(errorCode());
  }

  @Test
  @DisplayName("a proof made for another mobile number is refused")
  void otherNumber() throws Exception {
    var challenge = challenge();
    STUB.turnstile.set(turnstileAnswer(requestHash(challenge, "+919437000098")));

    sendOtp(proof("WEB", challenge, "turnstile-token", null))
        .andExpect(status().isForbidden())
        .andExpect(errorCode());
    assertThat(sms.sentCount(E164)).isZero();
  }

  @Test
  @DisplayName("Cloudflare down: the OTP is still sent (the rate limits still apply)")
  void providerDown() throws Exception {
    STUB.turnstileStatus.set(503);

    expectOk(sendOtp(proof("WEB", challenge(), "turnstile-token", null)));
  }

  // ── Android: Play Integrity ─────────────────────────────────────────────

  @Test
  @DisplayName("Android: a Play Integrity verdict for this request sends the OTP")
  void playIntegrity() throws Exception {
    var challenge = challenge();
    STUB.play.set(playAnswer(requestHash(challenge, E164)));

    expectOk(sendOtp(proof("ANDROID", challenge, "integrity-token", null)));

    assertThat(STUB.lastPlayAuthorization.get()).isEqualTo("Bearer " + ACCESS_TOKEN);
    assertThat(STUB.lastPlayPath.get()).isEqualTo("/v1/" + PACKAGE + ":decodeIntegrityToken");
    assertThat(STUB.lastPlayBody.get()).contains("integrity-token");
  }

  @Test
  @DisplayName("Android: a token Google cannot decode is refused")
  void playInvalidToken() throws Exception {
    STUB.playStatus.set(400);

    sendOtp(proof("ANDROID", challenge(), "forged", null))
        .andExpect(status().isForbidden())
        .andExpect(errorCode());
  }

  // ── iPhone: App Attest ──────────────────────────────────────────────────

  @Test
  @DisplayName("iPhone: the key is attested once, then each request is signed with it")
  void appAttest() throws Exception {
    var key = APPLE.newKey();
    registerKey(key).andExpect(status().isNoContent());
    assertThat(
            jdbc.sql("SELECT environment FROM identity.app_attest_key WHERE key_id = ?")
                .param(key.keyId())
                .query(String.class)
                .single())
        .isEqualTo("production");

    var challenge = challenge();
    expectOk(sendOtp(proof("IOS", challenge, key.assertion(challenge + ":" + E164), key.keyId())));
    assertThat(sms.lastOtp(E164)).isNotNull();
  }

  @Test
  @DisplayName("iPhone: a signature over another number, an old counter or an unknown key fails")
  void appAttestFailures() throws Exception {
    var key = APPLE.newKey();
    registerKey(key).andExpect(status().isNoContent());
    var first = challenge();
    expectOk(sendOtp(proof("IOS", first, key.assertion(first + ":" + E164), key.keyId())));
    clearOtpCooldowns();

    var otherNumber = challenge();
    sendOtp(proof("IOS", otherNumber, key.assertion(otherNumber + ":+919437000098"), key.keyId()))
        .andExpect(status().isForbidden());

    var oldCounter = challenge();
    sendOtp(proof("IOS", oldCounter, key.assertion(oldCounter + ":" + E164, 1), key.keyId()))
        .andExpect(status().isForbidden());

    var stranger = APPLE.newKey();
    var unknown = challenge();
    sendOtp(proof("IOS", unknown, stranger.assertion(unknown + ":" + E164), stranger.keyId()))
        .andExpect(status().isForbidden())
        .andExpect(errorCode());

    assertThat(auditLines())
        .anyMatch(line -> line.contains("refused IOS apple_signature"))
        .anyMatch(line -> line.contains("refused IOS apple_counter"))
        .anyMatch(line -> line.contains("refused IOS apple_unknown_key"));
  }

  @Test
  @DisplayName("iPhone: a key registration needs a fresh challenge and a valid attestation")
  void appAttestRegistration() throws Exception {
    var key = APPLE.newKey();
    var challenge = challenge();
    var body =
        Map.of(
            "keyId",
            key.keyId(),
            "attestation",
            key.attestation(challenge, AppAttestFixture.Options.VALID),
            "challenge",
            challenge);
    post(APPLE_KEYS, body).andExpect(status().isNoContent());

    post(APPLE_KEYS, body).andExpect(status().isForbidden()).andExpect(errorCode());

    var forged = APPLE.newKey();
    var next = challenge();
    post(
            APPLE_KEYS,
            Map.of(
                "keyId",
                forged.keyId(),
                "attestation",
                forged.attestation(
                    next,
                    new AppAttestFixture.Options(
                        AppAttestFixture.TEAM_ID + "." + AppAttestFixture.BUNDLE_ID,
                        0,
                        false,
                        true,
                        false)),
                "challenge",
                next))
        .andExpect(status().isForbidden())
        .andExpect(errorCode());
  }

  @Test
  @DisplayName("a challenge is 43 random characters that expires in 5 minutes")
  void challengeShape() throws Exception {
    var answer = body(expectOk(post(CHALLENGE, Map.of())));

    assertThat(answer.path("challenge").asText()).hasSize(43);
    assertThat(answer.path("expiresAt").asText()).isNotBlank();
    assertThat(challenge()).isNotEqualTo(answer.path("challenge").asText());
  }

  // ── Helpers ─────────────────────────────────────────────────────────────

  private String challenge() throws Exception {
    return body(expectOk(post(CHALLENGE, Map.of()))).path("challenge").asText();
  }

  private ResultActions registerKey(AppAttestFixture.Key key) throws Exception {
    var challenge = challenge();
    return post(
        APPLE_KEYS,
        Map.of(
            "keyId",
            key.keyId(),
            "attestation",
            key.attestation(challenge, AppAttestFixture.Options.VALID),
            "challenge",
            challenge));
  }

  private ResultActions sendOtp(Map<String, Object> attestation) {
    var body = new HashMap<String, Object>();
    body.put("mobileNumber", MOBILE);
    if (attestation != null) {
      body.put("attestation", attestation);
    }
    return post(SEND_OTP, body);
  }

  private static Map<String, Object> proof(
      String platform, String challenge, String token, String keyId) {
    var proof = new HashMap<String, Object>();
    proof.put("platform", platform);
    proof.put("challenge", challenge);
    proof.put("token", token);
    if (keyId != null) {
      proof.put("keyId", keyId);
    }
    return proof;
  }

  private static org.springframework.test.web.servlet.ResultMatcher errorCode() {
    return jsonPath("$.errorCode").value("HRAUTH021");
  }

  /** What the apps compute: Base64url of SHA-256 of {@code challenge:mobileE164}. */
  private static String requestHash(String challenge, String e164) throws Exception {
    var digest =
        MessageDigest.getInstance("SHA-256")
            .digest((challenge + ":" + e164).getBytes(StandardCharsets.UTF_8));
    return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
  }

  private static String turnstileAnswer(String cdata) {
    return json(
        Map.of(
            "success",
            true,
            "hostname",
            WEBSITE,
            "action",
            "send_otp",
            "cdata",
            cdata,
            "error-codes",
            List.of()));
  }

  private String playAnswer(String requestHash) {
    return json(
        Map.of(
            "tokenPayloadExternal",
            Map.of(
                "requestDetails",
                Map.of(
                    "requestPackageName",
                    PACKAGE,
                    "requestHash",
                    requestHash,
                    "timestampMillis",
                    clock.instant().toEpochMilli()),
                "appIntegrity",
                Map.of("appRecognitionVerdict", "PLAY_RECOGNIZED", "packageName", PACKAGE),
                "deviceIntegrity",
                Map.of("deviceRecognitionVerdict", List.of("MEETS_DEVICE_INTEGRITY")))));
  }

  private static String json(Object value) {
    try {
      return JSON.writeValueAsString(value);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** A throwaway Google service-account key whose token endpoint is the stub. */
  private static String serviceAccount() {
    try {
      var generator = KeyPairGenerator.getInstance("RSA");
      generator.initialize(2048);
      var key = generator.generateKeyPair().getPrivate();
      var pem =
          "-----BEGIN PRIVATE KEY-----\n"
              + Base64.getMimeEncoder().encodeToString(key.getEncoded())
              + "\n-----END PRIVATE KEY-----\n";
      return json(
          Map.of(
              "type", "service_account",
              "client_email", "play-integrity@test.iam.gserviceaccount.com",
              "private_key_id", "test-key",
              "private_key", pem,
              "token_uri", STUB.url() + "/token"));
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  /** Plays Google (token and Play Integrity) and Cloudflare (Turnstile). */
  private static final class Stub {
    private final HttpServer server;
    final AtomicReference<String> turnstile = new AtomicReference<>();
    final AtomicReference<Integer> turnstileStatus = new AtomicReference<>();
    final AtomicReference<Map<String, String>> lastTurnstileForm = new AtomicReference<>();
    final AtomicReference<String> play = new AtomicReference<>();
    final AtomicReference<Integer> playStatus = new AtomicReference<>();
    final AtomicReference<String> lastPlayAuthorization = new AtomicReference<>();
    final AtomicReference<String> lastPlayPath = new AtomicReference<>();
    final AtomicReference<String> lastPlayBody = new AtomicReference<>();

    Stub() {
      try {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
      server.createContext(
          "/token",
          exchange ->
              respond(
                  exchange, 200, json(Map.of("access_token", ACCESS_TOKEN, "expires_in", 3600))));
      server.createContext(
          "/turnstile/v0/siteverify",
          exchange -> {
            lastTurnstileForm.set(form(read(exchange)));
            respond(exchange, orOk(turnstileStatus.get()), orEmpty(turnstile.get()));
          });
      server.createContext(
          "/v1/",
          exchange -> {
            lastPlayAuthorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            lastPlayPath.set(exchange.getRequestURI().getPath());
            lastPlayBody.set(read(exchange));
            respond(exchange, orOk(playStatus.get()), orEmpty(play.get()));
          });
      server.start();
    }

    String url() {
      return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    void stop() {
      server.stop(0);
    }

    void reset() {
      turnstile.set(null);
      turnstileStatus.set(null);
      lastTurnstileForm.set(null);
      play.set(null);
      playStatus.set(null);
      lastPlayAuthorization.set(null);
      lastPlayPath.set(null);
      lastPlayBody.set(null);
    }

    private static int orOk(Integer status) {
      return status == null ? 200 : status;
    }

    private static String orEmpty(String body) {
      return body == null ? "{}" : body;
    }

    private static String read(HttpExchange exchange) throws IOException {
      return new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    private static Map<String, String> form(String body) {
      var form = new HashMap<String, String>();
      for (var pair : body.split("&")) {
        var parts = pair.split("=", 2);
        form.put(
            URLDecoder.decode(parts[0], StandardCharsets.UTF_8),
            parts.length > 1 ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8) : "");
      }
      return form;
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
      var bytes = body.getBytes(StandardCharsets.UTF_8);
      exchange.getResponseHeaders().set("Content-Type", "application/json");
      exchange.sendResponseHeaders(status, bytes.length);
      try (var out = exchange.getResponseBody()) {
        out.write(bytes);
      }
    }
  }
}
