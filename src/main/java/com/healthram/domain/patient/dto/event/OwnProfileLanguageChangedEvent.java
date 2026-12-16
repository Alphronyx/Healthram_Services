/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.dto.event;

import java.util.UUID;

/**
 * An account holder changed the language of their own profile (screen 5.2, Language and display).
 * Published inside the transaction that saves it, so that the account's language, which the app and
 * every SMS use, changes with it or not at all.
 *
 * @param accountId the account whose own profile it is
 * @param languageCode the new language
 */
public record OwnProfileLanguageChangedEvent(UUID accountId, String languageCode) {}
