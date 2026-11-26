package io.github.caidue.deuce.tournament.adapter.out.messaging;

import au.com.dius.pact.provider.MessageAndMetadata;
import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import io.github.caidue.deuce.tournament.domain.EntryChange;
import io.github.caidue.deuce.tournament.domain.EntryStatus;
import io.github.caidue.deuce.tournament.domain.Tournament;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Provider side of the message contract on tournament.events (ADR 0008, ADR 0017): TournamentEntryChanged as the real
 * outbox mapping produces it.
 */
@QuarkusTest
@Provider("tournament-service-events")
@PactFolder("../../contracts/pacts")
class TournamentEventsPactVerificationTest {

    private static final Instant NOW = Instant.now();

    @Inject
    OutboxTournamentEventPublisher publisher;

    private final Tournament cup = Tournament.restore(UUID.randomUUID(), "Club Cup", NOW.plus(Duration.ofDays(9)), 8,
            NOW.plus(Duration.ofDays(7)), 1, List.of());

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new MessageTestTarget());
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursTheConsumersContract(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @PactVerifyProvider("a TournamentEntryChanged event for a player moved to the waitlist")
    MessageAndMetadata movedToWaitlist() {
        return message(new EntryChange("pact-bumped", EntryStatus.WAITLISTED, OptionalInt.of(1),
                EntryChange.Reason.MOVED_TO_WAITLIST));
    }

    @PactVerifyProvider("a TournamentEntryChanged event for a withdrawal")
    MessageAndMetadata withdrawn() {
        return message(new EntryChange("pact-withdrawn", EntryStatus.WITHDRAWN, OptionalInt.empty(),
                EntryChange.Reason.WITHDRAWN));
    }

    private MessageAndMetadata message(EntryChange change) {
        TournamentOutboxEvent row = publisher.toOutboxEvent(cup, change, NOW);
        return new MessageAndMetadata(row.getPayload().toString().getBytes(StandardCharsets.UTF_8),
                Map.of("eventType", row.getType()));
    }
}
