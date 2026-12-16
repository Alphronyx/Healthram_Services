/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.healthram.support.SecurityIntegrationTest;

/** The placeholder allergen list for screen 1.10 (18_allergen_starter_list.sql). */
class AllergenStarterListTest extends SecurityIntegrationTest {

  /** The search screen 1.10 will run: name or alias, anywhere in the word, any case. */
  private List<String> search(String kinds, String text) {
    return jdbc.sql(
            """
            SELECT DISTINCT a.name
              FROM ref.allergen a
              LEFT JOIN ref.allergen_alias x ON x.allergen_id = a.id
             WHERE a.kind = ANY (string_to_array(?, ','))
               AND (a.name ILIKE '%' || ? || '%' OR x.alias ILIKE '%' || ? || '%')
             ORDER BY a.name
            """)
        .params(kinds, text, text)
        .query(String.class)
        .list();
  }

  @Test
  @DisplayName("the mock's searches find the right entries by everyday names")
  void everydayNames() {
    assertThat(search("drug_class,drug", "peni")).containsExactly("Penicillin V", "Penicillins");
    assertThat(search("drug_class,drug", "sulfa")).contains("Sulfonamides", "Co-trimoxazole");
    assertThat(search("drug_class,drug", "crocin")).containsExactly("Paracetamol");
    assertThat(search("food", "lac")).containsExactly("Lactose");
    assertThat(search("food", "moongphali")).containsExactly("Peanuts");
    assertThat(search("food", "दूध")).containsExactly("Milk");
    assertThat(search("other", "hair")).containsExactly("Hair dye (PPD)");
    assertThat(search("food", "peni")).as("tabs filter by kind").isEmpty();
  }

  @Test
  @DisplayName("every new entry is a placeholder until the pharmacy team confirms it")
  void placeholders() {
    var unconfirmed =
        jdbc.sql("SELECT count(*) FROM ref.allergen WHERE NOT is_confirmed")
            .query(Long.class)
            .single();
    assertThat(unconfirmed).isGreaterThanOrEqualTo(40);
    var drugsWithoutAtc =
        jdbc.sql(
                "SELECT count(*) FROM ref.allergen WHERE kind IN ('drug', 'drug_class')"
                    + " AND atc_code IS NULL")
            .query(Long.class)
            .single();
    assertThat(drugsWithoutAtc).as("every medicine entry can be matched by ATC").isZero();
  }
}
