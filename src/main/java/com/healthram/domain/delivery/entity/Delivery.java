/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.delivery.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.healthram.common.audit.AuditableEntity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** TODO: Add full field set when DB schema is confirmed. */
@Entity
@Table(name = "deliveries", schema = "healthram")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Delivery extends AuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @Column(name = "order_id", nullable = false, unique = true)
  private UUID orderId;

  @Column(name = "otp", length = 4)
  private String otp;

  @Column(name = "is_otp_verified")
  @Builder.Default
  private Boolean isOtpVerified = false;

  @Column(name = "verified_at")
  private Instant verifiedAt;

  @Column(name = "delivery_person_name", length = 200)
  private String deliveryPersonName;

  @Column(name = "tracking_number", length = 100)
  private String trackingNumber;
}
