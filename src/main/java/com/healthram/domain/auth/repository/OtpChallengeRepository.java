/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.auth.entity.OtpChallenge;
import com.healthram.domain.auth.enums.OtpPurpose;

/** Reads and writes {@code identity.otp_challenge}. */
public interface OtpChallengeRepository extends JpaRepository<OtpChallenge, UUID> {

  /**
   * Finds the latest OTP sent to a number for a purpose. Only the latest one can be entered.
   *
   * @param mobileE164 the number
   * @param purpose the purpose
   * @return the challenge, if any was sent
   */
  Optional<OtpChallenge> findFirstByMobileE164AndPurposeOrderByCreatedAtDesc(
      String mobileE164, OtpPurpose purpose);
}
