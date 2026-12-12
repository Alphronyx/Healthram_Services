/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.security;

import java.util.Map;

import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWKSet;

/**
 * The keys used for access tokens.
 *
 * @param signingKey the current EC P-384 key pair (private part included); never expose it
 * @param verificationKeys public keys accepted for verification: the current one plus any retired
 *     keys still within a rotation window
 */
public record JwtKeys(ECKey signingKey, JWKSet verificationKeys) {

  /**
   * Returns the key id ({@code kid}) of the signing key.
   *
   * @return the RFC 7638 thumbprint of the current key
   */
  public String signingKeyId() {
    return signingKey.getKeyID();
  }

  /**
   * Returns the public JSON Web Key Set, as served at {@code /.well-known/jwks.json}.
   *
   * @return the JWKS as a JSON-compatible map; contains no private key material
   */
  public Map<String, Object> publicJwks() {
    return verificationKeys.toPublicJWKSet().toJSONObject(true);
  }
}
