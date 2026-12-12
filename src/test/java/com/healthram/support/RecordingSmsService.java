/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.support;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.healthram.domain.notification.service.SmsService;

/**
 * Test {@link SmsService} that records every OTP instead of sending it, and can simulate a gateway
 * outage.
 */
public class RecordingSmsService implements SmsService {

  private final Map<String, List<String>> otpsByMobile = new ConcurrentHashMap<>();
  private volatile boolean failing;

  /** {@inheritDoc} */
  @Override
  public void sendOtp(String mobileE164, String otp, long validityMinutes) {
    if (failing) {
      throw new IllegalStateException("simulated SMS gateway outage");
    }
    otpsByMobile.computeIfAbsent(mobileE164, k -> new ArrayList<>()).add(otp);
  }

  /**
   * Returns the last OTP sent to a number.
   *
   * @param mobileE164 the number in E.164 form
   * @return the OTP
   * @throws AssertionError if none was sent
   */
  public String lastOtp(String mobileE164) {
    var otps = otpsByMobile.get(mobileE164);
    if (otps == null || otps.isEmpty()) {
      throw new AssertionError("No OTP was sent to " + mobileE164);
    }
    return otps.getLast();
  }

  /**
   * Returns how many OTPs were sent to a number.
   *
   * @param mobileE164 the number in E.164 form
   * @return the count
   */
  public int sentCount(String mobileE164) {
    var otps = otpsByMobile.get(mobileE164);
    return otps == null ? 0 : otps.size();
  }

  /**
   * Makes every following send fail, or succeed again.
   *
   * @param failing {@code true} to simulate an outage
   */
  public void setFailing(boolean failing) {
    this.failing = failing;
  }

  /** Forgets every recorded OTP and ends any simulated outage. */
  public void reset() {
    otpsByMobile.clear();
    failing = false;
  }
}
