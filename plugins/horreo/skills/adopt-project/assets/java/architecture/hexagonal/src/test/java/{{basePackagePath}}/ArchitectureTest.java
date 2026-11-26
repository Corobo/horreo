package {{basePackage}};

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Architecture rules of the hexagonal base. Add-ons append their own rules to this class.
 */
@AnalyzeClasses(packages = "{{basePackage}}", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String DOMAIN = "{{domainPackage}}..";
    private static final String APPLICATION = "{{applicationPackage}}..";
    private static final String USE_CASES = "{{useCasePackage}}..";
    private static final String ADAPTERS_IN = "{{adapterInPackage}}..";
    private static final String ADAPTERS_OUT = "{{adapterOutPackage}}..";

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
}
