/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.ColumnTransformer;
import org.hibernate.annotations.Formula;
import org.hibernate.annotations.UuidGenerator;

import com.healthram.domain.patient.enums.LinkScope;
import com.healthram.domain.patient.enums.Relationship;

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

  /** The {@code ref.link_scope[]} column as an array literal, for example {@code {order,view}}. */
  @Column(name = "scope", nullable = false, updatable = false)
  @ColumnTransformer(write = "?::ref.link_scope[]")
  private String scopeLiteral;

  @Column(nullable = false)
  private long grantedViaConsentId;

  @Column(nullable = false)
  private Instant grantedAt;

  private Instant revokedAt;

  private String revokedReason;

  /** The login that withdrew the access (5.5). */
  private UUID revokedBy;

  /**
   * Returns what the account may do for the patient.
   *
   * @return the scope
   */
  public Set<LinkScope> scope() {
    return LinkScopes.parse(scopeLabels);
  }

  /**
   * Links an account to a patient. The database refuses the link unless the ledger row is a granted
   * consent for that patient and the account is a consumer.
   *
   * @param accountId the consumer account
   * @param patientId the patient
   * @param relationship how the account holder is related to the patient
   * @param scope what the account may do
   * @param consentLedgerId the granted consent the link rests on
   * @param grantedAt when it was granted
   * @return the new, unsaved link
   */
  public static AccountLink link(
      UUID accountId,
      UUID patientId,
      Relationship relationship,
      Set<LinkScope> scope,
      long consentLedgerId,
      Instant grantedAt) {
    if (scope.isEmpty()) {
      throw new IllegalArgumentException("a link needs a scope");
    }
    var link = new AccountLink();
    link.accountId = accountId;
    link.patientId = patientId;
    link.relationship = relationship.dbValue();
    link.isSelf = relationship == Relationship.SELF;
    link.scopeLiteral =
        scope.stream().sorted().map(LinkScope::dbValue).collect(Collectors.joining(",", "{", "}"));
    link.scopeLabels = link.scopeLiteral.substring(1, link.scopeLiteral.length() - 1);
    link.grantedViaConsentId = consentLedgerId;
    link.grantedAt = grantedAt;
    return link;
  }

  /**
   * Withdraws the access. The row is kept: it is the record of who could act for the patient and
   * when that ended.
   *
   * @param by the login that withdrew it
   * @param reason why, in a few words; optional
   * @param now the time
   * @throws IllegalStateException if already withdrawn
   */
  public void revoke(UUID by, String reason, Instant now) {
    if (revokedAt != null) {
      throw new IllegalStateException("already revoked");
    }
    this.revokedBy = by;
    this.revokedReason = reason;
    this.revokedAt = now;
  }
}
