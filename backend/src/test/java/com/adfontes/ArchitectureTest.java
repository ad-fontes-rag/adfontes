package com.adfontes;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.List;
import org.junit.jupiter.api.Test;

class ArchitectureTest {
  @Test
  void boundaries() {
    var classes =
        new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.adfontes");
    var features = List.of("ingestion", "retrieval", "generation", "conversation");
    for (String feature : features) {
      String base = "com.adfontes." + feature;
      for (String other : features) {
        if (!other.equals(feature)) {
          noClasses()
              .that()
              .resideInAPackage(base + "..")
              .should()
              .dependOnClassesThat()
              .resideInAPackage("com.adfontes." + other + "..")
              .allowEmptyShould(true)
              .check(classes);
        }
      }
      noClasses()
          .that()
          .resideInAPackage(base + ".domain..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage("..application..", "..adapter..", "..configuration..")
          .allowEmptyShould(true)
          .check(classes);
    }
    noClasses()
        .that()
        .resideInAnyPackage("..domain..", "..application.port..")
        .should()
        .dependOnClassesThat()
        .resideOutsideOfPackages(
            "java.lang..",
            "java.util..",
            "java.time..",
            "java.math..",
            "..domain..",
            "..application.port..",
            "..application.dto..",
            "..shared.exception..")
        .allowEmptyShould(true)
        .check(classes);
    noClasses()
        .that()
        .resideInAnyPackage("..application..", "..adapter.in..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage("..adapter.out..", "..configuration..")
        .allowEmptyShould(true)
        .check(classes);
    noClasses()
        .that()
        .resideInAnyPackage("..application..", "..adapter.out..")
        .should()
        .dependOnClassesThat()
        .resideInAnyPackage("..adapter.in..")
        .allowEmptyShould(true)
        .check(classes);
    slices()
        .matching("com.adfontes.(**)")
        .should()
        .beFreeOfCycles()
        .allowEmptyShould(true)
        .check(classes);
  }
}
