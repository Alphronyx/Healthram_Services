/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.pharmacy.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.healthram.common.audit.AuditableEntity;
import com.healthram.domain.pharmacy.enums.PharmacyStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** TODO: Add full field set when DB schema is confirmed. */
@Entity
@Table(name = "pharmacies", schema = "healthram")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Pharmacy extends AuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @Column(name = "name", nullable = false, length = 300)
  private String name;

  @Column(name = "owner_name", length = 200)
  private String ownerName;

  @Column(name = "mobile_number", length = 15)
  private String mobileNumber;

  @Column(name = "address", length = 500)
  private String address;

  @Column(name = "pin_code", length = 10)
  private String pinCode;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 30)
  @Builder.Default
  private PharmacyStatus status = PharmacyStatus.PENDING_REVIEW;

  @Column(name = "drug_licence_number", length = 100)
  private String drugLicenceNumber;

  @Column(name = "gstin", length = 20)
  private String gstin;

  @Column(name = "accept_rate")
  private Double acceptRate;
}
