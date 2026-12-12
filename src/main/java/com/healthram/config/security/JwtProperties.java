/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.security;

import java.time.Duration;
import java.util.List;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Access-token signing and verification settings, bound from {@code healthram.security.jwt.*}.
 *
 * <p>Tokens are signed with ES384 (ECDSA on P-384). Generate a key pair with:
 *
 * <pre>
 * openssl ecparam -name secp384r1 -genkey -noout | openssl pkcs8 -topk8 -nocrypt -out jwt-private.pem
 * openssl ec -in jwt-private.pem -pubout -out jwt-public.pem
 * </pre>
 *
 * <p>Keep the private key in a secret manager (for example AWS Secrets Manager) and inject it via
 * the {@code JWT_SIGNING_PRIVATE_KEY} environment variable; never commit it.
 *
 * @param issuer the {@code iss} claim; every token must carry exactly this value
 * @param audience the {@code aud} claim; every token must contain this value
 * @param signingPrivateKey PKCS#8 PEM of the current EC P-384 private key
 * @param signingPublicKey X.509 PEM of the matching public key
 * @param previousPublicKeys X.509 PEMs of retired public keys, still accepted for verification
 *     during a key rotation; remove one once the longest access-token lifetime has passed
 * @param allowEphemeralKey if {@code true} and no key is configured, a random key is generated at
 *     startup (tokens then stop working on restart). Only for {@code local} and {@code test}
 * @param clockSkew tolerance applied to {@code exp} and {@code nbf}
 */
@Validated
@ConfigurationProperties(prefix = "healthram.security.jwt")
public record JwtProperties(
    @NotBlank String issuer,
    @NotBlank String audience,
    String signingPrivateKey,
    String signingPublicKey,
    List<String> previousPublicKeys,
    boolean allowEphemeralKey,
    @NotNull Duration clockSkew) {

  /**
   * Reports whether a signing key pair is configured.
   *
   * @return {@code true} if both PEMs are set
   */
  public boolean hasSigningKey() {
    return signingPrivateKey != null
        && !signingPrivateKey.isBlank()
        && signingPublicKey != null
        && !signingPublicKey.isBlank();
  }

  /**
   * Startup check that a key pair is configured unless ephemeral keys are allowed.
   *
   * @return {@code true} if the configuration is usable
   */
  @AssertTrue(
      message =
          "healthram.security.jwt.signing-private-key and signing-public-key are required"
              + " (set JWT_SIGNING_PRIVATE_KEY and JWT_SIGNING_PUBLIC_KEY)")
  public boolean isSigningKeyConfigured() {
    return allowEphemeralKey || hasSigningKey();
  }

  /**
   * Returns the retired public keys.
   *
   * @return the PEMs; never {@code null}
   */
  public List<String> previousPublicKeysOrEmpty() {
    return previousPublicKeys == null ? List.of() : previousPublicKeys;
  }
}
