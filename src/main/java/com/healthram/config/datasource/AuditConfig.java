/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.config.datasource;

import java.util.Optional;

import org.springframework.data.domain.AuditorAware;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Provides the current authenticated user's identifier to Spring Data JPA auditing.
 *
 * <p>Populates the {@code @CreatedBy} and {@code @LastModifiedBy} fields of every {@link
 * com.healthram.common.audit.AuditableEntity}. Falls back to {@code "SYSTEM"} when there is no
 * authenticated principal (e.g. during Flyway migrations or scheduled tasks).
 */
@Component("securityContextAuditorAware")
public class AuditConfig implements AuditorAware<String> {

  private static final String SYSTEM_AUDITOR = "SYSTEM";

  @Override
  public Optional<String> getCurrentAuditor() {
    return Optional.ofNullable(SecurityContextHolder.getContext().getAuthentication())
        .filter(Authentication::isAuthenticated)
        .filter(auth -> !"anonymousUser".equals(auth.getPrincipal()))
        .map(Authentication::getName)
        .or(() -> Optional.of(SYSTEM_AUDITOR));
  }
}
