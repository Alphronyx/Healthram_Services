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

/**
 * {@code ref.atc_class}: a WHO ATC class, from anatomical group (level 1, {@code C}) down to the
 * chemical substance (level 5, {@code C09CA01}).
 */
@Entity
@Immutable
@Table(schema = "ref", name = "atc_class")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AtcClass {

  @Id private String code;

  @Column(nullable = false)
  private short level;

  @Column(nullable = false)
  private String name;

  private String parentCode;
}
