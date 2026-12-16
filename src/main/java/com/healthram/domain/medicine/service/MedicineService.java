/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.medicine.service;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.medicine.dto.response.MedicineResponse;

/** The medicine catalogue: search, and names for medicines kept elsewhere by id. */
public interface MedicineService {

  /** The fewest letters and digits a search needs. */
  int MIN_QUERY_LENGTH = 2;

  /** The longest search text accepted. */
  int MAX_QUERY_LENGTH = 60;

  /** The most suggestions in one answer. */
  int MAX_LIMIT = 20;

  /**
   * Suggests orderable medicines as the patient types: by brand name, other name or generic name,
   * ignoring case, spaces and punctuation.
   *
   * @param query what the patient typed
   * @param limit the most suggestions, 1 to {@link #MAX_LIMIT}
   * @return the suggestions, best match first; empty if nothing matches
   * @throws HealthRamException with {@code VALIDATION_FAILED} if the text has fewer than {@link
   *     #MIN_QUERY_LENGTH} letters and digits or the limit is out of range
   */
  List<MedicineResponse> search(String query, int limit);

  /**
   * Reads medicines by id, whatever their status.
   *
   * @param ids the medicines
   * @return the medicines found, by id; unknown ids are left out
   */
  Map<UUID, MedicineResponse> findByIds(Collection<UUID> ids);
}
