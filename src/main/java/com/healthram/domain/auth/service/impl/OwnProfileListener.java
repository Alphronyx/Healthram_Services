/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service.impl;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.domain.auth.repository.UserAccountRepository;
import com.healthram.domain.patient.dto.event.OwnProfileLanguageChangedEvent;
import com.healthram.domain.patient.dto.event.OwnProfileRenamedEvent;

import lombok.RequiredArgsConstructor;

/**
 * Keeps the account in step with the account holder's own profile (screens 5.1 and 5.2): its
 * language, which the app and every SMS use, and its name, shown on 1.15 "Welcome back". Each
 * handler runs in the transaction that saves the profile: both change, or neither does.
 */
@Component
@RequiredArgsConstructor
public class OwnProfileListener {

  private final UserAccountRepository accounts;

  /**
   * Sets the account's language.
   *
   * @param event the change
   */
  @EventListener
  @Transactional(propagation = Propagation.MANDATORY)
  public void onOwnProfileLanguageChanged(OwnProfileLanguageChangedEvent event) {
    accounts.findById(event.accountId()).ifPresent(a -> a.changeLanguage(event.languageCode()));
  }

  /**
   * Sets the account's name.
   *
   * @param event the change
   */
  @EventListener
  @Transactional(propagation = Propagation.MANDATORY)
  public void onOwnProfileRenamed(OwnProfileRenamedEvent event) {
    accounts.findById(event.accountId()).ifPresent(a -> a.rename(event.fullName()));
  }
}
