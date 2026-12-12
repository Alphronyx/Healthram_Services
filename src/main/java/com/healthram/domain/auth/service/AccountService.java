/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import com.healthram.common.exception.HealthRamException;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.domain.auth.dto.response.MeResponse;

/** The signed-in account's own details. */
public interface AccountService {

  /**
   * Returns the caller's account, roles and, for consumers, the patients they may act for.
   *
   * @param user the signed-in user
   * @return the account
   * @throws HealthRamException with {@code ACCOUNT_NOT_FOUND} if the account no longer exists
   */
  MeResponse me(AuthenticatedUser user);
}
