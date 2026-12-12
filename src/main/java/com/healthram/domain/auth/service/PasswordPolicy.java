/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import java.util.Locale;

import org.springframework.stereotype.Component;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.auth.config.AuthProperties;

import lombok.RequiredArgsConstructor;

/**
 * Staff password rules, following NIST SP 800-63B §3.1.1: a minimum and a generous maximum length,
 * all characters allowed, no composition rules (they lead to predictable passwords), and the
 * password must not contain the user's own identifier.
 *
 * <p>NIST also recommends rejecting known-breached passwords; add a check against a breached
 * password list before go-live.
 */
@Component
@RequiredArgsConstructor
public class PasswordPolicy {

  private final AuthProperties authProperties;

  /**
   * Checks a new password.
   *
   * @param password the proposed password
   * @param email the account's e-mail address, which the password must not contain
   * @throws HealthRamException with {@code PASSWORD_POLICY_VIOLATION} if it is not acceptable
   */
  public void validate(String password, String email) {
    var rules = authProperties.password();
    var length = password.codePointCount(0, password.length());
    if (length < rules.minLength() || length > rules.maxLength() || password.isBlank()) {
      throw new HealthRamException(
          ErrorCode.PASSWORD_POLICY_VIOLATION,
          "Password length outside policy",
          rules.minLength(),
          rules.maxLength());
    }
    if (email != null) {
      var localPart = email.split("@", 2)[0].toLowerCase(Locale.ROOT);
      if (localPart.length() >= 4 && password.toLowerCase(Locale.ROOT).contains(localPart)) {
        throw new HealthRamException(
            ErrorCode.PASSWORD_POLICY_VIOLATION,
            "Password contains the e-mail address",
            rules.minLength(),
            rules.maxLength());
      }
    }
  }
}
