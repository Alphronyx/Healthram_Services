/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.common.persistence;

import java.util.Locale;

import jakarta.persistence.AttributeConverter;

/**
 * Maps a Java enum to a PostgreSQL enum type whose labels are the constant names in lower case, for
 * example {@code Realm.CONSUMER} ↔ {@code 'consumer'} in {@code ref.realm}.
 *
 * <p>The value is bound as a string. The data source sets {@code stringtype=unspecified}, so
 * PostgreSQL converts it to the column's enum type; an unknown label is rejected by the database.
 *
 * <p>Subclasses only name the enum type and add {@code @Converter(autoApply = true)}.
 *
 * @param <E> the enum type
 */
public abstract class LowerCaseEnumConverter<E extends Enum<E>>
    implements AttributeConverter<E, String> {

  private final Class<E> type;

  /**
   * Creates the converter.
   *
   * @param type the enum type
   */
  protected LowerCaseEnumConverter(Class<E> type) {
    this.type = type;
  }

  /** {@inheritDoc} */
  @Override
  public String convertToDatabaseColumn(E value) {
    return value == null ? null : value.name().toLowerCase(Locale.ROOT);
  }

  /** {@inheritDoc} */
  @Override
  public E convertToEntityAttribute(String label) {
    return label == null ? null : Enum.valueOf(type, label.toUpperCase(Locale.ROOT));
  }
}
