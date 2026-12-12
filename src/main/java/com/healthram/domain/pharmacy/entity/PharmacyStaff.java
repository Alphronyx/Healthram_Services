/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.entity;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code pharmacy.staff}: who works at which pharmacy and in what job ({@code owner}, {@code
 * pharmacist}, {@code counter}, {@code delivery}).
 *
 * <p>This is the pharmacy's staff list. What a person may do in the system comes from their roles
 * in {@code identity.user_role}, not from this table.
 */
@Entity
@IdClass(PharmacyStaff.Key.class)
@Table(schema = "pharmacy", name = "staff")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PharmacyStaff {

  @Id private UUID pharmacyId;

  @Id private UUID userId;

  @Column(nullable = false)
  private String staffRole;

  @Column(nullable = false)
  private boolean isActive;

  @Column(nullable = false)
  private Instant joinedAt;

  /** Primary key: pharmacy and account. */

  /**
   * Records that a person works at a pharmacy.
   *
   * @param pharmacyId the pharmacy
   * @param userId the person's staff account
   * @param staffRole {@code owner}, {@code pharmacist} or {@code counter}
   * @param now the current time
   * @return the new, unsaved record
   */
  public static PharmacyStaff join(UUID pharmacyId, UUID userId, String staffRole, Instant now) {
    var staff = new PharmacyStaff();
    staff.pharmacyId = pharmacyId;
    staff.userId = userId;
    staff.staffRole = staffRole;
    staff.isActive = true;
    staff.joinedAt = now;
    return staff;
  }

  /** Records that the person no longer works here; the row is kept as history. */
  public void leave() {
    this.isActive = false;
  }

  @EqualsAndHashCode
  @NoArgsConstructor
  @AllArgsConstructor
  public static class Key implements Serializable {
    private static final long serialVersionUID = 1L;

    private UUID pharmacyId;
    private UUID userId;
  }
}
