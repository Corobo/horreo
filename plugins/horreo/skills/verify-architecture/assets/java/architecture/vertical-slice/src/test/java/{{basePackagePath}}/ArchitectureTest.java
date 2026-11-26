package {{basePackage}};

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Architecture rules of the vertical-slice base. Add-ons append their own rules to this class.
 */
@AnalyzeClasses(packages = "{{basePackage}}", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String ROOT = "{{basePackage}}";
    private static final String FEATURES = "{{basePackage}}.features..";
    private static final String SHARED = "{{basePackage}}.shared..";

    @ArchTest
    static final ArchRule features_do_not_depend_on_each_other =
            slices().matching("{{basePackage}}.features.(*)..")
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
}
