package io.github.caidue.deuce.lib.inbox;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import jakarta.transaction.Transactional.TxType;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import javax.sql.DataSource;

/**
 * Idempotent consumer (ADR 0008). Kafka delivers at least once, so a message can arrive again after a
 * consumer restart or rebalance. The inbox remembers which message ids a consumer has processed, in the
 * consumer's own database and in the same transaction as the work itself:
 *
 * <pre>{@code
 * @Incoming("booking-events")
 * @Transactional
 * public void onEvent(ConsumerRecord<String, String> record) {
 *     if (inbox.firstDelivery(messageId, "notification.court-held")) {
 *         useCase.handle(command);
 *     }
 * }
 * }</pre>
 *
 * <p>If the work fails, the transaction rolls back together with the inbox row, and the redelivered message
 * is processed again. Two concurrent deliveries of the same message serialise on the primary key; the second
 * one sees the committed row and skips.
 *
 * <p>The API is imperative on purpose: no callback, so the ArchUnit endpoint rule still sees the single
 * use case call in the adapter.
 */
@ApplicationScoped
public class Inbox {

    private static final String REMEMBER = """
            INSERT INTO processed_message (consumer, message_id) VALUES (?, ?)
            ON CONFLICT (consumer, message_id) DO NOTHING
            """;

    private final DataSource dataSource;

    public Inbox(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Records the message as processed by the consumer.
     *
     * @param messageId stable id of the message across redeliveries (the outbox event id)
     * @param consumer name of the consuming handler; one message may be processed by several consumers
     * @return true on the first delivery, false if the consumer has processed the message before
     */
    @Transactional(TxType.MANDATORY)
    public boolean firstDelivery(String messageId, String consumer) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(REMEMBER)) {
            statement.setString(1, consumer);
            statement.setString(2, messageId);
            return statement.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new IllegalStateException("Inbox could not record message " + messageId, e);
        }
    }
}
