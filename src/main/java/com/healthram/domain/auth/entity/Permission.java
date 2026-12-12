/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** {@code identity.permission}: something a role may do, for example {@code rx.review}. */
@Entity
@Immutable
@Table(schema = "identity", name = "permission")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Permission {

  @Id private String code;

  @Column(nullable = false)
  private String description;
}
