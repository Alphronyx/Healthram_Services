/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.dto.response;

import java.util.UUID;

/**
 * A consumer account's verified contact details, for the domains that create the account holder's
 * own patient record. Internal: never returned by the API as it is (the mobile is not masked).
 *
 * @param accountId the account
 * @param mobileE164 the verified sign-in mobile number in E.164 form
 * @param languageCode the language chosen at sign-in
 */
public record ConsumerContact(UUID accountId, String mobileE164, String languageCode) {

  /** Returns a description without personal data, so it cannot leak into logs. */
  @Override
  public String toString() {
    return "ConsumerContact[accountId=" + accountId + "]";
  }
}
