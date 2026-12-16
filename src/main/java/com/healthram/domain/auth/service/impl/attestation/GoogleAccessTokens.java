/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl.attestation;

import java.net.URI;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

/**
 * OAuth access tokens for a Google Cloud service account (the JWT-bearer grant), kept until 5
 * minutes before they expire. Thread-safe.
 */
final class GoogleAccessTokens {

  private static final String GRANT = "urn:ietf:params:oauth:grant-type:jwt-bearer";
  private static final Duration REFRESH_EARLY = Duration.ofMinutes(5);

  private final String clientEmail;
  private final String keyId;
  private final RSAPrivateKey privateKey;
  private final URI tokenUri;
  private final String scope;
  private final RestClient http;
  private final Clock clock;

  private String token;
  private Instant refreshAt = Instant.MIN;

  /**
   * Reads a service-account key file.
   *
   * @param serviceAccountJson the key file's content
   * @param scope the OAuth scope to ask for
   * @param timeout the connect and read timeout
   * @param mapper a JSON reader
   * @param clock the clock
   * @throws IllegalStateException if the key file cannot be read
   */
  GoogleAccessTokens(
      String serviceAccountJson, String scope, Duration timeout, ObjectMapper mapper, Clock clock) {
    try {
      JsonNode account = mapper.readTree(serviceAccountJson);
      this.clientEmail = account.path("client_email").asText();
      this.keyId = account.path("private_key_id").asText(null);
      this.tokenUri =
          URI.create(account.path("token_uri").asText("https://oauth2.googleapis.com/token"));
      var pem =
          account
              .path("private_key")
              .asText()
              .replaceAll("-----(BEGIN|END) PRIVATE KEY-----", "")
              .replaceAll("\\s", "");
      this.privateKey =
          (RSAPrivateKey)
              KeyFactory.getInstance("RSA")
                  .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(pem)));
    } catch (Exception e) {
      // Never include the key file in the message: it is a secret.
      throw new IllegalStateException(
          "PLAY_INTEGRITY_SERVICE_ACCOUNT_JSON is not a valid Google service-account key file", e);
    }
    if (clientEmail.isBlank()) {
      throw new IllegalStateException(
          "PLAY_INTEGRITY_SERVICE_ACCOUNT_JSON has no client_email: use the JSON key file of a"
              + " service account");
    }
    this.scope = scope;
    this.http = PlatformVerifier.restClient(tokenUri, timeout);
    this.clock = clock;
  }

  /**
   * Returns a valid access token, getting a new one when needed.
   *
   * @return the token
   * @throws org.springframework.web.client.RestClientException if Google cannot be reached
   */
  synchronized String token() {
    var now = clock.instant();
    if (token == null || !now.isBefore(refreshAt)) {
      var answer =
          http.post()
              .contentType(MediaType.APPLICATION_FORM_URLENCODED)
              .body(form(now))
              .retrieve()
              .body(JsonNode.class);
      if (answer == null || answer.path("access_token").asText().isEmpty()) {
        throw new IllegalStateException("Google returned no access token");
      }
      token = answer.path("access_token").asText();
      refreshAt = now.plusSeconds(answer.path("expires_in").asLong(3600)).minus(REFRESH_EARLY);
    }
    return token;
  }

  private LinkedMultiValueMap<String, String> form(Instant now) {
    var form = new LinkedMultiValueMap<String, String>();
    form.add("grant_type", GRANT);
    form.add("assertion", assertion(now));
    return form;
  }

  private String assertion(Instant now) {
    var claims =
        new JWTClaimsSet.Builder()
            .issuer(clientEmail)
            .audience(tokenUri.toString())
            .claim("scope", scope)
            .issueTime(Date.from(now))
            .expirationTime(Date.from(now.plus(Duration.ofHours(1))))
            .build();
    var header = new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(keyId).build();
    var jwt = new SignedJWT(header, claims);
    try {
      jwt.sign(new RSASSASigner(privateKey));
    } catch (JOSEException e) {
      throw new IllegalStateException("Could not sign the Google token request", e);
    }
    return jwt.serialize();
  }
}
