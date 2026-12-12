/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** {@code ref.dose_unit}: a dose or strength unit, coded in UCUM ({@code mg}, {@code {tbl}}, …). */
@Entity
@Immutable
@Table(schema = "ref", name = "dose_unit")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DoseUnit {

  @Id private String ucumCode;

  @Column(nullable = false)
  private String display;

  /** {@code mass}, {@code volume}, {@code count}, {@code activity} or {@code other}. */
  @Column(nullable = false)
  private String kind;

  @Column(nullable = false)
  private boolean isActive;
}
