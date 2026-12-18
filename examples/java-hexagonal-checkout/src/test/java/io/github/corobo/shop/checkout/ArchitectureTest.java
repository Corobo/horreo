package io.github.corobo.shop.checkout;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Architecture rules of the hexagonal base. Add-ons append their own rules to this class.
 */
@AnalyzeClasses(packages = "io.github.corobo.shop.checkout", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String DOMAIN = "io.github.corobo.shop.checkout.domain..";
    private static final String APPLICATION = "io.github.corobo.shop.checkout.application..";
    private static final String USE_CASES = "io.github.corobo.shop.checkout.application.usecase..";
    private static final String ADAPTERS_IN = "io.github.corobo.shop.checkout.infrastructure.adapter.in..";
    private static final String ADAPTERS_OUT = "io.github.corobo.shop.checkout.infrastructure.adapter.out..";
    private static final String PERSISTENCE_ADAPTER = "io.github.corobo.shop.checkout.infrastructure.adapter.out.persistence..";
    private static final String REST_ADAPTER = "io.github.corobo.shop.checkout.infrastructure.adapter.in.rest..";
    private static final String MESSAGING_IN = "io.github.corobo.shop.checkout.infrastructure.adapter.in.messaging..";
    private static final String MESSAGING_OUT = "io.github.corobo.shop.checkout.infrastructure.adapter.out.messaging..";
    private static final String EVENT_STORE = "io.github.corobo.shop.checkout.infrastructure.adapter.out.eventstore..";
    private static final String CONFIG = "io.github.corobo.shop.checkout.infrastructure.config..";
    private static final String COMMAND_SIDE_IN = "io.github.corobo.shop.checkout.application.port.in.command..";
    private static final String QUERY_SIDE_IN = "io.github.corobo.shop.checkout.application.port.in.query..";
    private static final String COMMAND_HANDLERS = "io.github.corobo.shop.checkout.application.usecase.command..";
    private static final String QUERY_HANDLERS = "io.github.corobo.shop.checkout.application.usecase.query..";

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
    static final ArchRule command_handlers_do_not_depend_on_the_query_side =
            noClasses().that().resideInAPackage(COMMAND_HANDLERS)
                    .should().dependOnClassesThat().resideInAnyPackage(QUERY_SIDE_IN, QUERY_HANDLERS)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule query_handlers_do_not_depend_on_the_command_side =
            noClasses().that().resideInAPackage(QUERY_HANDLERS)
                    .should().dependOnClassesThat().resideInAnyPackage(COMMAND_SIDE_IN, COMMAND_HANDLERS)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule query_ports_expose_only_views_and_jdk_types =
            classes().that().resideInAPackage(QUERY_SIDE_IN)
                    .should().onlyDependOnClassesThat().resideInAnyPackage(QUERY_SIDE_IN, "java..")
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
    static final ArchRule broker_apis_are_only_used_by_the_messaging_adapters =
            noClasses().that().resideOutsideOfPackages(MESSAGING_IN, MESSAGING_OUT, CONFIG)
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework.kafka..", "org.apache.kafka..",
                            "org.springframework.amqp..", "com.rabbitmq..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule the_outbox_is_only_used_by_the_outbound_messaging_adapter =
            noClasses().that().resideOutsideOfPackage(MESSAGING_OUT)
                    .should().dependOnClassesThat().resideInAPackage(MESSAGING_OUT)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule the_inbox_is_only_used_by_the_inbound_messaging_adapter =
            noClasses().that().resideOutsideOfPackages(MESSAGING_IN, CONFIG)
                    .should().dependOnClassesThat().resideInAPackage(MESSAGING_IN)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule the_event_store_is_only_used_by_the_persistence_adapter =
            noClasses().that().resideOutsideOfPackages(EVENT_STORE, PERSISTENCE_ADAPTER)
                    .should().dependOnClassesThat().resideInAPackage(EVENT_STORE)
                    .allowEmptyShould(true);
}
