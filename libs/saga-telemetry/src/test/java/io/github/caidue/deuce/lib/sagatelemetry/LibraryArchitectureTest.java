package io.github.caidue.deuce.lib.sagatelemetry;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import io.github.caidue.deuce.lib.testsupport.BoundaryRules;
import io.github.caidue.deuce.lib.testsupport.ModuleClasses;

@AnalyzeClasses(locations = ModuleClasses.class)
class LibraryArchitectureTest {

    @ArchTest
    static final ArchRule boundaries = BoundaryRules.library();
}
