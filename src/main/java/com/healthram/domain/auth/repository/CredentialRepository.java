/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.healthram.domain.auth.entity.Credential;
import com.healthram.domain.auth.enums.CredentialKind;

/** Reads and writes {@code identity.credential}. */
public interface CredentialRepository extends JpaRepository<Credential, UUID> {

  /**
   * Finds the live credential of a kind.
   *
   * @param userId the account
   * @param kind the kind; not {@code RECOVERY_CODE}, of which there may be several
   * @return the credential, if any
   */
  Optional<Credential> findByUserIdAndKindAndRevokedAtIsNull(UUID userId, CredentialKind kind);

  /**
   * Returns every live credential of an account.
   *
   * @param userId the account
   * @return its live credentials
   */
  List<Credential> findByUserIdAndRevokedAtIsNull(UUID userId);

  /**
   * Returns the accounts among the given ones that have a live credential of a kind.
   *
   * @param userIds the accounts
   * @param kind the kind
   * @return the account ids that have one
   */
  @Query(
      "select c.userId from Credential c"
          + " where c.userId in :userIds and c.kind = :kind and c.revokedAt is null")
  List<UUID> findUsersWithLive(
      @Param("userIds") Collection<UUID> userIds, @Param("kind") CredentialKind kind);

  /**
   * Records the time step of an accepted TOTP code, unless that step or a later one was already
   * used. The condition is checked in the database, so two requests with the same code cannot both
   * succeed.
   *
   * @param credentialId the TOTP credential
   * @param stepStart start of the accepted code's time step
   * @return 1 if recorded, 0 if the code was already used
   */
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      "update Credential c set c.lastUsedAt = :stepStart"
          + " where c.id = :id and c.revokedAt is null"
          + " and (c.lastUsedAt is null or c.lastUsedAt < :stepStart)")
  int markTotpStepUsed(@Param("id") UUID credentialId, @Param("stepStart") Instant stepStart);
}
