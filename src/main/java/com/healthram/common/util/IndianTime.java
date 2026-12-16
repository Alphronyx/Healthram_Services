/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.util;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Period;
import java.time.ZoneId;

/**
 * Dates and times of day in India Standard Time. Ages and birthdays change at midnight IST, the
 * same rule as the database function {@code common.today_ist()}.
 */
public final class IndianTime {

  /** India Standard Time. */
  public static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

  /** The age of majority: consent for anyone younger is given by a guardian. */
  public static final int AGE_OF_MAJORITY = 18;

  private IndianTime() {}

  /**
   * Returns today's date in India.
   *
   * @param clock the clock; its own zone does not matter
   * @return the date
   */
  public static LocalDate today(Clock clock) {
    return LocalDate.ofInstant(clock.instant(), ZONE);
  }

  /**
   * Returns the time of day in India.
   *
   * @param clock the clock; its own zone does not matter
   * @return the time
   */
  public static LocalTime timeOfDay(Clock clock) {
    return LocalTime.ofInstant(clock.instant(), ZONE);
  }

  /**
   * Reports whether someone born on a date is under 18 today.
   *
   * @param dateOfBirth the date of birth
   * @param clock the clock
   * @return {@code true} if under 18
   */
  public static boolean isMinor(LocalDate dateOfBirth, Clock clock) {
    return ageInYears(dateOfBirth, clock) < AGE_OF_MAJORITY;
  }

  /**
   * Returns the age in whole years today, in India.
   *
   * @param dateOfBirth the date of birth
   * @param clock the clock
   * @return the age, for example 68
   */
  public static int ageInYears(LocalDate dateOfBirth, Clock clock) {
    return Period.between(dateOfBirth, today(clock)).getYears();
  }
}
