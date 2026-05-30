// ApplicationOps Engine — Semantic Supply-Demand Matching Platform
// Copyright (c) 2026 Skander Ben Abdelmalak | bentech.app
// Lizenziert unter AGPLv3. Kommerzielle Lizenzierung: licensing@bentech.app

package bentech.app.applicationops.core;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.*;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.*;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.*;

/**
 * ArchUnit DDD Layer Tests — enforces clean architecture.
 *
 */
@DisplayName("DDD Architecture Rules")
class DddArchitectureTest {

  private static final JavaClasses classes =
    new ClassFileImporter().importPackages("bentech.app.applicationops");

  @Test
  @DisplayName("Core has no dependency on API or Integration")
  void coreDoesNotDependOnApiOrIntegration() {
    noClasses()
      .that()
      .resideInAPackage("bentech.app.applicationops.core..")
      .should()
      .dependOnClassesThat()
      .resideInAPackage("bentech.app.applicationops.api..")
      .orShould()
      .dependOnClassesThat()
      .resideInAPackage("bentech.app.applicationops.integration..")
      .check(classes);
  }

  @Test
  @DisplayName("API layer only depends on Core + frameworks")
  void apiOnlyDependsOnCore() {
    classes()
      .that()
      .resideInAPackage("bentech.app.applicationops.api..")
      .should()
      .onlyDependOnClassesThat()
      .resideInAnyPackage(
        "bentech.app.applicationops.core..",
        "bentech.app.applicationops.api..",
        "java..",
        "jakarta..",
        "org.springframework..",
        "org.slf4j..",
        "com.fasterxml..",
        "org.springaicommunity.."
      )
      .allowEmptyShould(true)
      .check(classes);
  }

  @Test
  @DisplayName("No cycles between top-level packages")
  void noCycles() {
    slices()
      .matching("bentech.app.applicationops.(*)..")
      .should()
      .beFreeOfCycles()
      .check(classes);
  }

  @Test
  @DisplayName("All *Service classes are in core (service or ai package)")
  void servicesInServiceOrAiPackage() {
    classes()
      .that()
      .haveSimpleNameEndingWith("Service")
      .should()
      .resideInAnyPackage(
        "bentech.app.applicationops.core.service..",
        "bentech.app.applicationops.core.ai.."
      )
      .check(classes);
  }

  @Test
  @DisplayName("No core classes depend on integration module")
  void coreDoesNotDependOnIntegration() {
    noClasses()
      .that()
      .resideInAPackage("bentech.app.applicationops.core..")
      .should()
      .dependOnClassesThat()
      .resideInAPackage("bentech.app.applicationops.integration..")
      .check(classes);
  }
}
