/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.repository;

import java.time.Instant;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.healthram.domain.auth.entity.OtpThrottle;

/**
 * Reads and writes {@code identity.otp_throttle}.
 *
 * <p>Every OTP send or check for a number first calls {@link #ensureExists} and {@link
 * #findForUpdate} in one transaction. The row lock serialises concurrent requests for the same
 * number, so two requests can never both use one code or both slip under the limit.
 */
public interface OtpThrottleRepository extends JpaRepository<OtpThrottle, String> {

  /**
   * Creates the throttle row of a number if it does not exist.
   *
   * @param mobileE164 the number
   * @param now the current time
   */
  @Modifying
  @Query(
      value =
          "INSERT INTO identity.otp_throttle (mobile_e164, window_started_at)"
              + " VALUES (:mobile, :now) ON CONFLICT (mobile_e164) DO NOTHING",
      nativeQuery = true)
  void ensureExists(@Param("mobile") String mobileE164, @Param("now") Instant now);

  /**
   * Reads the throttle row of a number and locks it until the transaction ends.
   *
   * @param mobileE164 the number
   * @return the row
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select t from OtpThrottle t where t.mobileE164 = :mobile")
  Optional<OtpThrottle> findForUpdate(@Param("mobile") String mobileE164);
}
