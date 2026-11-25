package io.github.caidue.deuce.lib.inbox;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Runs the inbox SQL against real Postgres. CDI and JTA are covered by the services that use the library. */
@Testcontainers
class InboxTest {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7");

    static Inbox inbox;

    @BeforeAll
    static void createTable() throws SQLException, IOException {
        PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUser(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        try (InputStream migration = Inbox.class.getResourceAsStream("/db/inbox/R__inbox.sql");
                Connection connection = dataSource.getConnection()) {
            String sql = new String(migration.readAllBytes(), StandardCharsets.UTF_8);
            connection.createStatement().execute(sql);
            connection.createStatement().execute(sql);   // repeatable migration: running it twice is fine
        }
        inbox = new Inbox(dataSource);
    }

    @Test
    void onlyTheFirstDeliveryCounts() {
        assertThat(inbox.firstDelivery("m-1", "notification.court-held")).isTrue();
        assertThat(inbox.firstDelivery("m-1", "notification.court-held")).isFalse();
    }

    @Test
    void consumersAreIndependent() {
        assertThat(inbox.firstDelivery("m-2", "notification.court-held")).isTrue();
        assertThat(inbox.firstDelivery("m-2", "lab.recorder")).isTrue();
    }
}
