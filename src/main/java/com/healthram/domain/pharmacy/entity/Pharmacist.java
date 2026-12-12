/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.entity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.UuidGenerator;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code pharmacy.pharmacist}: a registered pharmacist. The registration belongs to the person;
 * {@code pharmacy_id} is {@code null} for HealthRam's own reviewing pharmacists.
 */
@Entity
@Table(schema = "pharmacy", name = "pharmacist")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Pharmacist {

  @Id @UuidGenerator private UUID id;

  @Column(nullable = false, updatable = false)
  private UUID userId;

  private UUID pharmacyId;

  @Column(nullable = false)
  private String fullName;

  /** For example {@code Odisha State Pharmacy Council}. */
  @Column(nullable = false)
  private String council;

  @Column(nullable = false)
  private String registrationNo;

  @Column(nullable = false)
  private LocalDate registrationExpiry;

  @Column(nullable = false)
  private boolean isSupervising;

  /** ABDM Healthcare Professionals Registry id. */
  private String hprId;

  private Instant hprVerifiedAt;

  /**
   * Records a pharmacist's council registration. The registration belongs to the person; the
   * pharmacy is {@code null} for HealthRam's own reviewing pharmacists.
   *
   * @param userId the pharmacist's staff account
   * @param pharmacyId the partner pharmacy, or {@code null}
   * @param fullName the name as registered
   * @param council the pharmacy council, for example Odisha State Pharmacy Council
   * @param registrationNo the registration number
   * @param registrationExpiry when the registration expires
   * @return the new, unsaved record
   */
  public static Pharmacist register(
      UUID userId,
      UUID pharmacyId,
      String fullName,
      String council,
      String registrationNo,
      LocalDate registrationExpiry) {
    var pharmacist = new Pharmacist();
    pharmacist.userId = userId;
    pharmacist.pharmacyId = pharmacyId;
    pharmacist.fullName = fullName;
    pharmacist.council = council;
    pharmacist.registrationNo = registrationNo;
    pharmacist.registrationExpiry = registrationExpiry;
    return pharmacist;
  }

  /** Detaches the pharmacist from their pharmacy; the registration stays on record. */
  public void leavePharmacy() {
    this.pharmacyId = null;
    this.isSupervising = false;
  }
}
