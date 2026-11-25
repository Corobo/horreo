package io.github.corobo.shop.inventory;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.springframework.data.repository.Repository;

/**
 * Architecture rules of the vertical-slice base. Add-ons append their own rules to this class.
 */
@AnalyzeClasses(packages = "io.github.corobo.shop.inventory", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String ROOT = "io.github.corobo.shop.inventory";
    private static final String FEATURES = "io.github.corobo.shop.inventory.features..";
    private static final String SHARED = "io.github.corobo.shop.inventory.shared..";
    private static final String HTTP_API = "io.github.corobo.shop.inventory.shared.api..";
    private static final String WEB = "io.github.corobo.shop.inventory.shared.web..";
    private static final String MESSAGING = "io.github.corobo.shop.inventory.shared.messaging..";

    @ArchTest
    static final ArchRule features_do_not_depend_on_each_other =
            slices().matching("io.github.corobo.shop.inventory.features.(*)..")
                    .should().notDependOnEachOther()
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule shared_code_does_not_depend_on_features =
            noClasses().that().resideInAPackage(SHARED)
                    .should().dependOnClassesThat().resideInAPackage(FEATURES)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule code_lives_in_a_feature_or_in_shared =
            classes().that().resideOutsideOfPackages(FEATURES, SHARED)
                    .should().resideInAPackage(ROOT)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule endpoints_do_not_access_data =
            noClasses().that().haveSimpleNameEndingWith("Endpoint")
                    .should().dependOnClassesThat().areAssignableTo(Repository.class)
                    .orShould().dependOnClassesThat().resideInAPackage("jakarta.persistence..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule the_http_model_is_only_used_by_endpoints =
            noClasses().that().resideOutsideOfPackage(HTTP_API).and().haveSimpleNameNotEndingWith("Endpoint")
                    .should().dependOnClassesThat().resideInAPackage(HTTP_API)
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule spring_web_is_only_used_by_endpoints =
            noClasses().that().resideOutsideOfPackages(HTTP_API, WEB).and().haveSimpleNameNotEndingWith("Endpoint")
                    .should().dependOnClassesThat().resideInAPackage("org.springframework.web..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule broker_apis_are_only_used_by_listeners_and_shared_messaging =
            noClasses().that().resideOutsideOfPackage(MESSAGING).and().haveSimpleNameNotEndingWith("Listener")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework.kafka..", "org.apache.kafka..",
                            "org.springframework.amqp..", "com.rabbitmq..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule the_inbox_is_only_used_by_listeners =
            noClasses().that().resideOutsideOfPackage(MESSAGING).and().haveSimpleNameNotEndingWith("Listener")
                    .should().dependOnClassesThat().haveFullyQualifiedName("io.github.corobo.shop.inventory.shared.messaging.Inbox")
                    .allowEmptyShould(true);
}
