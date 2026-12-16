/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Comparator;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.metamodel.EntityType;

import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

import com.healthram.support.SecurityIntegrationTest;

/**
 * Checks every JPA entity against the real schema (the SQL scripts plus sample data).
 *
 * <p>The application does not let Hibernate create or validate the schema ({@code ddl-auto: none}):
 * Hibernate's validation does not understand PostgreSQL enums, {@code citext} or {@code inet} well.
 * Instead this test reads rows of every entity, which fails if a table or column is missing,
 * misnamed or of a type the mapping cannot read, for example an enum label without a Java constant.
 */
class EntityMappingTest extends SecurityIntegrationTest {

  /** Entities whose tables or views have no rows in the sample data. */
  private static final List<String> MAY_BE_EMPTY =
      List.of(
          "AbdmConsentArtefact",
          "PatientStatusHistory",
          "FhirMapping",
          "AccountPersona",
          "DeviceSignIn",
          "SupportContact",
          "AppAttestKey",
          "SupportCallback",
          "SupportCallbackAttempt",
          "NotificationPreference",
          "DataRequest");

  @Autowired private EntityManager entityManager;
  @Autowired private TransactionTemplate transactionTemplate;

  @Test
  @DisplayName("every entity reads all rows of its table or view")
  void everyEntityReadsItsRows() {
    var entities =
        entityManager.getMetamodel().getEntities().stream()
            .sorted(Comparator.comparing(EntityType::getName))
            .toList();
    assertThat(entities).hasSizeGreaterThanOrEqualTo(37);

    var softly = new SoftAssertions();
    for (var entity : entities) {
      try {
        var rows =
            transactionTemplate.execute(
                tx ->
                    entityManager
                        .createQuery("select e from " + entity.getName() + " e")
                        .getResultList());
        if (!MAY_BE_EMPTY.contains(entity.getName())) {
          softly.assertThat(rows).as(entity.getName() + " rows").isNotEmpty();
        }
      } catch (RuntimeException e) {
        softly.fail(entity.getName() + ": " + rootMessage(e));
      }
    }
    softly.assertAll();
  }

  private static String rootMessage(Throwable e) {
    var root = e;
    while (root.getCause() != null) {
      root = root.getCause();
    }
    return root.getMessage();
  }
}
