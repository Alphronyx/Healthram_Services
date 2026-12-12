/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.security;

import java.security.GeneralSecurityException;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import com.healthram.common.security.TokenClaims;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSObject;
import com.nimbusds.jose.Payload;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.DefaultJOSEObjectTypeVerifier;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;

import lombok.extern.slf4j.Slf4j;

/**
 * Creates the access-token {@link JwtEncoder} and {@link JwtDecoder}.
 *
 * <p>Verification follows RFC 8725 (JWT Best Current Practices) and the OWASP JWT Cheat Sheet:
 *
 * <ul>
 *   <li>only ES384 is accepted; the algorithm is fixed by the server, never taken from the token,
 *       so {@code alg=none} and algorithm-confusion attacks fail;
 *   <li>the key is chosen by {@code kid} from the server's own key set only; {@code jku}, {@code
 *       jwk} and {@code x5u} headers are ignored;
 *   <li>the {@code typ} header must be {@code at+jwt} (RFC 9068), so other JWTs cannot be passed
 *       off as access tokens;
 *   <li>{@code exp}, {@code nbf}, {@code iss} and {@code aud} are checked, and {@code sub}, {@code
 *       jti}, {@code sid} and {@code realm} are required;
 *   <li>every {@link OAuth2TokenValidator} bean is added, for example the auth domain's check that
 *       the session has not been revoked.
 * </ul>
 */
@Slf4j
@Configuration
public class JwtConfig {

  private static final JWSAlgorithm ALGORITHM = JWSAlgorithm.ES384;
  private static final Curve CURVE = Curve.P_384;

  /**
   * Loads the signing key pair and the verification key set.
   *
   * @param properties the JWT properties
   * @return the keys
   * @throws IllegalStateException if the keys are invalid or do not match
   */
  @Bean
  public JwtKeys jwtKeys(JwtProperties properties) {
    ECKey signingKey;
    if (properties.hasSigningKey()) {
      signingKey =
          toJwk(
              PemKeys.parsePublicKey(properties.signingPublicKey()),
              PemKeys.parsePrivateKey(properties.signingPrivateKey()));
    } else {
      log.warn(
          "No JWT signing key configured: generated a temporary key. Tokens become invalid on"
              + " restart. Never use this outside local development and tests.");
      signingKey = generateEphemeralKey();
    }
    assertKeyPairMatches(signingKey);

    List<JWK> verificationKeys = new ArrayList<>();
    verificationKeys.add(signingKey.toPublicJWK());
    for (var pem : properties.previousPublicKeysOrEmpty()) {
      verificationKeys.add(toJwk(PemKeys.parsePublicKey(pem), null));
    }
    log.info(
        "JWT keys loaded: signing kid={}, verification keys={}",
        signingKey.getKeyID(),
        verificationKeys.size());
    return new JwtKeys(signingKey, new JWKSet(verificationKeys));
  }

  /**
   * Creates the encoder that signs access tokens with the current key.
   *
   * @param keys the JWT keys
   * @return the encoder
   */
  @Bean
  public JwtEncoder jwtEncoder(JwtKeys keys) {
    return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(keys.signingKey())));
  }

  /**
   * Creates the decoder that verifies access tokens on every request.
   *
   * @param keys the JWT keys
   * @param properties the JWT properties
   * @param additionalValidators extra validator beans, such as the session-revocation check
   * @param clock the application clock
   * @return the decoder
   */
  @Bean
  public JwtDecoder jwtDecoder(
      JwtKeys keys,
      JwtProperties properties,
      ObjectProvider<OAuth2TokenValidator<Jwt>> additionalValidators,
      Clock clock) {
    var processor = new DefaultJWTProcessor<SecurityContext>();
    processor.setJWSTypeVerifier(
        new DefaultJOSEObjectTypeVerifier<>(new JOSEObjectType(TokenClaims.ACCESS_TOKEN_TYPE)));
    processor.setJWSKeySelector(
        new JWSVerificationKeySelector<>(
            ALGORITHM, new ImmutableJWKSet<>(keys.verificationKeys())));
    // Claims are checked by the Spring validators below, with the application clock.
    processor.setJWTClaimsSetVerifier((claims, context) -> {});

    var timestamps = new JwtTimestampValidator(properties.clockSkew());
    timestamps.setClock(clock);

    List<OAuth2TokenValidator<Jwt>> validators = new ArrayList<>();
    validators.add(timestamps);
    validators.add(new JwtIssuerValidator(properties.issuer()));
    validators.add(
        new JwtClaimValidator<List<String>>(
            JwtClaimNames.AUD, aud -> aud != null && aud.contains(properties.audience())));
    validators.add(requiredClaim(JwtClaimNames.SUB));
    validators.add(requiredClaim(JwtClaimNames.JTI));
    validators.add(requiredClaim(JwtClaimNames.EXP));
    validators.add(requiredClaim(TokenClaims.SESSION_ID));
    validators.add(requiredClaim(TokenClaims.REALM));
    additionalValidators.orderedStream().forEach(validators::add);

    var decoder = new NimbusJwtDecoder(processor);
    decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(validators));
    return decoder;
  }

  private static OAuth2TokenValidator<Jwt> requiredClaim(String claim) {
    return new JwtClaimValidator<>(claim, Objects::nonNull);
  }

  private static ECKey toJwk(ECPublicKey publicKey, ECPrivateKey privateKey) {
    if (!CURVE.equals(Curve.forECParameterSpec(publicKey.getParams()))) {
      throw new IllegalStateException("JWT keys must use curve P-384 (secp384r1) for ES384");
    }
    try {
      var builder =
          new ECKey.Builder(CURVE, publicKey).keyUse(KeyUse.SIGNATURE).algorithm(ALGORITHM);
      if (privateKey != null) {
        builder.privateKey(privateKey);
      }
      return builder.keyIDFromThumbprint().build();
    } catch (JOSEException e) {
      throw new IllegalStateException("Cannot compute JWT key thumbprint", e);
    }
  }

  private static ECKey generateEphemeralKey() {
    try {
      var generator = KeyPairGenerator.getInstance("EC");
      generator.initialize(new ECGenParameterSpec("secp384r1"));
      var pair = generator.generateKeyPair();
      return toJwk((ECPublicKey) pair.getPublic(), (ECPrivateKey) pair.getPrivate());
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("Cannot generate EC P-384 key", e);
    }
  }

  /** Signs and verifies a probe so that a mismatched key pair fails at startup, not at login. */
  private static void assertKeyPairMatches(ECKey key) {
    try {
      var probe = new JWSObject(new JWSHeader(ALGORITHM), new Payload("key-check"));
      probe.sign(new ECDSASigner(key));
      if (!probe.verify(new ECDSAVerifier(key.toPublicJWK()))) {
        throw new IllegalStateException("JWT signing private and public keys do not match");
      }
    } catch (JOSEException e) {
      throw new IllegalStateException("JWT signing key is unusable", e);
    }
  }
}
