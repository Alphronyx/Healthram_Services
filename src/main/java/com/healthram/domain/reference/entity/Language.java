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

/** {@code ref.language}: a language the apps support ({@code en}, {@code hi}, {@code or}). */
@Entity
@Immutable
@Table(schema = "ref", name = "language")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Language {

  @Id private String code;

  @Column(nullable = false)
  private String nameEn;

  @Column(nullable = false)
  private String nameNative;

  @Column(nullable = false)
  private boolean isActive;

  /** Place in the list on screens 1.1 and 5.2; 1 is first. */
  @Column(nullable = false)
  private short displayOrder;
}
