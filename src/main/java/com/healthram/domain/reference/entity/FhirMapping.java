/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.entity;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** {@code ref.fhir_mapping}: which FHIR R4 resource and ABDM profile each table maps to. */
@Entity
@Immutable
@IdClass(FhirMapping.Key.class)
@Table(schema = "ref", name = "fhir_mapping")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FhirMapping {

  @Id private String schemaName;

  @Id private String tableName;

  @Column(nullable = false)
  private String fhirResource;

  private String abdmProfile;

  private String notes;

  /** Primary key: schema and table. */
  @EqualsAndHashCode
  @NoArgsConstructor
  @AllArgsConstructor
  public static class Key implements Serializable {
    private static final long serialVersionUID = 1L;

    private String schemaName;
    private String tableName;
  }
}
