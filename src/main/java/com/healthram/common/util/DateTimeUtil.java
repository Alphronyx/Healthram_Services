/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.util;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Date and time utilities for HealthRam.
 *
 * <p>All timestamps are stored in UTC in the database. This class converts to IST for display
 * purposes where needed.
 */
public final class DateTimeUtil {

  public static final ZoneId IST = ZoneId.of("Asia/Kolkata");
  public static final ZoneId UTC = ZoneId.of("UTC");

  private static final DateTimeFormatter ISO_FORMATTER =
      DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'");

  private static final DateTimeFormatter DISPLAY_FORMATTER =
      DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

  private DateTimeUtil() {}

  /** Returns the current time in IST. */
  public static ZonedDateTime nowIst() {
    return ZonedDateTime.now(IST);
  }

  /** Converts a UTC {@link Instant} to a human-readable IST display string. */
  public static String toDisplayString(Instant instant) {
    if (instant == null) {
      return "";
    }
    return instant.atZone(IST).format(DISPLAY_FORMATTER);
  }

  /** Converts a UTC {@link Instant} to ISO-8601 string. */
  public static String toIsoString(Instant instant) {
    if (instant == null) {
      return "";
    }
    return instant.atZone(UTC).format(ISO_FORMATTER);
  }

  /** Converts a local IST {@link LocalDateTime} to a UTC {@link Instant}. */
  public static Instant toUtcInstant(LocalDateTime istDateTime) {
    return istDateTime.atZone(IST).toInstant();
  }
}
