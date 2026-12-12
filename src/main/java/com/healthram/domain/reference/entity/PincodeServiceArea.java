/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** {@code ref.pincode_service_area}: whether HealthRam delivers to a PIN code, and how. */
@Entity
@Table(schema = "ref", name = "pincode_service_area")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PincodeServiceArea {

  @Id private String pincode;

  @Column(nullable = false)
  private String city;

  @Column(nullable = false)
  private String state;

  @Column(nullable = false)
  private boolean isServiceable;

  @Column(nullable = false)
  private boolean expressAvailable;

  @Column(nullable = false)
  private boolean coldChainAvailable;

  @Column(insertable = false, updatable = false)
  private Instant updatedAt;
}
