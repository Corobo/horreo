package io.github.corobo.shop.inventory;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Architecture rules of the hexagonal base. Add-ons append their own rules to this class.
 */
@AnalyzeClasses(packages = "io.github.corobo.shop.inventory", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String DOMAIN = "io.github.corobo.shop.inventory.domain..";
    private static final String APPLICATION = "io.github.corobo.shop.inventory.application..";
    private static final String USE_CASES = "io.github.corobo.shop.inventory.application.usecase..";
    private static final String ADAPTERS_IN = "io.github.corobo.shop.inventory.infrastructure.adapter.in..";
    private static final String ADAPTERS_OUT = "io.github.corobo.shop.inventory.infrastructure.adapter.out..";
    private static final String REST_ADAPTER = "io.github.corobo.shop.inventory.infrastructure.adapter.in.rest..";
    private static final String PERSISTENCE_ADAPTER = "io.github.corobo.shop.inventory.infrastructure.adapter.out.persistence..";
    private static final String CONFIG = "io.github.corobo.shop.inventory.infrastructure.config..";

    @ArchTest
    static final ArchRule domain_depends_only_on_itself_and_the_jdk =
            classes().that().resideInAPackage(DOMAIN)
                    .should().onlyDependOnClassesThat().resideInAnyPackage(DOMAIN, "java..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule application_depends_only_on_the_domain_and_the_jdk =
            classes().that().resideInAPackage(APPLICATION)
                    .should().onlyDependOnClassesThat().resideInAnyPackage(APPLICATION, DOMAIN, "java..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule adapters_call_ports_not_use_case_classes =
            noClasses().that().resideInAnyPackage(ADAPTERS_IN, ADAPTERS_OUT)
                    .should().dependOnClassesThat().resideInAPackage(USE_CASES)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule inbound_adapters_do_not_depend_on_outbound_adapters =
            noClasses().that().resideInAPackage(ADAPTERS_IN)
                    .should().dependOnClassesThat().resideInAPackage(ADAPTERS_OUT)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule outbound_adapters_do_not_depend_on_inbound_adapters =
            noClasses().that().resideInAPackage(ADAPTERS_OUT)
                    .should().dependOnClassesThat().resideInAPackage(ADAPTERS_IN)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule jpa_is_only_used_by_the_persistence_adapter =
            noClasses().that().resideOutsideOfPackages(PERSISTENCE_ADAPTER, CONFIG)
                    .should().dependOnClassesThat().resideInAnyPackage("jakarta.persistence..", "org.springframework.data..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule the_http_model_is_only_used_by_the_rest_adapter =
            noClasses().that().resideOutsideOfPackage(REST_ADAPTER)
                    .should().dependOnClassesThat().resideInAPackage(REST_ADAPTER)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule spring_web_is_only_used_by_the_rest_adapter =
            noClasses().that().resideOutsideOfPackages(REST_ADAPTER, CONFIG)
                    .should().dependOnClassesThat().resideInAPackage("org.springframework.web..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule spring_security_is_only_used_by_the_rest_adapter_and_configuration =
            noClasses().that().resideOutsideOfPackages(REST_ADAPTER, CONFIG)
                    .should().dependOnClassesThat().resideInAPackage("org.springframework.security..")
                    .allowEmptyShould(true);
}
