/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.medicine.service.impl;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.medicine.dto.response.MedicineResponse;
import com.healthram.domain.medicine.repository.MedicineSearchRepository;
import com.healthram.domain.medicine.service.MedicineService;

import lombok.RequiredArgsConstructor;

/** {@link MedicineService} over the {@code catalog} schema. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MedicineServiceImpl implements MedicineService {

  /**
   * What {@code common.match_key} removes: everything but letters and digits. Used only to check
   * the length; the database makes the key it searches with.
   */
  private static final Pattern NOT_ALNUM = Pattern.compile("[^\\p{IsAlphabetic}\\p{IsDigit}]+");

  private final MedicineSearchRepository medicines;

  /** {@inheritDoc} */
  @Override
  public List<MedicineResponse> search(String query, int limit) {
    var text = query == null ? "" : query.strip();
    var key = matchKey(text);
    if (key.length() < MIN_QUERY_LENGTH
        || text.length() > MAX_QUERY_LENGTH
        || limit < 1
        || limit > MAX_LIMIT) {
      throw new HealthRamException(ErrorCode.VALIDATION_FAILED, "medicine search out of range");
    }
    return medicines.search(text, limit);
  }

  /** {@inheritDoc} */
  @Override
  public Map<UUID, MedicineResponse> findByIds(Collection<UUID> ids) {
    if (ids.isEmpty()) {
      return Map.of();
    }
    return medicines.findByIds(Set.copyOf(ids)).stream()
        .collect(Collectors.toUnmodifiableMap(MedicineResponse::id, Function.identity()));
  }

  private static String matchKey(String text) {
    return NOT_ALNUM.matcher(text).replaceAll("").toLowerCase(Locale.ROOT);
  }
}
