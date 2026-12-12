/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.service;

import java.time.Clock;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.healthram.common.web.ClientContext;
import com.healthram.domain.auth.entity.LoginEvent;
import com.healthram.domain.auth.enums.SecurityEvent;
import com.healthram.domain.auth.repository.LoginEventRepository;

/**
 * Records security events in two places:
 *
 * <ul>
 *   <li>the {@code SECURITY_AUDIT} log, which operations route to retained, tamper-resistant
 *       storage (DPDP Rule 6; HIPAA §164.312(b));
 *   <li>the append-only {@code identity.login_event} table, for events that have a {@linkplain
 *       SecurityEvent#loginEvent() login-event name}.
 * </ul>
 *
 * <p>The table row is written in its own transaction, so it is kept even when the caller's
 * transaction rolls back (a failed sign-in must leave evidence). The staff password lockout counts
 * these rows, so a failure to write one fails the request.
 *
 * <p>Entries never contain OTPs, passwords, tokens or unmasked mobile numbers.
 */
@Component
public class SecurityAuditLogger {

  private static final Logger AUDIT = LoggerFactory.getLogger("SECURITY_AUDIT");

  private final LoginEventRepository loginEventRepository;
  private final TransactionTemplate newTransaction;
  private final Clock clock;

  /**
   * Creates the logger.
   *
   * @param loginEventRepository the login-event table
   * @param transactionManager the transaction manager
   * @param clock the clock
   */
  public SecurityAuditLogger(
      LoginEventRepository loginEventRepository,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.loginEventRepository = loginEventRepository;
    this.newTransaction = new TransactionTemplate(transactionManager);
    this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    this.clock = clock;
  }

  /**
   * Records a security event.
   *
   * @param event what happened
   * @param userId the affected account; {@code null} if unknown
   * @param client the client that triggered it; {@code null} for system actions
   * @param detail non-sensitive extra context; may be {@code null}
   */
  public void record(SecurityEvent event, UUID userId, ClientContext client, String detail) {
    record(event, userId, null, client, detail);
  }

  /**
   * Records a security event about a mobile number.
   *
   * @param event what happened
   * @param userId the affected account; {@code null} if unknown
   * @param maskedMobile the masked mobile number, for example {@code +91******0001}; may be {@code
   *     null}
   * @param client the client that triggered it; {@code null} for system actions
   * @param detail non-sensitive extra context; may be {@code null}
   */
  public void record(
      SecurityEvent event, UUID userId, String maskedMobile, ClientContext client, String detail) {
    var ip = client == null ? null : client.ipAddress();
    var format = "event={} userId={} mobile={} ip={} userAgent=\"{}\" detail=\"{}\"";
    Object[] args = {
      event,
      userId == null ? "-" : userId,
      maskedMobile == null ? "-" : maskedMobile,
      ip == null ? "-" : ip,
      client == null ? "-" : client.userAgent(),
      detail == null ? "-" : detail
    };
    if (event.isWarning()) {
      AUDIT.warn(format, args);
    } else {
      AUDIT.info(format, args);
    }
    if (event.loginEvent() != null) {
      var row =
          LoginEvent.of(
              event.loginEvent(),
              clock.instant(),
              userId,
              maskedMobile,
              ip,
              detail == null ? null : "{\"detail\":" + jsonString(detail) + "}");
      newTransaction.executeWithoutResult(status -> loginEventRepository.save(row));
    }
  }

  private static String jsonString(String value) {
    var escaped = new StringBuilder("\"");
    for (char c : value.toCharArray()) {
      switch (c) {
        case '"' -> escaped.append("\\\"");
        case '\\' -> escaped.append("\\\\");
        default -> {
          if (c < 0x20) {
            escaped.append(String.format("\\u%04x", (int) c));
          } else {
            escaped.append(c);
          }
        }
      }
    }
    return escaped.append('"').toString();
  }
}
