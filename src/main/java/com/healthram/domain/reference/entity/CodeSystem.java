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

/** {@code ref.code_system}: a coding standard HealthRam uses (ICD-10, ATC, SNOMED CT, UCUM, …). */
@Entity
@Immutable
@Table(schema = "ref", name = "code_system")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CodeSystem {

  @Id private String code;

  @Column(nullable = false)
  private String name;

  /** The system URI used in FHIR, for example {@code http://snomed.info/sct}. */
  @Column(nullable = false)
  private String url;

  private String version;

  @Column(nullable = false)
  private String usedFor;
}
