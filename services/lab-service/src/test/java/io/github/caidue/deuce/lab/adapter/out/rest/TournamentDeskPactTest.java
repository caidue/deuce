package io.github.caidue.deuce.lab.adapter.out.rest;

import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.dsl.PactDslJsonArray;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;
import io.github.caidue.deuce.lab.application.command.port.TournamentDesk;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven contract (ADR 0008, ADR 0019): the tournament run announces a cup, enters, withdraws and reads the
 * entry list. Tournament ids are the server's, so the states hand them over. Writes
 * contracts/pacts/lab-service-tournament-service.json.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "tournament-service", port = "9108", pactVersion = PactSpecVersion.V3)
class TournamentDeskPactTest {

    private static final UUID CUP = UUID.fromString("9d0e1f2a-3b4c-4d5e-8f6a-7b8c9d0e1f2a");

    @Inject
    RestTournamentDesk tournaments;

    @Pact(consumer = "lab-service")
    RequestResponsePact announces(PactDslWithProvider builder) {
        return builder
                .uponReceiving("a club cup announced by the lab")
                .method("POST").path("/tournaments").headers(Map.of("Content-Type", "application/json"))
                .body(new PactDslJsonBody().stringValue("name", "Club Cup LAB").stringValue("startsAt", "2040-03-20T09:00:00Z")
                        .integerType("drawSize", 8).stringValue("entriesCloseAt", "2040-03-17T09:00:00Z"))
                .willRespondWith().status(200)
                .body(new PactDslJsonBody().uuid("id", CUP))
                .toPact();
    }

    @Pact(consumer = "lab-service")
    RequestResponsePact enters(PactDslWithProvider builder) {
        return builder
                .given("a cup is open and lab-pact-entrant is a member rated 1500")
                .uponReceiving("an entry of a lab player")
                .method("POST").pathFromProviderState("/tournaments/${tournamentId}/entries", "/tournaments/" + CUP + "/entries")
                .headers(Map.of("Content-Type", "application/json"))
                .body(new PactDslJsonBody().stringValue("playerId", "lab-pact-entrant"))
                .willRespondWith().status(200)
                .body(new PactDslJsonBody().stringMatcher("status", "IN_DRAW|WAITLISTED", "IN_DRAW").integerType("position", 1))
                .toPact();
    }

    @Pact(consumer = "lab-service")
    RequestResponsePact readsTheBoard(PactDslWithProvider builder) {
        return builder
                .given("lab-pact-entrant has entered a cup")
                .uponReceiving("a request for a cup's entry list")
                .method("GET").pathFromProviderState("/tournaments/${tournamentId}", "/tournaments/" + CUP)
                .willRespondWith().status(200)
                .body(new PactDslJsonBody()
                        .object("tournament").stringType("name", "Club Cup LAB").integerType("drawSize", 8).closeObject()
                        .minArrayLike("draw", 1).stringValue("playerId", "lab-pact-entrant").integerType("rating", 1500)
                        .closeObject().closeArray()
                        .array("waitlist").closeArray())
                .toPact();
    }

    @Pact(consumer = "lab-service")
    RequestResponsePact withdraws(PactDslWithProvider builder) {
        return builder
                .given("lab-pact-entrant has entered a cup")
                .uponReceiving("a withdrawal of a lab player")
                .method("POST").pathFromProviderState("/tournaments/${tournamentId}/entries/lab-pact-entrant/withdrawal",
                        "/tournaments/" + CUP + "/entries/lab-pact-entrant/withdrawal")
                .willRespondWith().status(200)
                .body(new PactDslJsonBody().stringValue("status", "WITHDRAWN"))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "announces")
    void announcesACup() {
        assertThat(tournaments.announce("Club Cup LAB", Instant.parse("2040-03-20T09:00:00Z"), 8,
                Instant.parse("2040-03-17T09:00:00Z"))).isEqualTo(CUP);
    }

    @Test
    @PactTestFor(pactMethod = "enters")
    void enters() {
        assertThat(tournaments.enter(CUP, "lab-pact-entrant")).isEqualTo(new TournamentDesk.EntryAnswer("IN_DRAW", 1));
    }

    @Test
    @PactTestFor(pactMethod = "readsTheBoard")
    void readsTheBoard() {
        assertThat(tournaments.board(CUP).draw()).containsExactly(new TournamentDesk.Place("lab-pact-entrant", 1500));
    }

    @Test
    @PactTestFor(pactMethod = "withdraws")
    void withdraws() {
        tournaments.withdraw(CUP, "lab-pact-entrant");
    }
}
