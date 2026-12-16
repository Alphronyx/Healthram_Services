/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import java.util.UUID;

import com.healthram.common.exception.HealthRamException;
import com.healthram.common.security.AuthenticatedUser;
import com.healthram.common.security.Role;
import com.healthram.domain.auth.dto.request.UpdateAccountRequest;
import com.healthram.domain.auth.dto.response.ConsumerContact;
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

  /**
   * Returns a consumer account's verified mobile number and language.
   *
   * @param accountId the consumer account
   * @return the contact details
   * @throws HealthRamException with {@code ACCOUNT_NOT_FOUND} if it is not a live consumer account
   */
  ConsumerContact consumerContact(UUID accountId);

  /**
   * Grants a consumer role ({@code patient} or {@code caregiver}) if the account does not hold it
   * yet. Joins the caller's transaction. The role reaches the access token at the next refresh.
   *
   * @param accountId the consumer account
   * @param role a consumer-realm role
   * @throws IllegalArgumentException if the role is not a consumer role
   */
  void grantConsumerRole(UUID accountId, Role role);

  /**
   * Changes the name a consumer account shows. Joins the caller's transaction.
   *
   * @param accountId the consumer account
   * @param displayName the new name
   * @throws HealthRamException with {@code ACCOUNT_NOT_FOUND}
   */
  void renameConsumer(UUID accountId, String displayName);

  /**
   * Changes the caller's own name, for a consumer account that only manages family members. An
   * account with its own profile takes its name from that profile (screen 5.1, Edit profile).
   *
   * @param user the signed-in consumer
   * @param request the new name
   * @return the account afterwards
   * @throws HealthRamException with {@code ACCOUNT_NAME_FROM_PROFILE} if the account has its own
   *     profile, or {@code ACCOUNT_NOT_FOUND}
   */
  MeResponse rename(AuthenticatedUser user, UpdateAccountRequest request);
}
