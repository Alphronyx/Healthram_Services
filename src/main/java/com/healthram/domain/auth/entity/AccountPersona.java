/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.entity;

import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

import com.healthram.common.security.Realm;
import com.healthram.domain.auth.enums.AccountStatus;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * View {@code identity.v_account_personas}: every live account with its roles, the patients it acts
 * for and whether it has MFA. For support and admin screens; read-only.
 */
@Entity
@Immutable
@Table(schema = "identity", name = "v_account_personas")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AccountPersona {

  @Id private UUID accountId;

  private Realm realm;

  private String displayName;

  /** Mobile number for consumers, e-mail address for staff. */
  private String signInId;

  private AccountStatus status;

  /** For example {@code pharmacy_owner @ Jagannath Medical Stores}. */
  private String roles;

  /** For example {@code Sunita Mohanty (self), Bijay Mohanty (son)}. */
  private String actsForPatients;

  private boolean hasMfa;
}
