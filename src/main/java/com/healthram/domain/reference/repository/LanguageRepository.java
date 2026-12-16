/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.healthram.domain.reference.entity.Language;

/** Reads {@code ref.language}. */
public interface LanguageRepository extends JpaRepository<Language, String> {

  /**
   * Reports whether a language is offered.
   *
   * @param code a two-letter language code
   * @return {@code true} if known and active
   */
  boolean existsByCodeAndIsActiveTrue(String code);

  /**
   * Lists the offered languages.
   *
   * @return the active languages, in display order (English first)
   */
  List<Language> findByIsActiveTrueOrderByDisplayOrderAsc();
}
