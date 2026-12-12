/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.entity;

import java.io.Serializable;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** {@code identity.role_permission}: which permissions each role has. */
@Entity
@Immutable
@IdClass(RolePermission.Key.class)
@Table(schema = "identity", name = "role_permission")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RolePermission {

  @Id private String roleCode;

  @Id private String permissionCode;

  /** Primary key: role and permission. */
  @EqualsAndHashCode
  @NoArgsConstructor
  @AllArgsConstructor
  public static class Key implements Serializable {
    private static final long serialVersionUID = 1L;

    private String roleCode;
    private String permissionCode;
  }
}
