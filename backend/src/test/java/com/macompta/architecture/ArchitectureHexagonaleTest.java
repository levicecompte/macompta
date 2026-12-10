package com.macompta.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Garde-fous de l'architecture hexagonale : les dépendances pointent toujours
 * vers le centre (infrastructure -> application -> domaine), jamais l'inverse.
 */
@AnalyzeClasses(packages = "com.macompta", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureHexagonaleTest {

    private static final String[] FRAMEWORKS = {
            "org.springframework..", "jakarta..", "org.hibernate..", "tools.jackson..", "com.fasterxml.jackson.."};

    @ArchTest
    static final ArchRule le_domaine_ne_depend_que_de_lui_meme = noClasses()
            .that().resideInAPackage("com.macompta.domain..")
            .should().dependOnClassesThat().resideInAnyPackage("com.macompta.application..", "com.macompta.infrastructure..")
            .orShould().dependOnClassesThat().resideInAnyPackage(FRAMEWORKS);

    @ArchTest
    static final ArchRule l_application_ignore_l_infrastructure_et_les_frameworks = noClasses()
            .that().resideInAPackage("com.macompta.application..")
            .should().dependOnClassesThat().resideInAPackage("com.macompta.infrastructure..")
            .orShould().dependOnClassesThat().resideInAnyPackage(FRAMEWORKS);

    @ArchTest
    static final ArchRule les_adaptateurs_entrants_passent_par_les_ports = noClasses()
            .that().resideInAPackage("com.macompta.infrastructure.adapter.in..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "com.macompta.application.service..", "com.macompta.infrastructure.adapter.out..");

    @ArchTest
    static final ArchRule les_adaptateurs_sortants_ignorent_les_entrants = noClasses()
            .that().resideInAPackage("com.macompta.infrastructure.adapter.out..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "com.macompta.application.service..", "com.macompta.infrastructure.adapter.in..");
}
