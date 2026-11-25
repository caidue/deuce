package io.github.caidue.deuce.testsupport;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Architecture fitness functions shared by all services.
 *
 * <p>Each service is split into {@code api} (inbound adapters), {@code application} (use cases, sagas),
 * {@code domain} (framework-free model) and {@code infrastructure} (outbound adapters).
 * Rules allow empty layers so they hold from the first commit on.
 */
public final class DeuceArchitectureRules {

    @ArchTest
    public static final ArchRule DOMAIN_IS_FRAMEWORK_FREE = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "jakarta.persistence..", "org.apache.kafka..",
                    "io.temporal..", "org.redisson..")
            .allowEmptyShould(true)
            .because("the domain model must stay testable without infrastructure");

    @ArchTest
    public static final ArchRule LAYERS = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .withOptionalLayers(true)
            .layer("Api").definedBy("..api..")
            .layer("Application").definedBy("..application..")
            .layer("Domain").definedBy("..domain..")
            .layer("Infrastructure").definedBy("..infrastructure..")
            .whereLayer("Api").mayNotBeAccessedByAnyLayer()
            .whereLayer("Application").mayOnlyBeAccessedByLayers("Api", "Infrastructure")
            .whereLayer("Infrastructure").mayNotBeAccessedByAnyLayer();

    @ArchTest
    public static final ArchRule NO_CYCLES = slices()
            .matching("io.github.caidue.deuce.(*).(*)..")
            .should().beFreeOfCycles()
            .allowEmptyShould(true);

    private DeuceArchitectureRules() {
    }
}
