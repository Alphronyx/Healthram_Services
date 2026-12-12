/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.entity;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Generated;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.generator.EventType;

import com.healthram.common.security.Role;
import com.healthram.common.security.RoleGrant;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code identity.user_role}: a role granted to an account. Pharmacy roles carry the pharmacy they
 * apply to; a database trigger checks the realm and the scope. A revoked grant is kept, with {@code
 * revoked_at} set.
 */
@Entity
@Table(schema = "identity", name = "user_role")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserRole {

  @Id @UuidGenerator private UUID id;

  @Column(nullable = false, updatable = false)
  private UUID userId;

  @Column(nullable = false, updatable = false)
  private String roleCode;

  /** The pharmacy a pharmacy role applies to; {@code null} for other roles. */
  @Column(updatable = false)
  private UUID pharmacyId;

  @Column(updatable = false)
  private UUID grantedBy;

  @Generated(event = EventType.INSERT)
  @Column(insertable = false, updatable = false)
  private Instant grantedAt;

  private Instant revokedAt;

  /**
   * Creates a role grant.
   *
   * @param userId the account
   * @param grant the role and, for pharmacy roles, the pharmacy
   * @param grantedBy who granted it
   * @return the new, unsaved grant
   */
  public static UserRole grant(UUID userId, RoleGrant grant, UUID grantedBy) {
    var userRole = new UserRole();
    userRole.userId = userId;
    userRole.roleCode = grant.role().code();
    userRole.pharmacyId = grant.pharmacyId();
    userRole.grantedBy = grantedBy;
    return userRole;
  }

  /**
   * Revokes the grant. The row is kept as history.
   *
   * @param now the current time
   */
  public void revoke(Instant now) {
    if (revokedAt == null) {
      this.revokedAt = now;
    }
  }

  /**
   * Returns the grant as the security layer sees it.
   *
   * @return the grant, or empty if the role code is unknown to this version of the application
   */
  public Optional<RoleGrant> toGrant() {
    return Role.fromCode(roleCode).map(role -> new RoleGrant(role, pharmacyId));
  }
}
