/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.healthram.support.SecurityIntegrationTest;

/**
 * PIN, fingerprint and face sign-in (screen 1.3 "Keep me signed in on this phone"). The test plays
 * the phone: it holds EC P-256 key pairs, as Android Keystore and the iOS Secure Enclave do, and
 * signs the server's challenges.
 */
class DeviceSignInTest extends SecurityIntegrationTest {

  private static final String BASE = "/v1/auth/device-sign-in";
  private static final String SUNITA = "9437000001";
  private static final String PIN = "4826";

  /** A phone: its installation id and the keys in its secure hardware. */
  private record Phone(String installationId, KeyPair pinKey, KeyPair biometricKey) {

    static Phone of(String installationId) {
      return new Phone(installationId, newKeyPair(), newKeyPair());
    }

    String pinKeyBase64() {
      return Base64.getEncoder().encodeToString(pinKey.getPublic().getEncoded());
    }

    /** The iOS export format: the 65-byte uncompressed point, not SubjectPublicKeyInfo. */
    String biometricKeyRawBase64() {
      var spki = biometricKey.getPublic().getEncoded();
      return Base64.getEncoder()
          .encodeToString(Arrays.copyOfRange(spki, spki.length - 65, spki.length));
    }
  }

  private static KeyPair newKeyPair() {
    try {
      var generator = KeyPairGenerator.getInstance("EC");
      generator.initialize(new ECGenParameterSpec("secp256r1"));
      return generator.generateKeyPair();
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }

  private static String sign(KeyPair keyPair, String text) {
    try {
      var signer = Signature.getInstance("SHA256withECDSA");
      signer.initSign(keyPair.getPrivate());
      signer.update(text.getBytes(StandardCharsets.UTF_8));
      return Base64.getEncoder().encodeToString(signer.sign());
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException(e);
    }
  }

  // ── Steps, as the app performs them ──────────────────────────────────

  /** OTP sign-in on the phone; the helper uses installation id {@code install-<mobile>}. */
  private String otpSignIn(String mobile) throws Exception {
    clearOtpCooldowns();
    return signInConsumer(mobile).get("accessToken").asText();
  }

  private String enable(String accessToken, Phone phone, boolean biometric) throws Exception {
    var request = new HashMap<String, Object>();
    request.put("pin", PIN);
    request.put("deviceKey", phone.pinKeyBase64());
    if (biometric) {
      request.put("biometricKey", phone.biometricKeyRawBase64());
    }
    var response = post(BASE, accessToken, request).andExpect(status().isCreated());
    return body(response).get("deviceSignInId").asText();
  }

  private JsonNode challenge(String deviceSignInId) throws Exception {
    return body(expectOk(post(BASE + "/challenge", Map.of("deviceSignInId", deviceSignInId))));
  }

  private org.springframework.test.web.servlet.ResultActions verifyPin(
      String deviceSignInId, Phone phone, KeyPair signingKey, String pin) throws Exception {
    var challenge = challenge(deviceSignInId);
    var request = new HashMap<String, Object>();
    request.put("deviceSignInId", deviceSignInId);
    request.put("challengeId", challenge.get("challengeId").asText());
    request.put("method", "PIN");
    request.put("pin", pin);
    request.put("signature", sign(signingKey, challenge.get("challenge").asText()));
    request.put("device", device(phone.installationId()));
    return post(BASE + "/verify", request);
  }

  private org.springframework.test.web.servlet.ResultActions verifyBiometric(
      String deviceSignInId, Phone phone) throws Exception {
    var challenge = challenge(deviceSignInId);
    return post(
        BASE + "/verify",
        Map.of(
            "deviceSignInId", deviceSignInId,
            "challengeId", challenge.get("challengeId").asText(),
            "method", "BIOMETRIC",
            "signature", sign(phone.biometricKey(), challenge.get("challenge").asText()),
            "device", device(phone.installationId())));
  }

  // ── Tests ─────────────────────────────────────────────────────────────

  @Test
  @DisplayName("PIN sign-in: OTP once, then PIN + the phone's signature give a new session")
  void pinSignIn() throws Exception {
    var phone = Phone.of("install-" + SUNITA);
    var otpToken = otpSignIn(SUNITA);
    var id = enable(otpToken, phone, false);

    var tokens = body(expectOk(verifyPin(id, phone, phone.pinKey(), PIN)));

    assertThat(tokens.get("nextStep").asText()).isEqualTo("HOME");
    assertThat(jwtClaims(tokens.get("accessToken").asText()).get("amr").toString())
        .contains("pin", "hwk");
    expectOk(getAs("/v1/me", tokens.get("accessToken").asText()));
    // The phone that holds the key is now a trusted device.
    assertThat(
            jdbc.sql(
                    "select d.trusted from identity.device d join identity.device_sign_in s"
                        + " on s.device_id = d.id where s.id = :id::uuid")
                .param("id", id)
                .query(Boolean.class)
                .single())
        .isTrue();
  }

  @Test
  @DisplayName("fingerprint/face sign-in: the biometric key's signature alone, no PIN")
  void biometricSignIn() throws Exception {
    var phone = Phone.of("install-" + SUNITA);
    var id = enable(otpSignIn(SUNITA), phone, true);

    var tokens = body(expectOk(verifyBiometric(id, phone)));

    assertThat(jwtClaims(tokens.get("accessToken").asText()).get("amr").toString())
        .contains("user", "hwk");
  }

  @Test
  @DisplayName("fingerprint sign-in that was never turned on is refused without counting")
  void biometricNotEnabled() throws Exception {
    var phone = Phone.of("install-" + SUNITA);
    var id = enable(otpSignIn(SUNITA), phone, false);

    verifyBiometric(id, phone)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH017"));
  }

  @Test
  @DisplayName("wrong PINs are counted; the 5th turns PIN sign-in off and an OTP is needed")
  void wrongPinLocks() throws Exception {
    var phone = Phone.of("install-" + SUNITA);
    var id = enable(otpSignIn(SUNITA), phone, false);

    for (var left = 4; left >= 1; left--) {
      verifyPin(id, phone, phone.pinKey(), "9157")
          .andExpect(status().isUnauthorized())
          .andExpect(jsonPath("$.errorCode").value("HRAUTH016"))
          .andExpect(jsonPath("$.attemptsLeft").isNumber())
          .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString(left + " ")));
    }
    verifyPin(id, phone, phone.pinKey(), "9157")
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH017"));

    post(BASE + "/challenge", Map.of("deviceSignInId", id))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH017"));
    assertThat(
            jdbc.sql("select event from identity.login_event where event like 'device_sign_in%'")
                .query(String.class)
                .list())
        .contains("device_sign_in_failed", "device_sign_in_locked");
  }

  @Test
  @DisplayName("a success clears the wrong-PIN count")
  void successResetsCount() throws Exception {
    var phone = Phone.of("install-" + SUNITA);
    var id = enable(otpSignIn(SUNITA), phone, false);

    verifyPin(id, phone, phone.pinKey(), "9157").andExpect(status().isUnauthorized());
    expectOk(verifyPin(id, phone, phone.pinKey(), PIN));

    assertThat(
            jdbc.sql("select failed_attempts from identity.device_sign_in where id = :id::uuid")
                .param("id", id)
                .query(Integer.class)
                .single())
        .isZero();
  }

  @Test
  @DisplayName("the right PIN from another phone (another key or installation) is refused")
  void otherPhone() throws Exception {
    var phone = Phone.of("install-" + SUNITA);
    var id = enable(otpSignIn(SUNITA), phone, false);

    verifyPin(id, phone, newKeyPair(), PIN)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH016"));
    verifyPin(id, Phone.of("copied-app"), phone.pinKey(), PIN)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH016"));
  }

  @Test
  @DisplayName("a challenge works once, and only for its own phone")
  void challengeIsOneTime() throws Exception {
    var phone = Phone.of("install-" + SUNITA);
    var id = enable(otpSignIn(SUNITA), phone, false);
    var challenge = challenge(id);
    var request = new HashMap<String, Object>();
    request.put("deviceSignInId", id);
    request.put("challengeId", challenge.get("challengeId").asText());
    request.put("method", "PIN");
    request.put("pin", PIN);
    request.put("signature", sign(phone.pinKey(), challenge.get("challenge").asText()));
    request.put("device", device(phone.installationId()));

    expectOk(post(BASE + "/verify", request));
    post(BASE + "/verify", request)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH020"));
  }

  @Test
  @DisplayName("an expired challenge is refused")
  void challengeExpires() throws Exception {
    var phone = Phone.of("install-" + SUNITA);
    var id = enable(otpSignIn(SUNITA), phone, false);
    var challenge = challenge(id);
    // Redis expiry runs on real time; deleting the key is what expiry does.
    redis.delete(redis.keys("auth:device:*"));

    post(
            BASE + "/verify",
            Map.of(
                "deviceSignInId",
                id,
                "challengeId",
                challenge.get("challengeId").asText(),
                "method",
                "PIN",
                "pin",
                PIN,
                "signature",
                sign(phone.pinKey(), challenge.get("challenge").asText()),
                "device",
                device(phone.installationId())))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH020"));
  }

  @Test
  @DisplayName("PINs that are easy to guess or of the wrong length are refused")
  void weakPins() throws Exception {
    var token = otpSignIn(SUNITA);
    var phone = Phone.of("install-" + SUNITA);
    for (var pin : new String[] {"1234", "1111", "9876", "1212", "48261"}) {
      post(BASE, token, Map.of("pin", pin, "deviceKey", phone.pinKeyBase64()))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.errorCode").value("HRAUTH018"));
    }
  }

  @Test
  @DisplayName("a key that is not EC P-256 is refused")
  void badKey() throws Exception {
    post(BASE, otpSignIn(SUNITA), Map.of("pin", PIN, "deviceKey", "bm90LWEta2V5"))
        .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("turning it on needs a recent OTP sign-in, not a PIN sign-in or an old session")
  void needsRecentOtp() throws Exception {
    var phone = Phone.of("install-" + SUNITA);
    var tokens = signInConsumer(SUNITA);
    clock.advance(Duration.ofMinutes(10));
    var refreshed =
        body(
            expectOk(
                post(
                    "/v1/auth/token/refresh",
                    Map.of("refreshToken", tokens.get("refreshToken").asText()))));
    clock.advance(Duration.ofMinutes(6));

    post(
            BASE,
            refreshed.get("accessToken").asText(),
            Map.of("pin", PIN, "deviceKey", phone.pinKeyBase64()))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH019"));

    var id = enable(otpSignIn(SUNITA), phone, false);
    var pinToken =
        body(expectOk(verifyPin(id, phone, phone.pinKey(), PIN))).get("accessToken").asText();
    post(BASE, pinToken, Map.of("pin", "3907", "deviceKey", phone.pinKeyBase64()))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH019"));
  }

  @Test
  @DisplayName("after 90 days the phone needs an OTP again")
  void expires() throws Exception {
    var phone = Phone.of("install-" + SUNITA);
    var id = enable(otpSignIn(SUNITA), phone, false);
    clock.advance(Duration.ofDays(91));

    post(BASE + "/challenge", Map.of("deviceSignInId", id))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH017"));
  }

  @Test
  @DisplayName("signing out, or turning it off, ends PIN sign-in on the phone")
  void signOutEnds() throws Exception {
    var phone = Phone.of("install-" + SUNITA);
    var token = otpSignIn(SUNITA);
    var id = enable(token, phone, false);

    post("/v1/auth/logout", token, null).andExpect(status().isNoContent());

    post(BASE + "/challenge", Map.of("deviceSignInId", id))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.errorCode").value("HRAUTH017"));

    var again = otpSignIn(SUNITA);
    var id2 = enable(again, phone, false);
    deleteAs(BASE, again).andExpect(status().isNoContent());
    post(BASE + "/challenge", Map.of("deviceSignInId", id2)).andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("'sign out of all other devices' ends PIN sign-in on the other phones")
  void signOutOtherDevices() throws Exception {
    var lost = Phone.of("install-" + SUNITA);
    var lostId = enable(otpSignIn(SUNITA), lost, false);

    clearOtpCooldowns();
    var otp = requestOtp(SUNITA);
    var newPhone =
        body(
            expectOk(
                post(
                    "/v1/auth/otp/verify",
                    Map.of("mobileNumber", SUNITA, "otp", otp, "device", device("new-phone")))));
    post("/v1/auth/logout-all", newPhone.get("accessToken").asText(), null)
        .andExpect(status().is2xxSuccessful());

    post(BASE + "/challenge", Map.of("deviceSignInId", lostId))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("the PIN is stored only as an Argon2id hash")
  void pinIsHashed() throws Exception {
    enable(otpSignIn(SUNITA), Phone.of("install-" + SUNITA), false);

    var hash =
        jdbc.sql("select pin_hash from identity.device_sign_in").query(String.class).single();
    assertThat(hash).startsWith("{argon2}").doesNotContain(PIN);
  }

  @Test
  @DisplayName("staff cannot turn it on; the PIN rules are public")
  void staffAndPolicy() throws Exception {
    post(
            BASE,
            staffToken("deepak.rath@healthram.in"),
            Map.of("pin", PIN, "deviceKey", Phone.of("x").pinKeyBase64()))
        .andExpect(status().isForbidden());

    var policy =
        body(
            expectOk(
                perform(
                    org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                        BASE + "/policy"))));
    assertThat(policy.get("pinLength").asInt()).isEqualTo(4);
    assertThat(policy.get("maxFailedAttempts").asInt()).isEqualTo(5);
    assertThat(policy.get("lifetimeDays").asInt()).isEqualTo(90);
  }
}
