package {{basePackage}};

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Architecture rules of the layered base. Add-ons append their own rules to this class.
 */
@AnalyzeClasses(packages = "{{basePackage}}", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String CONTROLLER = "{{basePackage}}.controller..";
    private static final String SERVICE = "{{basePackage}}.service..";
    private static final String REPOSITORY = "{{basePackage}}.repository..";
    private static final String MODEL = "{{basePackage}}.model..";
    private static final String DTO = "{{basePackage}}.dto..";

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
}
