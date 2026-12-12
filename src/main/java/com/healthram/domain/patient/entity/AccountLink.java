/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Formula;
import org.hibernate.annotations.UuidGenerator;

import com.healthram.domain.patient.enums.LinkScope;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code patient.account_link}: a consumer account that may act for a patient, and what it may do.
 * Every link rests on a granted consent for that patient ({@code granted_via_consent_id}); a
 * trigger checks it.
 *
 * <p>{@code scope} is a {@code ref.link_scope[]} array. It is read through a formula; creating
 * links (patient onboarding) will add the write mapping.
 */
@Entity
@Table(schema = "patient", name = "account_link")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AccountLink {

  @Id @UuidGenerator private UUID id;

  @Column(nullable = false, updatable = false)
  private UUID accountId;

  @Column(nullable = false, updatable = false)
  private UUID patientId;

  /** {@code self}, {@code son}, {@code daughter}, {@code spouse}, {@code parent}, … */
  @Column(nullable = false)
  private String relationship;

  @Column(nullable = false)
  private boolean isSelf;

  @Formula("array_to_string(scope, ',')")
  private String scopeLabels;

  @Column(nullable = false)
  private long grantedViaConsentId;

  @Column(nullable = false)
  private Instant grantedAt;

  private Instant revokedAt;

  private String revokedReason;

  /**
   * Returns what the account may do for the patient.
   *
   * @return the scope
   */
  public Set<LinkScope> scope() {
    return LinkScopes.parse(scopeLabels);
  }
}
