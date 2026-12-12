/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import java.time.Duration;

import com.healthram.domain.auth.model.AccessToken;
import com.healthram.domain.auth.model.TokenSubject;

/** Issues signed access tokens (JWT). */
public interface AccessTokenService {

  /**
   * Issues an access token.
   *
   * @param subject who the token is for, with roles, session and sign-in details
   * @param ttl the token lifetime
   * @return the signed token
   */
  AccessToken issue(TokenSubject subject, Duration ttl);
}
