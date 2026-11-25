package io.github.caidue.deuce.lib.testsupport;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** test-support follows the library rules it defines. */
@AnalyzeClasses(locations = ModuleClasses.class)
class LibraryArchitectureTest {

    @ArchTest
    static final ArchRule boundaries = BoundaryRules.library();
}
