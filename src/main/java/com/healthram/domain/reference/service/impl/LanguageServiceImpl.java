/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.service.impl;

import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.healthram.domain.reference.dto.response.LanguageResponse;
import com.healthram.domain.reference.entity.Language;
import com.healthram.domain.reference.repository.LanguageRepository;
import com.healthram.domain.reference.service.LanguageService;

import lombok.RequiredArgsConstructor;

/** Reads the language table. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LanguageServiceImpl implements LanguageService {

  /** The language every text exists in; listed first. */
  private static final String DEFAULT_LANGUAGE = "en";

  private final LanguageRepository languages;

  /** {@inheritDoc} */
  @Override
  public List<LanguageResponse> activeLanguages() {
    return languages.findByIsActiveTrueOrderByDisplayOrderAsc().stream()
        .sorted(Comparator.comparing((Language l) -> !DEFAULT_LANGUAGE.equals(l.getCode())))
        .map(l -> new LanguageResponse(l.getCode(), l.getNameEn(), l.getNameNative()))
        .toList();
  }

  /** {@inheritDoc} */
  @Override
  public String resolve(String requested, String fallback) {
    return requested != null && languages.existsByCodeAndIsActiveTrue(requested)
        ? requested
        : fallback;
  }
}
