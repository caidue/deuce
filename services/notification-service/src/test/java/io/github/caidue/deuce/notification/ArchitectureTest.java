package io.github.caidue.deuce.notification;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.junit.ArchTests;
import com.tngtech.archunit.lang.ArchRule;
import io.github.caidue.deuce.lib.testsupport.BoundaryRules;
import io.github.caidue.deuce.lib.testsupport.DeuceArchitectureRules;
import io.github.caidue.deuce.lib.testsupport.ModuleClasses;

@AnalyzeClasses(locations = ModuleClasses.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule boundaries = BoundaryRules.service("notification");

    @ArchTest
    static final ArchTests hexagon = ArchTests.in(DeuceArchitectureRules.class);
}
