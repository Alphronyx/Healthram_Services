/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.auth.entity.RolePermission;

/** Reads {@code identity.role_permission}: which permissions each role carries. */
public interface RolePermissionRepository
    extends JpaRepository<RolePermission, RolePermission.Key> {}
