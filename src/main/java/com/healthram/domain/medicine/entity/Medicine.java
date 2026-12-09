/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.medicine.entity;

import java.math.BigDecimal;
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
@Table(name = "medicines", schema = "healthram")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Medicine extends AuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  @Column(name = "id", updatable = false, nullable = false)
  private UUID id;

  @Column(name = "name", nullable = false, length = 300)
  private String name;

  @Column(name = "generic_name", length = 300)
  private String genericName;

  @Column(name = "strength", length = 50)
  private String strength;

  @Column(name = "form", length = 50)
  private String form;

  @Column(name = "mrp", precision = 10, scale = 2)
  private BigDecimal mrp;

  @Column(name = "is_active")
  @Builder.Default
  private Boolean isActive = true;

  @Column(name = "is_prescription_required")
  @Builder.Default
  private Boolean isPrescriptionRequired = true;
}
