/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.consent.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** {@code consent.consent_type}: a kind of consent, for example {@code family_access}. */
@Entity
@Immutable
@Table(schema = "consent", name = "consent_type")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ConsentType {

  @Id private String code;

  @Column(nullable = false)
  private String description;

  /** {@code true} if the service cannot be used without it. */
  @Column(nullable = false)
  private boolean isRequired;

  /**
   * For messaging consents: {@code sms}, {@code whatsapp}, {@code push}, {@code email}, {@code
   * any}.
   */
  private String channelScope;
}
