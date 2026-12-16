/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.domain.medicine.repository;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.healthram.domain.medicine.dto.response.MedicineResponse;

import lombok.RequiredArgsConstructor;

/**
 * Reads {@code catalog.medicine} with its form and generic names, in SQL because a search ranks
 * hits from three tables.
 *
 * <p>Text is compared by {@code common.match_key}: lower case, letters and digits only, so
 * "Telma-40", "telma 40" and "TELMA40" are the same. The key has no {@code %} or {@code _}, so it
 * needs no escaping in {@code LIKE}, and every arm uses a trigram index.
 */
@Repository
@RequiredArgsConstructor
public class MedicineSearchRepository {

  private static final String COLUMNS =
      """
      SELECT m.id, m.display_name, m.brand_name, m.manufacturer, m.dosage_form,
             f.display AS dosage_form_name, m.strength_text, m.rx_required,
             ARRAY(SELECT mo.name
                     FROM catalog.medicine_ingredient i
                     JOIN catalog.molecule mo ON mo.id = i.molecule_id
                    WHERE i.medicine_id = m.id
                    ORDER BY mo.name) AS ingredients
      """;

  /**
   * Brand name and other names rank 0 (the whole name), 1 (the start) or 2 (anywhere); a generic
   * name ranks one lower, so "metformin" lists a brand called Metformin before Glycomet.
   */
  private static final String SEARCH =
          """
      WITH q AS (SELECT common.match_key(:text) AS key),
      hit AS (
          SELECT m.id,
                 CASE WHEN common.match_key(m.brand_name) = (SELECT key FROM q) THEN 0
                      WHEN common.match_key(m.brand_name) LIKE (SELECT key FROM q) || '%' THEN 1
                      ELSE 2 END AS rank
            FROM catalog.medicine m
           WHERE common.match_key(m.brand_name) LIKE '%' || (SELECT key FROM q) || '%'
          UNION ALL
          SELECT a.medicine_id,
                 CASE WHEN a.alias_key = (SELECT key FROM q) THEN 0
                      WHEN a.alias_key LIKE (SELECT key FROM q) || '%' THEN 1
                      ELSE 2 END
            FROM catalog.medicine_alias a
           WHERE a.alias_key LIKE '%' || (SELECT key FROM q) || '%'
          UNION ALL
          SELECT i.medicine_id,
                 CASE WHEN common.match_key(mo.name) = (SELECT key FROM q) THEN 1
                      WHEN common.match_key(mo.name) LIKE (SELECT key FROM q) || '%' THEN 2
                      ELSE 3 END
            FROM catalog.molecule mo
            JOIN catalog.medicine_ingredient i ON i.molecule_id = mo.id
           WHERE common.match_key(mo.name) LIKE '%' || (SELECT key FROM q) || '%'),
      best AS (SELECT id, min(rank) AS rank FROM hit GROUP BY id)
      """
          + COLUMNS
          +
          """
            FROM best
            JOIN catalog.medicine m ON m.id = best.id
            LEFT JOIN ref.dosage_form f ON f.code = m.dosage_form
           WHERE m.status = 'active'
           ORDER BY best.rank, length(m.display_name), m.display_name, m.id
           LIMIT :limit
          """;

  private static final String BY_IDS =
      COLUMNS
          +
          """
            FROM catalog.medicine m
            LEFT JOIN ref.dosage_form f ON f.code = m.dosage_form
           WHERE m.id IN (:ids)
          """;

  private final JdbcClient jdbc;

  /**
   * Finds orderable medicines whose brand name, other name or generic name contains the text's key,
   * best match first.
   *
   * @param text what the patient typed; the database makes the key, so both sides agree
   * @param limit the most results
   * @return the medicines, best first
   */
  public List<MedicineResponse> search(String text, int limit) {
    return jdbc.sql(SEARCH)
        .param("text", text)
        .param("limit", limit)
        .query(MedicineSearchRepository::toResponse)
        .list();
  }

  /**
   * Reads medicines by id, whatever their status: a patient may still take one that is no longer
   * sold.
   *
   * @param ids the medicines; not empty
   * @return the medicines found, in no order
   */
  public List<MedicineResponse> findByIds(Collection<UUID> ids) {
    return jdbc.sql(BY_IDS).param("ids", ids).query(MedicineSearchRepository::toResponse).list();
  }

  private static MedicineResponse toResponse(ResultSet rs, int row) throws SQLException {
    return new MedicineResponse(
        rs.getObject("id", UUID.class),
        rs.getString("display_name"),
        rs.getString("brand_name"),
        rs.getString("manufacturer"),
        rs.getString("dosage_form"),
        rs.getString("dosage_form_name"),
        rs.getString("strength_text"),
        strings(rs.getArray("ingredients")),
        rs.getBoolean("rx_required"));
  }

  private static List<String> strings(Array array) throws SQLException {
    if (array == null) {
      return List.of();
    }
    try {
      return Arrays.stream((Object[]) array.getArray()).map(String.class::cast).toList();
    } finally {
      array.free();
    }
  }
}
