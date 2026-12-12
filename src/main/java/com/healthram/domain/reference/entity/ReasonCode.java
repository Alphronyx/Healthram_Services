/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** {@code ref.reason_code}: a reason a decision can cite, for example {@code RX_EXPIRED}. */
@Entity
@Immutable
@Table(schema = "ref", name = "reason_code")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReasonCode {

  @Id private String code;

  @Column(nullable = false)
  private String category;

  @Column(nullable = false)
  private String description;

  /** {@code true} if a second person must approve decisions citing it. */
  @Column(nullable = false)
  private boolean requiresSecondApprover;

  @Column(nullable = false)
  private boolean isActive;
}
