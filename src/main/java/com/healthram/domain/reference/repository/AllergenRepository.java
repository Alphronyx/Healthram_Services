/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.reference.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.healthram.domain.reference.entity.Allergen;

/** Reads {@code ref.allergen} and its other names, {@code ref.allergen_alias}. */
public interface AllergenRepository extends JpaRepository<Allergen, UUID> {

  /**
   * Finds allergens whose name or other name contains the text, best match first: the whole name,
   * then the start of a name, then anywhere. Both {@code ILIKE} arms use the trigram indexes.
   *
   * @param text the text as typed, for the exact-name test
   * @param prefix the text with {@code %} and {@code _} escaped, then {@code %}
   * @param contains the escaped text between two {@code %}
   * @param kinds the kinds to search, as stored ({@code drug_class}, ...)
   * @param limit the most results
   * @return the allergens, best first
   */
  @Query(
      nativeQuery = true,
      value =
          """
          SELECT a.*
            FROM ref.allergen a
            JOIN (SELECT hit.id, min(hit.rank) AS rank
                    FROM (SELECT al.id,
                                 CASE WHEN lower(al.name) = lower(:text) THEN 0
                                      WHEN al.name ILIKE :prefix THEN 1
                                      ELSE 2 END AS rank
                            FROM ref.allergen al
                           WHERE al.name ILIKE :contains
                          UNION ALL
                          SELECT x.allergen_id,
                                 CASE WHEN lower(x.alias) = lower(:text) THEN 0
                                      WHEN x.alias ILIKE :prefix THEN 1
                                      ELSE 2 END
                            FROM ref.allergen_alias x
                           WHERE x.alias ILIKE :contains) hit
                   GROUP BY hit.id) best
              ON best.id = a.id
           WHERE a.kind IN (:kinds)
           ORDER BY best.rank, length(a.name), a.name
           LIMIT :limit
          """)
  List<Allergen> search(
      String text, String prefix, String contains, Collection<String> kinds, int limit);
}
