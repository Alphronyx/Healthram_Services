/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.admin.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import com.healthram.common.security.Role;
import com.healthram.domain.pharmacy.dto.request.PharmacistRegistrationRequest;

/**
 * A HealthRam role to grant.
 *
 * @param role one of {@code PHARMACIST}, {@code SUPPORT}, {@code OPS}, {@code FINANCE}, {@code
 *     COMPLIANCE}
 * @param registration needed with {@code PHARMACIST} if none is on record yet
 */
public record GrantRoleRequest(
    @NotNull Role role, @Valid PharmacistRegistrationRequest registration) {}
