/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.service;

import java.util.UUID;

/**
 * Keeps an account holder's patient records in the account's language. The account's language is
 * the one the app and every SMS use; it is chosen on screen 1.1 and changed on screen 5.2.
 */
public interface PatientLanguageService {

  /**
   * Applies an account's new language to the account's own profile and to its delivery-waitlist
   * requests that are not sent yet. Family members' profiles keep their own language. Call it in
   * the transaction that changes the account.
   *
   * @param accountId the account
   * @param languageCode the new language, already checked
   */
  void applyAccountLanguage(UUID accountId, String languageCode);
}
