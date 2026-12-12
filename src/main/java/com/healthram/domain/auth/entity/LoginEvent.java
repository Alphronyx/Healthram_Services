/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code identity.login_event}: append-only sign-in history. A trigger refuses UPDATE and DELETE,
 * so rows are only ever inserted. {@code event} is one of the names the table's CHECK allows.
 */
@Entity
@Immutable
@Table(schema = "identity", name = "login_event")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LoginEvent {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false)
  private Instant occurredAt;

  /** No foreign key: events outlive anonymised accounts. */
  private UUID userId;

  /** Masked mobile number, for example {@code +91******0001}. */
  @Column(name = "mobile_e164")
  private String mobileE164;

  @Column(nullable = false)
  private String event;

  /** Client IP address ({@code inet}). */
  private String clientIp;

  private UUID deviceId;

  /** Extra detail as JSON ({@code jsonb}). */
  private String detail;

  /**
   * Creates an event.
   *
   * @param event the event name
   * @param occurredAt when it happened
   * @param userId the account, or {@code null}
   * @param maskedMobile the masked mobile number, or {@code null}
   * @param clientIp the client IP address, or {@code null}
   * @param detailJson extra detail as a JSON object, or {@code null}
   * @return the event
   */
  public static LoginEvent of(
      String event,
      Instant occurredAt,
      UUID userId,
      String maskedMobile,
      String clientIp,
      String detailJson) {
    var loginEvent = new LoginEvent();
    loginEvent.event = event;
    loginEvent.occurredAt = occurredAt;
    loginEvent.userId = userId;
    loginEvent.mobileE164 = maskedMobile;
    loginEvent.clientIp = clientIp;
    loginEvent.detail = detailJson;
    return loginEvent;
  }
}
