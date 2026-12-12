/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * {@code ref.allergen}: a drug class, drug, food or other allergen. A drug belongs to its class
 * ({@code parent_id}); {@code atc_code} lets an allergy be matched to any medicine in that ATC
 * class.
 */
@Entity
@Table(schema = "ref", name = "allergen")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Allergen {

  @Id private UUID id;

  @Column(nullable = false)
  private String name;

  /** {@code drug_class}, {@code drug}, {@code food} or {@code other}. */
  @Column(nullable = false)
  private String kind;

  private UUID parentId;

  @Column(nullable = false)
  private boolean isConfirmed;

  private String atcCode;

  private String snomedCtCode;
}
