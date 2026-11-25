package io.github.caidue.deuce.lib.testsupport;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.simpleNameEndingWith;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.onionArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Architecture fitness functions shared by all services (ADR 0006, ADR 0007).
 *
 * <p>Package layout of a service ({@code io.github.caidue.deuce.<service>}):
 *
 * <pre>
 * domain/                    aggregates, value objects, domain events: plain Java
 * application/command/       one XyzCommand (record) + one XyzUseCase per write endpoint
 * application/command/port/  outbound ports of the write side (repositories, publishers, holds)
 * application/query/         one XyzQuery (record) + one XyzQueryHandler per read endpoint
 * application/query/view/    read models returned to adapters (records shaped for the UI)
 * application/query/port/    outbound ports of the read side (views or read tables in the same database)
 * adapter/in/...             REST resources, Kafka consumers, Temporal activities
 * adapter/out/...            persistence, Redis, Kafka, REST clients
 * adapter/../contract/       classes generated from contracts/ (events, REST clients, server interfaces)
 * </pre>
 *
 * <p>Packages must be free of cycles, so ports never point back at the package of their use case:
 * shared types go into the domain (write side) or {@code application.query.view} (read side).
 *
 * <p>All rules allow empty packages, so they hold from the first commit on.
 */
public final class DeuceArchitectureRules {

    static final String DOMAIN = "..domain..";
    static final String APPLICATION = "..application..";
    static final String COMMAND_SIDE = "..application.command..";
    static final String COMMAND_PORTS = "..application.command.port..";
    static final String QUERY_SIDE = "..application.query..";
    static final String QUERY_PORTS = "..application.query.port..";
    static final String INBOUND_ADAPTERS = "..adapter.in..";
    static final String OUTBOUND_ADAPTERS = "..adapter.out..";
    static final String ADAPTERS = "..adapter..";
    static final String CONTRACTS = "..contract..";

    static final DescribedPredicate<JavaClass> COMMANDS =
            resideInAPackage(COMMAND_SIDE).and(simpleNameEndingWith("Command")).as("commands");
    static final DescribedPredicate<JavaClass> QUERIES =
            resideInAPackage(QUERY_SIDE).and(simpleNameEndingWith("Query")).as("queries");
    static final DescribedPredicate<JavaClass> USE_CASES =
            resideInAPackage(COMMAND_SIDE).and(simpleNameEndingWith("UseCase")).as("use cases");
    static final DescribedPredicate<JavaClass> QUERY_HANDLERS =
            resideInAPackage(QUERY_SIDE).and(simpleNameEndingWith("QueryHandler")).as("query handlers");
    static final DescribedPredicate<JavaClass> APPLICATION_SERVICES =
            USE_CASES.or(QUERY_HANDLERS).as("application services (use cases and query handlers)");

    static final DescribedPredicate<JavaMethod> ENTRY_POINTS = DescribedPredicate.describe(
            "are endpoints (JAX-RS resource methods, also via a generated interface, or Kafka @Incoming methods)",
            method -> !method.getModifiers().contains(JavaModifier.ABSTRACT)
                    && (isEndpoint(method) || implementsEndpoint(method)));

    private DeuceArchitectureRules() {}

    // ---- Hexagon ------------------------------------------------------------------------------

    @ArchTest
    public static final ArchRule HEXAGONAL_ARCHITECTURE = onionArchitecture()
            .domainModels(DOMAIN)
            .applicationServices(APPLICATION)
            .adapter("inbound", INBOUND_ADAPTERS)
            .adapter("outbound", OUTBOUND_ADAPTERS)
            .withOptionalLayers(true)
            .because("dependencies point inwards: adapters -> application -> domain");

    @ArchTest
    public static final ArchRule DOMAIN_IS_PLAIN_JAVA = classes()
            .that().resideInAPackage(DOMAIN)
            .should().onlyDependOnClassesThat().resideInAnyPackage("java..", DOMAIN)
            .allowEmptyShould(true)
            .because("the domain model is plain Java and testable without CDI, JPA, Kafka, Temporal or Redis");

    @ArchTest
    public static final ArchRule APPLICATION_USES_ONLY_STANDARD_APIS = classes()
            .that().resideInAPackage(APPLICATION)
            .should().onlyDependOnClassesThat().resideInAnyPackage(
                    "java..", DOMAIN, APPLICATION,
                    "jakarta.inject..", "jakarta.enterprise..", "jakarta.transaction..", "org.jboss.logging..")
            .allowEmptyShould(true)
            .because("use cases may use CDI, transactions and logging; Quarkus, Hibernate, Kafka, Temporal "
                    + "and Redis APIs belong in adapters behind ports");

    @ArchTest
    public static final ArchRule INBOUND_ADAPTERS_GO_THROUGH_APPLICATION_SERVICES = noClasses()
            .that().resideInAPackage(INBOUND_ADAPTERS)
            .should().dependOnClassesThat().resideInAnyPackage(COMMAND_PORTS, QUERY_PORTS)
            .allowEmptyShould(true)
            .because("an endpoint never reaches past its use case into repositories or read models");

    @ArchTest
    public static final ArchRule CONTRACT_CLASSES_STAY_IN_ADAPTERS = classes()
            .that().resideInAPackage(CONTRACTS)
            .should().resideInAPackage(ADAPTERS)
            .andShould().onlyHaveDependentClassesThat().resideInAPackage(ADAPTERS)
            .allowEmptyShould(true)
            .because("generated contract classes are wire formats; adapters map them to commands and queries (ADR 0008)");

    // ---- One use case per endpoint ------------------------------------------------------------

    @ArchTest
    public static final ArchRule EACH_ENDPOINT_CALLS_ONE_APPLICATION_SERVICE = methods()
            .that().areDeclaredInClassesThat().resideInAPackage(INBOUND_ADAPTERS)
            .and(ENTRY_POINTS)
            .should(callExactlyOne(APPLICATION_SERVICES))
            .allowEmptyShould(true)
            .because("one endpoint = one command or query = one application service");

    @ArchTest
    public static final ArchRule USE_CASES_HANDLE_THEIR_OWN_COMMAND = classes()
            .that(USE_CASES)
            .should(haveSingleHandleMethodFor("UseCase", "Command"))
            .allowEmptyShould(true)
            .because("each use case serves exactly one command");

    @ArchTest
    public static final ArchRule QUERY_HANDLERS_HANDLE_THEIR_OWN_QUERY = classes()
            .that(QUERY_HANDLERS)
            .should(haveSingleHandleMethodFor("QueryHandler", "Query"))
            .allowEmptyShould(true)
            .because("each query handler serves exactly one query");

    @ArchTest
    public static final ArchRule COMMANDS_AND_QUERIES_ARE_RECORDS = classes()
            .that(COMMANDS.or(QUERIES))
            .should().beAssignableTo(Record.class)
            .allowEmptyShould(true)
            .because("commands and queries are immutable messages");

    @ArchTest
    public static final ArchRule APPLICATION_SERVICES_DO_NOT_CALL_EACH_OTHER = noClasses()
            .that(APPLICATION_SERVICES)
            .should().dependOnClassesThat(APPLICATION_SERVICES)
            .allowEmptyShould(true)
            .because("shared logic belongs in the domain or behind a port, not in another use case");

    @ArchTest
    public static final ArchRule APPLICATION_SERVICES_ARE_CALLED_ONLY_BY_INBOUND_ADAPTERS = classes()
            .that(APPLICATION_SERVICES)
            .should().onlyHaveDependentClassesThat().resideInAPackage(INBOUND_ADAPTERS)
            .allowEmptyShould(true)
            .because("only driving adapters (REST, Kafka, Temporal) start a use case");

    // ---- CQRS on one database -----------------------------------------------------------------

    @ArchTest
    public static final ArchRule COMMAND_SIDE_DOES_NOT_USE_QUERY_SIDE = noClasses()
            .that().resideInAPackage(COMMAND_SIDE)
            .should().dependOnClassesThat().resideInAPackage(QUERY_SIDE)
            .allowEmptyShould(true)
            .because("CQRS: the write model decides on aggregates, not on read models");

    @ArchTest
    public static final ArchRule QUERY_SIDE_BYPASSES_THE_DOMAIN = noClasses()
            .that().resideInAPackage(QUERY_SIDE)
            .should().dependOnClassesThat().resideInAnyPackage(COMMAND_SIDE, DOMAIN)
            .allowEmptyShould(true)
            .because("CQRS: reads go straight to read models (views or read tables), never through aggregates");

    // ---- General ------------------------------------------------------------------------------

    @ArchTest
    public static final ArchRule NO_CYCLES = slices()
            .matching("io.github.caidue.deuce.(*).(**)")
            .should().beFreeOfCycles()
            .allowEmptyShould(true);

    // ---- Predicates and conditions -----------------------------------------------------------

    private static boolean isEndpoint(JavaMethod method) {
        return method.isMetaAnnotatedWith("jakarta.ws.rs.HttpMethod")
                || method.isAnnotatedWith("org.eclipse.microprofile.reactive.messaging.Incoming");
    }

    /** Contract first: the JAX-RS annotations sit on the generated interface, not on the resource. */
    private static boolean implementsEndpoint(JavaMethod method) {
        String[] parameterTypes = method.getRawParameterTypes().stream().map(JavaClass::getName).toArray(String[]::new);
        return method.getOwner().getAllRawInterfaces().stream()
                .flatMap(type -> type.tryGetMethod(method.getName(), parameterTypes).stream())
                .anyMatch(DeuceArchitectureRules::isEndpoint);
    }

    static ArchCondition<JavaMethod> callExactlyOne(DescribedPredicate<JavaClass> targets) {
        return new ArchCondition<>("call exactly one of " + targets.getDescription()) {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                Set<String> called = method.getMethodCallsFromSelf().stream()
                        .map(call -> call.getTargetOwner())
                        .filter(targets)
                        .map(JavaClass::getName)
                        .collect(Collectors.toCollection(TreeSet::new));
                String message = "%s calls %s".formatted(
                        method.getFullName(), called.isEmpty() ? "no application service" : called);
                events.add(new SimpleConditionEvent(method, called.size() == 1, message));
            }
        };
    }

    static ArchCondition<JavaClass> haveSingleHandleMethodFor(String classSuffix, String messageSuffix) {
        return new ArchCondition<>("have exactly one public method handle(<Name>" + messageSuffix + ")") {
            @Override
            public void check(JavaClass clazz, ConditionEvents events) {
                String name = clazz.getSimpleName();
                String expected = name.substring(0, name.length() - classSuffix.length()) + messageSuffix;
                List<JavaMethod> api = clazz.getMethods().stream()
                        .filter(m -> m.getModifiers().contains(JavaModifier.PUBLIC))
                        .filter(m -> !m.getModifiers().contains(JavaModifier.STATIC))
                        .filter(m -> !m.getModifiers().contains(JavaModifier.SYNTHETIC))
                        .filter(m -> !m.getModifiers().contains(JavaModifier.BRIDGE))
                        .toList();
                boolean satisfied = api.size() == 1
                        && api.getFirst().getName().equals("handle")
                        && api.getFirst().getRawParameterTypes().size() == 1
                        && api.getFirst().getRawParameterTypes().getFirst().getSimpleName().equals(expected);
                String message = "%s must have exactly one public method handle(%s), but has %s".formatted(
                        clazz.getName(), expected,
                        api.stream().map(JavaMethod::getFullName).toList());
                events.add(new SimpleConditionEvent(clazz, satisfied, message));
            }
        };
    }
}
