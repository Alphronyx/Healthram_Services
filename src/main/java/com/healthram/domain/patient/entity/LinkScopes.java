/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.patient.entity;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

import com.healthram.domain.patient.enums.LinkScope;

/** Reads a {@code ref.link_scope[]} array rendered as comma-separated labels. */
final class LinkScopes {

  private LinkScopes() {}

  /**
   * Parses labels such as {@code view,order}.
   *
   * @param labels the comma-separated labels, or {@code null}
   * @return the scopes; empty if none
   */
  static Set<LinkScope> parse(String labels) {
    var scopes = EnumSet.noneOf(LinkScope.class);
    if (labels != null && !labels.isBlank()) {
      Arrays.stream(labels.split(","))
          .map(label -> LinkScope.valueOf(label.trim().toUpperCase(Locale.ROOT)))
          .forEach(scopes::add);
    }
    return scopes;
  }
}
