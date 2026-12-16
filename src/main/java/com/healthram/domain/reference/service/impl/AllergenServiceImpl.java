/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.service.impl;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.common.exception.ErrorCode;
import com.healthram.common.exception.HealthRamException;
import com.healthram.domain.reference.dto.response.AllergenResponse;
import com.healthram.domain.reference.entity.Allergen;
import com.healthram.domain.reference.enums.AllergenCategory;
import com.healthram.domain.reference.enums.AllergenKind;
import com.healthram.domain.reference.repository.AllergenRepository;
import com.healthram.domain.reference.service.AllergenService;

import lombok.RequiredArgsConstructor;

/** {@link AllergenService} over {@code ref.allergen}. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AllergenServiceImpl implements AllergenService {

  private final AllergenRepository allergens;

  /** {@inheritDoc} */
  @Override
  public List<AllergenResponse> search(AllergenCategory category, String query, int limit) {
    var text = query == null ? "" : query.strip();
    if (text.length() < MIN_QUERY_LENGTH
        || text.length() > MAX_QUERY_LENGTH
        || limit < 1
        || limit > MAX_LIMIT) {
      throw new HealthRamException(ErrorCode.VALIDATION_FAILED, "allergen search out of range");
    }
    var literal = escapeLike(text);
    var kinds = category.kinds().stream().map(AllergenKind::dbValue).toList();
    return allergens.search(text, literal + "%", "%" + literal + "%", kinds, limit).stream()
        .map(AllergenServiceImpl::toResponse)
        .toList();
  }

  /** {@inheritDoc} */
  @Override
  public Map<UUID, AllergenResponse> findByIds(Collection<UUID> ids) {
    if (ids.isEmpty()) {
      return Map.of();
    }
    return allergens.findAllById(ids).stream()
        .map(AllergenServiceImpl::toResponse)
        .collect(Collectors.toUnmodifiableMap(AllergenResponse::id, Function.identity()));
  }

  /** Makes {@code %}, {@code _} and the escape character itself match literally. */
  private static String escapeLike(String text) {
    return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }

  private static AllergenResponse toResponse(Allergen allergen) {
    return new AllergenResponse(allergen.getId(), allergen.getName(), allergen.getKind());
  }
}
