/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.healthram.domain.patient.entity.DeliveryWaitlistEntry;

/** Writes delivery-waitlist requests. The send queue is {@link DeliveryWaitlistQueue}. */
public interface DeliveryWaitlistRepository extends JpaRepository<DeliveryWaitlistEntry, UUID> {

  /**
   * Moves an account's requests that are not sent yet to a new language, so that the SMS follows
   * the language the account holder uses now. Sent and cancelled requests keep the language they
   * had.
   *
   * @param accountId the account that ticked the box
   * @param languageCode the new language
   * @return how many requests changed
   */
  @Modifying(flushAutomatically = true)
  @Query(
      "update DeliveryWaitlistEntry e set e.languageCode = :languageCode"
          + " where e.accountId = :accountId and e.notifiedAt is null and e.cancelledAt is null"
          + " and e.languageCode <> :languageCode")
  int changeOpenRequestsLanguage(
      @Param("accountId") UUID accountId, @Param("languageCode") String languageCode);
}
