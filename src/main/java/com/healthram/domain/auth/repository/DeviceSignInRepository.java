/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.healthram.domain.auth.entity.DeviceSignIn;

/** Reads and writes {@code identity.device_sign_in}. */
public interface DeviceSignInRepository extends JpaRepository<DeviceSignIn, UUID> {

  /**
   * Finds a sign-in and locks its row, so that concurrent wrong PINs are all counted.
   *
   * @param id the sign-in id
   * @return the sign-in, if any
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select d from DeviceSignIn d where d.id = :id")
  Optional<DeviceSignIn> findForUpdate(@Param("id") UUID id);

  /**
   * Revokes the live sign-in of a phone, if any.
   *
   * @param deviceId the phone
   * @param reason why
   * @param now the current time
   * @return how many were revoked (0 or 1)
   */
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      "update DeviceSignIn d set d.revokedAt = :now, d.revokedReason = :reason"
          + " where d.deviceId = :deviceId and d.revokedAt is null")
  int revokeForDevice(
      @Param("deviceId") UUID deviceId, @Param("reason") String reason, @Param("now") Instant now);

  /**
   * Revokes the live sign-ins of every phone of an account, optionally keeping one phone.
   *
   * @param userId the account
   * @param keepDeviceId a phone to keep, or {@code null}
   * @param reason why
   * @param now the current time
   * @return how many were revoked
   */
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      "update DeviceSignIn d set d.revokedAt = :now, d.revokedReason = :reason"
          + " where d.userId = :userId and d.revokedAt is null"
          + " and (:keepDeviceId is null or d.deviceId <> :keepDeviceId)")
  int revokeAllForUser(
      @Param("userId") UUID userId,
      @Param("keepDeviceId") UUID keepDeviceId,
      @Param("reason") String reason,
      @Param("now") Instant now);
}
