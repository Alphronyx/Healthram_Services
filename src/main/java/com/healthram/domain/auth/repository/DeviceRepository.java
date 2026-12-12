/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.auth.entity.Device;

/** Reads and writes {@code identity.device}. */
public interface DeviceRepository extends JpaRepository<Device, UUID> {

  /**
   * Finds a device of an account by the hash of its installation id. The table does not make the
   * pair unique, so the most recently active row is used.
   *
   * @param userId the account
   * @param fingerprintHash the hash
   * @return the device, if seen before
   */
  Optional<Device> findFirstByUserIdAndFingerprintHashOrderByLastActiveAtDesc(
      UUID userId, String fingerprintHash);
}
