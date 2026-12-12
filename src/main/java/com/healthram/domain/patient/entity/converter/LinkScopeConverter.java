/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity.converter;

import jakarta.persistence.Converter;

import com.healthram.common.persistence.LowerCaseEnumConverter;
import com.healthram.domain.patient.enums.LinkScope;

/** Maps {@link LinkScope} to {@code ref.link_scope}. */
@Converter(autoApply = true)
public class LinkScopeConverter extends LowerCaseEnumConverter<LinkScope> {

  /** Creates the converter. */
  public LinkScopeConverter() {
    super(LinkScope.class);
  }
}
