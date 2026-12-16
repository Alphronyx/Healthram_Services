/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.service;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.healthram.domain.reference.dto.response.AllergenResponse;
import com.healthram.domain.reference.enums.AllergenCategory;

/** The allergen master list behind the suggestions on screen 1.10. */
public interface AllergenService {

  /** Fewest characters to search on. */
  int MIN_QUERY_LENGTH = 2;

  /** Most characters to search on; longer text is never an allergen name. */
  int MAX_QUERY_LENGTH = 60;

  /** Most suggestions in one answer. */
  int MAX_LIMIT = 20;

  /**
   * Suggests allergens as the patient types, by name or by another name (everyday, Hindi or Odia,
   * or a brand name), best match first.
   *
   * @param category the tab being typed on
   * @param query what the patient typed, at least {@value #MIN_QUERY_LENGTH} characters after
   *     trimming
   * @param limit the most suggestions, 1 to {@value #MAX_LIMIT}
   * @return the suggestions; empty if nothing matches, when the app offers the typed text instead
   */
  List<AllergenResponse> search(AllergenCategory category, String query, int limit);

  /**
   * Looks up allergens by id, for saving and showing a patient's allergies.
   *
   * @param ids the allergens
   * @return the ones found, by id; an unknown id is simply missing
   */
  Map<UUID, AllergenResponse> findByIds(Collection<UUID> ids);
}
