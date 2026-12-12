/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.persistence;

import jakarta.persistence.Converter;

import com.healthram.common.security.Realm;

/** Maps {@link Realm} to {@code ref.realm}. */
@Converter(autoApply = true)
public class RealmConverter extends LowerCaseEnumConverter<Realm> {

  /** Creates the converter. */
  public RealmConverter() {
    super(Realm.class);
  }
}
