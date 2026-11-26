package io.github.caidue.deuce.tournament.adapter.in.rest;

import io.github.caidue.deuce.tournament.adapter.in.rest.contract.model.Entry;
import io.github.caidue.deuce.tournament.adapter.in.rest.contract.model.Tournament;
import io.github.caidue.deuce.tournament.application.command.EntryOutcome;
import io.github.caidue.deuce.tournament.application.query.view.EntryView;
import io.github.caidue.deuce.tournament.application.query.view.TournamentView;
import java.time.ZoneOffset;

/** Views and outcomes to the wire format of contracts/openapi/tournament-service.yaml. */
final class Contract {

    private Contract() {}

    static Tournament tournament(TournamentView view) {
        return new Tournament().id(view.id()).name(view.name()).startsAt(view.startsAt().atOffset(ZoneOffset.UTC))
                .drawSize(view.drawSize()).entriesCloseAt(view.entriesCloseAt().atOffset(ZoneOffset.UTC))
                .entries(view.entries());
    }

    static Entry entry(EntryView view) {
        return new Entry().playerId(view.playerId()).rating(view.rating()).status(view.status()).position(view.position());
    }

    static Entry entry(EntryOutcome outcome) {
        Entry entry = new Entry().playerId(outcome.playerId()).rating(outcome.rating()).status(outcome.status().name());
        outcome.position().ifPresent(entry::position);
        return entry;
    }
}
