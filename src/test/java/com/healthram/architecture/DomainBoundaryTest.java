/* Copyright (C) 2026 HealthRam – All rights reserved. */
package com.healthram.architecture;

import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition;

/**
 * Keeps each package under {@code com.healthram.domain} splittable into its own microservice.
 *
 * <p>A domain may use another domain only through its public API: the {@code service} interfaces,
 * {@code dto} records and {@code enums}. Entities, repositories, mappers and service
 * implementations are private to their domain, because none of them can cross a network boundary.
 */
class DomainBoundaryTest {

  private static final JavaClasses CLASSES =
      new ClassFileImporter()
          .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
          .importPackages("com.healthram");

  private static final Pattern DOMAIN =
      Pattern.compile("^com\\.healthram\\.domain\\.([a-z]+)(\\..*)?$");

  private static final Pattern INTERNAL_PACKAGE =
      Pattern.compile("\\.(entity|repository|mapper|security|service\\.impl)(\\..*)?$");

  @Test
  void domainsUseOnlyPublicApiOfOtherDomains() {
    ArchRule rule =
        ArchRuleDefinition.classes()
            .that()
            .resideInAPackage("com.healthram.domain..")
            .should(notDependOnInternalsOfOtherDomains())
            .because(
                "cross-domain calls must go through service interfaces and DTOs so a domain can be"
                    + " extracted into its own microservice");
    rule.check(CLASSES);
  }

  @Test
  void domainsHaveNoCycles() {
    ArchRule rule =
        slices()
            .matching("com.healthram.domain.(*)..")
            .should()
            .beFreeOfCycles()
            .because("cyclic domains cannot be deployed as independent services");
    rule.check(CLASSES);
  }

  private static ArchCondition<JavaClass> notDependOnInternalsOfOtherDomains() {
    return new ArchCondition<>("not depend on internals of other domains") {
      @Override
      public void check(JavaClass origin, ConditionEvents events) {
        var originDomain = domainOf(origin.getPackageName());
        for (Dependency dependency : origin.getDirectDependenciesFromSelf()) {
          var targetPackage = dependency.getTargetClass().getPackageName();
          var targetDomain = domainOf(targetPackage);
          if (targetDomain == null || targetDomain.equals(originDomain)) {
            continue;
          }
          if (INTERNAL_PACKAGE.matcher(targetPackage).find()) {
            events.add(SimpleConditionEvent.violated(dependency, dependency.getDescription()));
          }
        }
      }
    };
  }

  private static String domainOf(String packageName) {
    Matcher matcher = DOMAIN.matcher(packageName);
    return matcher.matches() ? matcher.group(1) : null;
  }
}
