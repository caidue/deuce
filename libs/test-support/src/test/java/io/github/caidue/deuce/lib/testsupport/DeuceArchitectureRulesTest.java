package io.github.caidue.deuce.lib.testsupport;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.EvaluationResult;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** The rules accept the reference hexagon in {@code fixtures.good} and catch every violation in {@code fixtures.bad}. */
class DeuceArchitectureRulesTest {

    private static final String FIXTURES = "io.github.caidue.deuce.lib.testsupport.fixtures";

    @TestFactory
    Stream<DynamicTest> referenceHexagonPassesEveryRule() {
        JavaClasses good = new ClassFileImporter().importPackages(FIXTURES + ".good");
        return allRules().map(rule -> DynamicTest.dynamicTest(rule.getDescription(), () -> {
            EvaluationResult result = rule.evaluate(good);
            assertFalse(result.hasViolation(), () -> result.getFailureReport().toString());
        }));
    }

    static Stream<Arguments> violations() {
        return Stream.of(
                Arguments.of("usecasecallsusecase", DeuceArchitectureRules.APPLICATION_SERVICES_DO_NOT_CALL_EACH_OTHER),
                Arguments.of("endpointcallstwo", DeuceArchitectureRules.EACH_ENDPOINT_CALLS_ONE_APPLICATION_SERVICE),
                Arguments.of("endpointskipsusecase", DeuceArchitectureRules.EACH_ENDPOINT_CALLS_ONE_APPLICATION_SERVICE),
                Arguments.of("endpointskipsusecase", DeuceArchitectureRules.INBOUND_ADAPTERS_GO_THROUGH_APPLICATION_SERVICES),
                Arguments.of("usecasewithtwomethods", DeuceArchitectureRules.USE_CASES_HANDLE_THEIR_OWN_COMMAND),
                Arguments.of("usecasewrongcommand", DeuceArchitectureRules.USE_CASES_HANDLE_THEIR_OWN_COMMAND),
                Arguments.of("queryusesdomain", DeuceArchitectureRules.QUERY_SIDE_BYPASSES_THE_DOMAIN),
                Arguments.of("commandusesqueryside", DeuceArchitectureRules.COMMAND_SIDE_DOES_NOT_USE_QUERY_SIDE),
                Arguments.of("frameworkindomain", DeuceArchitectureRules.DOMAIN_IS_PLAIN_JAVA),
                Arguments.of("domainusesapplication", DeuceArchitectureRules.HEXAGONAL_ARCHITECTURE),
                Arguments.of("commandisclass", DeuceArchitectureRules.COMMANDS_AND_QUERIES_ARE_RECORDS),
                Arguments.of("applicationusesframework", DeuceArchitectureRules.APPLICATION_USES_ONLY_STANDARD_APIS),
                Arguments.of("outboundcallsusecase", DeuceArchitectureRules.APPLICATION_SERVICES_ARE_CALLED_ONLY_BY_INBOUND_ADAPTERS),
                Arguments.of("endpointviainterface", DeuceArchitectureRules.EACH_ENDPOINT_CALLS_ONE_APPLICATION_SERVICE),
                Arguments.of("contractoutsideadapter", DeuceArchitectureRules.CONTRACT_CLASSES_STAY_IN_ADAPTERS),
                Arguments.of("cycle", DeuceArchitectureRules.NO_CYCLES));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("violations")
    void ruleCatchesViolation(String fixture, ArchRule rule) {
        JavaClasses bad = new ClassFileImporter().importPackages(FIXTURES + ".bad." + fixture);
        assertTrue(rule.evaluate(bad).hasViolation(), () -> "expected a violation of: " + rule.getDescription());
    }

    private static Stream<ArchRule> allRules() {
        return Arrays.stream(DeuceArchitectureRules.class.getFields())
                .filter(field -> Modifier.isStatic(field.getModifiers()) && ArchRule.class.isAssignableFrom(field.getType()))
                .map(DeuceArchitectureRulesTest::read);
    }

    private static ArchRule read(Field field) {
        try {
            return (ArchRule) field.get(null);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
}
