/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.config;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

import com.healthram.domain.patient.enums.DataRequestKind;

/**
 * Screen 5.5 settings. The download time is the one the screen promises ("We email a copy within 72
 * hours"); the other times and the retention periods are to be confirmed by legal, so they live in
 * configuration, not code.
 *
 * @param downloadWithin how long the compliance team has for a download request
 * @param correctionWithin how long for a correction request
 * @param deletionWithin how long for a deletion request
 * @param grievanceEmail the Grievance Officer's address shown at the foot of the screen
 * @param retention how long each kind of record is kept ("Shows how long data is kept")
 */
@ConfigurationProperties(prefix = "healthram.privacy")
public record PrivacyProperties(
    Duration downloadWithin,
    Duration correctionWithin,
    Duration deletionWithin,
    String grievanceEmail,
    List<Retention> retention) {

  /** Fills in the defaults. */
  public PrivacyProperties {
    downloadWithin = downloadWithin == null ? Duration.ofHours(72) : downloadWithin;
    correctionWithin = correctionWithin == null ? Duration.ofDays(7) : correctionWithin;
    deletionWithin = deletionWithin == null ? Duration.ofDays(30) : deletionWithin;
    retention = retention == null ? List.of() : List.copyOf(retention);
  }

  /**
   * Returns the time allowed for a kind of request.
   *
   * @param kind the kind
   * @return the time allowed
   */
  public Duration within(DataRequestKind kind) {
    return switch (kind) {
      case DOWNLOAD -> downloadWithin;
      case CORRECTION -> correctionWithin;
      case DELETION -> deletionWithin;
    };
  }

  /**
   * How long one kind of record is kept.
   *
   * @param record what is kept, for example {@code prescriptions}
   * @param period how long, in words the screen shows, for example "3 years after the last order"
   */
  public record Retention(String record, String period) {}
}
