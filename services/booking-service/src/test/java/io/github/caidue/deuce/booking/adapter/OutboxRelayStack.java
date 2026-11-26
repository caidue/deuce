package io.github.caidue.deuce.booking.adapter;

import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import java.util.Map;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.lifecycle.Startables;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/**
 * Postgres, Kafka and Debezium on Kafka Connect, set up like infra/compose: same images, the same database
 * init script (logins) and later the same connector file. booking-service runs in the test JVM against it.
 */
public class OutboxRelayStack implements QuarkusTestResourceLifecycleManager {

    private final Network network = Network.newNetwork();

    private final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18.7")
            .withNetwork(network)
            .withNetworkAliases("postgres")
            .withCommand("postgres", "-c", "wal_level=logical")
            .withCopyFileToContainer(
                    MountableFile.forHostPath("../../infra/compose/postgres/init/01-databases.sql"),
                    "/docker-entrypoint-initdb.d/01-databases.sql");

    private final KafkaContainer kafka = new KafkaContainer("apache/kafka:4.4.0")
            .withNetwork(network)
            .withListener("kafka:19092");

    private final GenericContainer<?> connect = new GenericContainer<>("quay.io/debezium/connect:3.7.1.Final")
            .withNetwork(network)
            .withEnv(Map.of(
                    "BOOTSTRAP_SERVERS", "kafka:19092",
                    "GROUP_ID", "deuce-connect",
                    "CONFIG_STORAGE_TOPIC", "connect_configs",
                    "OFFSET_STORAGE_TOPIC", "connect_offsets",
                    "STATUS_STORAGE_TOPIC", "connect_statuses",
                    "CONNECT_CONFIG_STORAGE_REPLICATION_FACTOR", "1",
                    "CONNECT_OFFSET_STORAGE_REPLICATION_FACTOR", "1",
                    "CONNECT_STATUS_STORAGE_REPLICATION_FACTOR", "1",
                    "CONNECT_EXACTLY_ONCE_SOURCE_SUPPORT", "enabled"))
            .withExposedPorts(8083)
            .waitingFor(Wait.forHttp("/").forStatusCode(200));

    @Override
    public Map<String, String> start() {
        Startables.deepStart(postgres, kafka).join();
        connect.start();
        return Map.of(
                "quarkus.datasource.jdbc.url", "jdbc:postgresql://%s:%d/booking"
                        .formatted(postgres.getHost(), postgres.getMappedPort(5432)),
                "quarkus.datasource.username", "booking_app",
                "quarkus.datasource.password", "booking_app",
                "kafka.bootstrap.servers", kafka.getBootstrapServers(),
                "deuce.test.kafka", kafka.getBootstrapServers(),
                "deuce.test.connect-url", "http://%s:%d".formatted(connect.getHost(), connect.getMappedPort(8083)),
                "deuce.test.connect-container", connect.getContainerId());
    }

    @Override
    public void stop() {
        connect.stop();
        kafka.stop();
        postgres.stop();
        network.close();
    }
}
