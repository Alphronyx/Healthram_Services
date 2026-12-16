/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.repository;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.healthram.domain.patient.dto.response.WaitlistDelivery;

import lombok.RequiredArgsConstructor;

/**
 * The delivery waitlist as a send queue, in SQL because it needs {@code FOR UPDATE SKIP LOCKED} and
 * {@code RETURNING}.
 *
 * <p>A claim is a lease: the claimed rows get {@code claimed_until} and one more attempt, in one
 * short statement. The SMS is sent outside any transaction, then the outcome is written. Several
 * instances can claim at once without taking the same row; a crash between sending and writing the
 * outcome means the lease runs out and the row is sent again (at least once, never lost).
 */
@Repository
@RequiredArgsConstructor
public class DeliveryWaitlistQueue {

  /**
   * Due: still open, not leased, retry time reached, attempts left, the PIN code now served, and
   * the patient's default address still in that PIN code (an address change makes it moot).
   */
  private static final String CLAIM =
      """
      UPDATE patient.delivery_waitlist w
         SET claimed_until = :leaseEnd,
             attempts      = w.attempts + 1
        FROM (SELECT d.id
                FROM patient.delivery_waitlist d
                JOIN ref.pincode_service_area s
                  ON s.pincode = d.pincode AND s.is_serviceable
               WHERE d.notified_at IS NULL
                 AND d.cancelled_at IS NULL
                 AND d.next_attempt_at <= :now
                 AND (d.claimed_until IS NULL OR d.claimed_until <= :now)
                 AND d.attempts < :maxAttempts
                 AND EXISTS (SELECT 1
                               FROM patient.address a
                              WHERE a.patient_id = d.patient_id
                                AND a.is_default
                                AND a.deleted_at IS NULL
                                AND a.pincode = d.pincode)
               ORDER BY d.requested_at
               LIMIT :limit
               FOR UPDATE OF d SKIP LOCKED) due
       WHERE w.id = due.id
      RETURNING w.id, w.mobile_e164, w.language_code, w.pincode, w.attempts
      """;

  private static final String SENT =
      """
      UPDATE patient.delivery_waitlist
         SET notified_at = :now, claimed_until = NULL, last_error = NULL
       WHERE id = :id AND notified_at IS NULL
      """;

  private static final String FAILED =
      """
      UPDATE patient.delivery_waitlist
         SET claimed_until = NULL, next_attempt_at = :retryAt, last_error = :error
       WHERE id = :id AND notified_at IS NULL
      """;

  private static final int MAX_ERROR_LENGTH = 500;

  private final JdbcClient jdbc;

  /**
   * Claims due entries.
   *
   * @param limit the most to claim
   * @param maxAttempts entries with this many attempts are no longer claimed
   * @param now the current time
   * @param leaseEnd when the claim runs out if no outcome is written
   * @return the claimed entries, oldest request first
   */
  public List<WaitlistDelivery> claim(int limit, int maxAttempts, Instant now, Instant leaseEnd) {
    return jdbc.sql(CLAIM)
        .param("leaseEnd", utc(leaseEnd))
        .param("now", utc(now))
        .param("maxAttempts", maxAttempts)
        .param("limit", limit)
        .query(
            (rs, row) ->
                new WaitlistDelivery(
                    rs.getObject("id", UUID.class),
                    rs.getString("mobile_e164"),
                    rs.getString("language_code"),
                    rs.getString("pincode"),
                    rs.getInt("attempts")))
        .list();
  }

  /**
   * Records that the SMS was sent.
   *
   * @param id the entry
   * @param now the current time
   */
  public void markSent(UUID id, Instant now) {
    jdbc.sql(SENT).param("id", id).param("now", utc(now)).update();
  }

  /**
   * Records a failed attempt and when to try again.
   *
   * @param id the entry
   * @param retryAt the earliest next attempt
   * @param error what went wrong, without personal data
   */
  public void markFailed(UUID id, Instant retryAt, String error) {
    var text = error == null ? "unknown error" : error;
    jdbc.sql(FAILED)
        .param("id", id)
        .param("retryAt", utc(retryAt))
        .param(
            "error", text.length() > MAX_ERROR_LENGTH ? text.substring(0, MAX_ERROR_LENGTH) : text)
        .update();
  }

  private static OffsetDateTime utc(Instant instant) {
    return instant.atOffset(ZoneOffset.UTC);
  }
}
