package io.github.caidue.deuce.lib.testsupport;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.EvaluationResult;
import org.junit.jupiter.api.Test;

/** Each scenario in {@code fixtures.boundary.<scenario>} has its own root with services and a {@code lib} package. */
class BoundaryRulesTest {

    private static final String FIXTURES = "io.github.caidue.deuce.lib.testsupport.fixtures.boundary.";

    @Test
    void serviceUsingAnAllowedLibraryPasses() {
        String root = FIXTURES + "clean";
        assertPasses(BoundaryRules.service(root, "booking").evaluate(classesIn(root + ".booking")));
    }

    @Test
    void technicalLibraryPasses() {
        String root = FIXTURES + "clean";
        assertPasses(BoundaryRules.library(root).evaluate(classesIn(root + ".lib")));
    }

    @Test
    void serviceUsingAnotherServicesClassFails() {
        String root = FIXTURES + "crossing";
        assertTrue(BoundaryRules.service(root, "booking").evaluate(classesIn(root + ".booking")).hasViolation());
    }

    @Test
    void classCopiedFromAnotherServiceFails() {
        String root = FIXTURES + "copied";
        JavaClasses module = classesIn(root + ".booking", root + ".player");
        assertTrue(BoundaryRules.service(root, "booking").evaluate(module).hasViolation());
    }

    @Test
    void sharedKernelInALibraryFails() {
        String root = FIXTURES + "sharedkernel";
        assertTrue(BoundaryRules.library(root).evaluate(classesIn(root + ".lib")).hasViolation());
    }

    @Test
    void libraryKnowingAServiceFails() {
        String root = FIXTURES + "libknowsservice";
        assertTrue(BoundaryRules.library(root).evaluate(classesIn(root + ".lib")).hasViolation());
    }

    private static JavaClasses classesIn(String... packages) {
        return new ClassFileImporter().importPackages(packages);
    }

    private static void assertPasses(EvaluationResult result) {
        assertFalse(result.hasViolation(), () -> result.getFailureReport().toString());
    }
}
