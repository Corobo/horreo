package io.github.corobo.shop.catalog;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Architecture rules of the layered base. Add-ons append their own rules to this class.
 */
@AnalyzeClasses(packages = "io.github.corobo.shop.catalog", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String CONTROLLER = "io.github.corobo.shop.catalog.controller..";
    private static final String SERVICE = "io.github.corobo.shop.catalog.service..";
    private static final String REPOSITORY = "io.github.corobo.shop.catalog.repository..";
    private static final String MODEL = "io.github.corobo.shop.catalog.model..";
    private static final String DTO = "io.github.corobo.shop.catalog.dto..";
    private static final String CONFIG = "io.github.corobo.shop.catalog.config..";

    @ArchTest
    static final ArchRule layers_are_only_accessed_from_the_layer_above =
            layeredArchitecture()
                    .consideringOnlyDependenciesInLayers()
                    .optionalLayer("Controller").definedBy(CONTROLLER)
                    .optionalLayer("Service").definedBy(SERVICE)
                    .optionalLayer("Repository").definedBy(REPOSITORY)
                    .whereLayer("Controller").mayNotBeAccessedByAnyLayer()
                    .whereLayer("Service").mayOnlyBeAccessedByLayers("Controller")
                    .whereLayer("Repository").mayOnlyBeAccessedByLayers("Service");

    @ArchTest
    static final ArchRule model_does_not_depend_on_other_layers =
            noClasses().that().resideInAPackage(MODEL)
                    .should().dependOnClassesThat().resideInAnyPackage(CONTROLLER, SERVICE, REPOSITORY, DTO)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule repositories_do_not_know_transport_types =
            noClasses().that().resideInAPackage(REPOSITORY)
                    .should().dependOnClassesThat().resideInAPackage(DTO)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule jpa_is_only_used_by_the_model_and_the_repositories =
            noClasses().that().resideOutsideOfPackages(MODEL, REPOSITORY, CONFIG)
                    .should().dependOnClassesThat().resideInAPackage("jakarta.persistence..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule spring_data_is_only_used_by_the_repositories =
            noClasses().that().resideOutsideOfPackages(REPOSITORY, CONFIG)
                    .should().dependOnClassesThat().resideInAPackage("org.springframework.data..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule spring_web_is_only_used_by_the_controllers =
            noClasses().that().resideOutsideOfPackages(CONTROLLER, CONFIG)
                    .should().dependOnClassesThat().resideInAPackage("org.springframework.web..")
                    .allowEmptyShould(true);
}
