package io.github.caidue.deuce.systemtest;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.github.dockerjava.api.DockerClient;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.startupcheck.StartupCheckStrategy;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.MountableFile;

/**
 * Phase 5, schema registry (ADR 0016): the compose init script registers contracts/ with Apicurio. The global
 * FORWARD_TRANSITIVE rule decides which edits a versioned event or command schema may take, BACKWARD_TRANSITIVE on the
 * group {@code api} which edits an HTTP API may take. Each test starts an empty registry,
 * registers the committed contracts, edits a copy and registers it again, exactly as {@code schema-registry-init}
 * does after a change.
 */
class SchemaRegistrySystemTest {

    private static final Path ROOT = Path.of("..").toAbsolutePath().normalize();
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String BOOKING_HELD = "events/booking/booking-held.v1.json";

    private final Network network = Network.newNetwork();
    private final GenericContainer<?> registry = new GenericContainer<>("apicurio/apicurio-registry:3.3.5")
            .withNetwork(network).withNetworkAliases("schema-registry")
            .withExposedPorts(8080, 9000)
            .waitingFor(Wait.forHttp("/health/ready").forPort(9000).withStartupTimeout(Duration.ofMinutes(2)));

    @TempDir
    Path contracts;

    @BeforeEach
    void startRegistryAndCopyContracts() throws IOException {
        registry.start();
        Path source = ROOT.resolve("contracts");
        try (Stream<Path> files = Files.walk(source)) {
            for (Path file : files.filter(Files::isRegularFile).filter(f -> !f.startsWith(source.resolve("pacts"))).toList()) {
                Path target = contracts.resolve(source.relativize(file).toString());
                Files.createDirectories(target.getParent());
                Files.copy(file, target);
            }
        }
    }

    @AfterEach
    void stopRegistry() {
        registry.stop();
        network.close();
    }

    @Test
    void registersEveryContractAndFindsThemAgainUnchanged() {
        Run first = register();
        Run again = register();

        assertThat(first.exitCode()).as(first.output()).isZero();
        assertThat(first.output()).contains("events.booking/booking-held.v1: version 1",
                "commands.payment/charge-shares.v1: version 1", "api/booking-service: version 1",
                "api/asyncapi: version 1", "All contracts are registered");
        assertThat(again.exitCode()).as(again.output()).isZero();
        assertThat(again.output()).doesNotContain("version 2");
    }

    @Test
    void aProducerMayAddFields() {
        assertThat(register().exitCode()).isZero();
        editBookingHeld(schema -> {
            properties(schema).putObject("note").put("type", "string");
            properties(schema).putObject("surface").put("type", "string");
            ((ArrayNode) schema.get("required")).add("surface");
        });

        Run run = register();

        assertThat(run.exitCode()).as(run.output()).isZero();
        assertThat(run.output()).contains("events.booking/booking-held.v1: version 2");
    }

    @Test
    void retypingAFieldIsRejected() {
        assertThat(register().exitCode()).isZero();
        editBookingHeld(schema -> properties(schema).putObject("courtId").put("type", "integer"));

        Run run = register();

        assertThat(run.exitCode()).isEqualTo(1);
        assertThat(run.output()).contains("events.booking/booking-held.v1: REJECTED", "type changed at /properties/courtId",
                "1 contract(s) rejected");
    }

    @Test
    void removingAFieldIsRejected() {
        assertThat(register().exitCode()).isZero();
        editBookingHeld(schema -> {
            properties(schema).remove("holdExpiresAt");
            ArrayNode required = (ArrayNode) schema.get("required");
            required.removeIf(name -> name.asText().equals("holdExpiresAt"));
        });

        Run run = register();

        assertThat(run.exitCode()).isEqualTo(1);
        assertThat(run.output()).contains("events.booking/booking-held.v1: REJECTED");
    }

    @Test
    void aBreakingChangeGoesIntoANewVersionedFile() throws IOException {
        assertThat(register().exitCode()).isZero();
        ObjectNode v2 = (ObjectNode) JSON.readTree(contracts.resolve(BOOKING_HELD).toFile());
        properties(v2).putObject("courtId").put("type", "integer");
        JSON.writerWithDefaultPrettyPrinter().writeValue(contracts.resolve("events/booking/booking-held.v2.json").toFile(), v2);

        Run run = register();

        assertThat(run.exitCode()).as(run.output()).isZero();
        assertThat(run.output()).contains("events.booking/booking-held.v1: version 1", "events.booking/booking-held.v2: version 1");
    }

    @Test
    void anApiMayGainEndpointsButNotLoseOne() throws IOException {
        assertThat(register().exitCode()).isZero();
        Path weather = contracts.resolve("openapi/weather-service.yaml");
        String original = Files.readString(weather);
        String withoutTheList = original.substring(0, original.indexOf("    get:\n      operationId: listRain"))
                + original.substring(original.indexOf("components:"));
        Files.writeString(weather, withoutTheList);

        Run removed = register();

        assertThat(removed.exitCode()).isEqualTo(1);
        assertThat(removed.output()).contains("api/weather-service: REJECTED", "Missing endpoint at /weather/rain");

        String withAForecast = original.replace("components:", """
                  /weather/forecast:
                    get:
                      operationId: getForecast
                      responses:
                        '200':
                          description: The forecast
                components:""");
        Files.writeString(weather, withAForecast);

        Run added = register();

        assertThat(added.exitCode()).as(added.output()).isZero();
        assertThat(added.output()).contains("api/weather-service: version 2");
    }

    private void editBookingHeld(Consumer<ObjectNode> edit) {
        try {
            ObjectNode schema = (ObjectNode) JSON.readTree(contracts.resolve(BOOKING_HELD).toFile());
            edit.accept(schema);
            JSON.writerWithDefaultPrettyPrinter().writeValue(contracts.resolve(BOOKING_HELD).toFile(), schema);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ObjectNode properties(ObjectNode schema) {
        return (ObjectNode) schema.get("properties");
    }

    /** Runs infra/compose/schema-registry/register-schemas.py on the image and with the settings compose uses. */
    private Run register() {
        try (GenericContainer<?> init = new GenericContainer<>("quay.io/debezium/connect:3.7.1.Final")
                .withNetwork(network)
                .withCreateContainerCmdModifier(cmd -> cmd.withEntrypoint("python3", "-I", "/schema-registry/register-schemas.py"))
                .withEnv("REGISTRY_URL", "http://schema-registry:8080")
                .withEnv("CONTRACTS_DIR", "/contracts")
                .withCopyFileToContainer(MountableFile.forHostPath(ROOT.resolve("infra/compose/schema-registry/register-schemas.py")),
                        "/schema-registry/register-schemas.py")
                .withCopyFileToContainer(MountableFile.forHostPath(contracts, 0755), "/contracts")
                .withStartupCheckStrategy(new UntilExited().withTimeout(Duration.ofMinutes(2)))) {
            init.start();
            Long exitCode = init.getCurrentContainerInfo().getState().getExitCodeLong();
            return new Run(exitCode == null ? -1 : exitCode.intValue(), init.getLogs());
        }
    }

    private record Run(int exitCode, String output) {
    }

    /** Started means finished, whatever the exit code: the tests look at the exit code themselves. */
    private static final class UntilExited extends StartupCheckStrategy {
        @Override
        public StartupStatus checkStartupState(DockerClient docker, String containerId) {
            return Boolean.TRUE.equals(getCurrentState(docker, containerId).getRunning())
                    ? StartupStatus.NOT_YET_KNOWN : StartupStatus.SUCCESSFUL;
        }
    }
}
