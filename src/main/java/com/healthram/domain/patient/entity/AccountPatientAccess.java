/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity;

import java.io.Serializable;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import org.hibernate.annotations.Formula;
import org.hibernate.annotations.Immutable;

import com.healthram.domain.patient.enums.LinkScope;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * View {@code patient.v_account_patient_access}: which patients a consumer account may reach, and
 * what it may do for each. The same rule backs {@code patient.can_act_for}. Read-only.
 */
@Entity
@Immutable
@IdClass(AccountPatientAccess.Key.class)
@Table(schema = "patient", name = "v_account_patient_access")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AccountPatientAccess {

  @Id private UUID accountId;

  @Id private UUID patientId;

  private String accountName;

  private String uhid;

  private String patientName;

  private String relationship;

  private boolean isSelf;

  @Formula("array_to_string(scope, ',')")
  private String scopeLabels;

  /**
   * Returns what the account may do for the patient.
   *
   * @return the scope
   */
  public Set<LinkScope> scope() {
    return LinkScopes.parse(scopeLabels);
  }

  /** Primary key: account and patient (one live link per pair). */
  @EqualsAndHashCode
  @NoArgsConstructor
  @AllArgsConstructor
  public static class Key implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID accountId;
    private UUID patientId;
  }
}
