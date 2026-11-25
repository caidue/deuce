package io.github.caidue.deuce.gateway;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.junit.ArchTests;
import io.github.caidue.deuce.testsupport.DeuceArchitectureRules;

@AnalyzeClasses(packages = "io.github.caidue.deuce.gateway", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchTests rules = ArchTests.in(DeuceArchitectureRules.class);
}
