/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.repository;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.healthram.domain.auth.entity.AppAttestKey;

/** Reads and writes {@code identity.app_attest_key}. */
public interface AppAttestKeyRepository extends JpaRepository<AppAttestKey, String> {

  /**
   * Reads a key and locks it until the transaction ends, so that two assertions with the same
   * counter cannot both be accepted.
   *
   * @param keyId the key id
   * @return the key, if registered
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select k from AppAttestKey k where k.keyId = :keyId")
  Optional<AppAttestKey> findForUpdate(@Param("keyId") String keyId);
}
