package io.github.caidue.deuce.lib.testsupport;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.CompositeArchRule;

/**
 * Boundaries between services and shared libraries (ADR 0008). Use with {@link ModuleClasses}, so the rules
 * see every class of the module, not only those in the expected package.
 *
 * <ul>
 *   <li>Service code lives in {@code io.github.caidue.deuce.<service>..}.</li>
 *   <li>Library code lives in {@code io.github.caidue.deuce.lib..}.</li>
 * </ul>
 */
public final class BoundaryRules {

    static final String ROOT = "io.github.caidue.deuce";

    private BoundaryRules() {}

    /** All rules for one service module, e.g. {@code BoundaryRules.service("booking")}. */
    public static ArchRule service(String service) {
        return service(ROOT, service);
    }

    /** All rules for a shared library module. */
    public static ArchRule library() {
        return library(ROOT);
    }

    static ArchRule service(String root, String service) {
        String own = root + "." + service + "..";
        String libs = root + ".lib..";
        return CompositeArchRule
                .of(classes().should().resideInAPackage(own)
                        .because("a service module contains only its own code, never classes copied from another service"))
                .and(noClasses().should().dependOnClassesThat(otherCodeOfTheProject("are code of another service", root, own, libs))
                        .because("services talk over REST, Kafka or Temporal, never through each other's classes"));
    }

    static ArchRule library(String root) {
        String libs = root + ".lib..";
        return CompositeArchRule
                .of(classes().should().resideInAPackage(libs)
                        .because("shared libraries live in their own namespace"))
                .and(noClasses().should().resideInAnyPackage("..domain..", "..application..")
                        .because("shared libraries are technical; a shared domain model (shared kernel) is not allowed"))
                .and(noClasses().should().dependOnClassesThat(otherCodeOfTheProject("are code of a service", root, libs))
                        .because("a library never knows the services that use it"));
    }

    private static DescribedPredicate<JavaClass> otherCodeOfTheProject(String description, String root, String... allowed) {
        return resideInAPackage(root + "..").and(not(resideInAnyPackage(allowed)))
                .as(description);
    }
}
