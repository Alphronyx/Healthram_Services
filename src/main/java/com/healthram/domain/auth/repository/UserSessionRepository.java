/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.healthram.domain.auth.entity.UserSession;
import com.healthram.domain.auth.enums.AccountStatus;

/** Reads and writes {@code identity.session}. */
public interface UserSessionRepository extends JpaRepository<UserSession, UUID> {

  /**
   * Finds the session holding a refresh token and locks its row until the transaction ends. A
   * second refresh with the same token waits, then finds nothing, because the hash has changed.
   *
   * @param refreshTokenHash SHA-256 of the token
   * @return the session, if the token is current
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<UserSession> findByRefreshTokenHash(String refreshTokenHash);

  /**
   * Finds a session and locks it.
   *
   * @param id the session id
   * @return the session, if any
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select s from UserSession s where s.id = :id")
  Optional<UserSession> findForUpdate(@Param("id") UUID id);

  /**
   * Reports whether a session is live and its account active. Checked on every authenticated
   * request, so that sign-out and disabling an account take effect at once.
   *
   * @param id the session id
   * @param now the current time
   * @param active {@link AccountStatus#ACTIVE}
   * @return {@code true} if requests carrying this session may proceed
   */
  @Query(
      "select case when count(s) > 0 then true else false end"
          + " from UserSession s, UserAccount a"
          + " where a.id = s.userId and s.id = :id and s.revokedAt is null and s.expiresAt > :now"
          + " and a.status = :active and a.deletedAt is null")
  boolean isLive(
      @Param("id") UUID id, @Param("now") Instant now, @Param("active") AccountStatus active);

  /**
   * Lists the sessions of an account that are not revoked or expired, most recent first. Idle
   * sessions are filtered by the caller.
   *
   * @param userId the account
   * @param now the current time
   * @return the sessions
   */
  @Query(
      "select s from UserSession s where s.userId = :userId and s.revokedAt is null"
          + " and s.expiresAt > :now order by s.issuedAt desc")
  List<UserSession> findLive(@Param("userId") UUID userId, @Param("now") Instant now);

  /**
   * Revokes every live session of an account, optionally keeping one.
   *
   * @param userId the account
   * @param keepId a session to keep, or {@code null}
   * @param reason why
   * @param now the current time
   * @return how many sessions were revoked
   */
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      "update UserSession s set s.revokedAt = :now, s.revokedReason = :reason"
          + " where s.userId = :userId and s.revokedAt is null"
          + " and (:keepId is null or s.id <> :keepId)")
  int revokeAll(
      @Param("userId") UUID userId,
      @Param("keepId") UUID keepId,
      @Param("reason") String reason,
      @Param("now") Instant now);
}
