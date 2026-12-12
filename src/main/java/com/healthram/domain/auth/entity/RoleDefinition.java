/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

import com.healthram.common.security.Realm;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code identity.role}: a role, one per persona. Reference data, read-only to the application.
 *
 * <p>Named {@code RoleDefinition} so that it does not clash with {@link
 * com.healthram.common.security.Role}, the role list the code checks against.
 */
@Entity
@Immutable
@Table(schema = "identity", name = "role")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RoleDefinition {

  @Id private String code;

  @Column(nullable = false)
  private Realm realm;

  @Column(nullable = false)
  private String description;

  /** {@code true} if a grant of this role must name a pharmacy. */
  @Column(nullable = false)
  private boolean isScopedToPharmacy;
}
