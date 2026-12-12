/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.entity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Generated;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.generator.EventType;

import com.healthram.domain.pharmacy.enums.PharmacyStatus;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code pharmacy.pharmacy}: a partner pharmacy. The database refuses {@code active} without
 * approval, drug licence and GSTIN (BR-NET-002). {@code pharmacy_code} ({@code PH-101}, …) and the
 * timestamps are set by the database.
 */
@Entity
@Table(schema = "pharmacy", name = "pharmacy")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Pharmacy {

  @Id @UuidGenerator private UUID id;

  @Generated(event = EventType.INSERT)
  @Column(insertable = false, updatable = false)
  private String pharmacyCode;

  @Column(nullable = false)
  private String name;

  @Column(nullable = false)
  private String ownerName;

  @Column(name = "mobile_e164", nullable = false)
  private String mobileE164;

  private String email;

  @Column(nullable = false)
  private String addressLine;

  @Column(nullable = false)
  private String city;

  @Column(nullable = false)
  private String state;

  @Column(nullable = false)
  private String pincode;

  @Column(nullable = false)
  private PharmacyStatus status;

  private String drugLicenceNo;

  private LocalDate drugLicenceExpiry;

  private String gstin;

  private UUID approvedBy;

  private Instant approvedAt;

  /** ABDM Health Facility Registry id. */
  private String hfrId;

  private Instant hfrVerifiedAt;

  @Generated(event = EventType.INSERT)
  @Column(insertable = false, updatable = false)
  private Instant createdAt;

  @Generated(event = {EventType.INSERT, EventType.UPDATE})
  @Column(insertable = false, updatable = false)
  private Instant updatedAt;

  /**
   * Creates a pharmacy application, entered by operations for a pharmacy that wants to join. It
   * starts {@code applied}; the owner completes the store details and documents (screens 8.1–8.3)
   * and operations approves it (9.5).
   *
   * @param name the store name
   * @param ownerName the owner's name
   * @param mobileE164 the store's contact mobile number
   * @param email the store's contact e-mail address
   * @param addressLine the street address
   * @param city the city
   * @param state the state
   * @param pincode a served PIN code
   * @return the new, unsaved pharmacy
   */
  public static Pharmacy apply(
      String name,
      String ownerName,
      String mobileE164,
      String email,
      String addressLine,
      String city,
      String state,
      String pincode) {
    var pharmacy = new Pharmacy();
    pharmacy.name = name;
    pharmacy.ownerName = ownerName;
    pharmacy.mobileE164 = mobileE164;
    pharmacy.email = email;
    pharmacy.addressLine = addressLine;
    pharmacy.city = city;
    pharmacy.state = state;
    pharmacy.pincode = pincode;
    pharmacy.status = PharmacyStatus.APPLIED;
    return pharmacy;
  }

  /**
   * Reports whether the pharmacy's team may change: not once it is suspended or closed.
   *
   * @return {@code true} while it is applying, under review, approved or active
   */
  public boolean acceptsTeamChanges() {
    return switch (status) {
      case APPLIED, UNDER_REVIEW, APPROVED, ACTIVE -> true;
      case SUSPENDED, CLOSED -> false;
    };
  }
}
