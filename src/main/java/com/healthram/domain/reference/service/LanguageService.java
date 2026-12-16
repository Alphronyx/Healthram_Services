/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.service;

import java.util.List;

import com.healthram.domain.reference.dto.response.LanguageResponse;

/** The languages HealthRam is offered in ({@code ref.language}): English, Hindi and Odia. */
public interface LanguageService {

  /**
   * Lists the languages the app is offered in, in their display order (English, Hindi, Odia).
   *
   * @return the active languages
   */
  List<LanguageResponse> activeLanguages();

  /**
   * Returns the language to use: the requested one if it is offered, otherwise the fallback.
   *
   * @param requested a two-letter language code, or {@code null}
   * @param fallback the language to use otherwise
   * @return the language code
   */
  String resolve(String requested, String fallback);
}
