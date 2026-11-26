package io.github.caidue.deuce.lab.adapter.out.rest;

import io.github.caidue.deuce.lab.adapter.out.rest.player.contract.api.PlayersApi;
import io.github.caidue.deuce.lab.adapter.out.rest.player.contract.api.QuotaReservationsApi;
import io.github.caidue.deuce.lab.adapter.out.rest.player.contract.model.PlayerRegistration;
import io.github.caidue.deuce.lab.application.command.port.PlayerRegistry;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.WebApplicationException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.eclipse.microprofile.rest.client.inject.RestClient;

@ApplicationScoped
class RestPlayerRegistry implements PlayerRegistry {

    private static final List<String> NAMES = List.of("ana", "ben", "carla", "dan");
    /** Sixteen entrants of a tournament run (ADR 0019). */
    private static final List<String> ENTRANTS = List.of("ana", "ben", "carla", "dan", "eva", "finn", "greta", "hugo",
            "ida", "jonas", "kim", "lena", "mats", "nora", "otto", "pia");

    private final PlayersApi playersApi;
    private final QuotaReservationsApi quota;

    RestPlayerRegistry(@RestClient PlayersApi playersApi, @RestClient QuotaReservationsApi quota) {
        this.playersApi = playersApi;
        this.quota = quota;
    }

    @Override
    public List<String> registerFresh(UUID runId, List<String> memberships) {
        String run = runId.toString().substring(0, 8);
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < memberships.size(); i++) {
            String name = NAMES.get(i % NAMES.size());
            String id = "lab-%s-%s".formatted(run, name);
            playersApi.registerPlayer(id, new PlayerRegistration().name(capitalize(name) + " (lab " + run + ")")
                    .membership(memberships.get(i)));
            ids.add(id);
        }
        return ids;
    }

    @Override
    public List<String> registerRated(UUID runId, List<Integer> ratings) {
        String run = runId.toString().substring(0, 8);
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < ratings.size(); i++) {
            String name = ENTRANTS.get(i % ENTRANTS.size()) + (i < ENTRANTS.size() ? "" : String.valueOf(i));
            String id = "lab-%s-%s".formatted(run, name);
            playersApi.registerPlayer(id, new PlayerRegistration().name(capitalize(name) + " (lab " + run + ")")
                    .membership("MEMBER").rating(ratings.get(i)));
            ids.add(id);
        }
        return ids;
    }

    @Override
    public boolean quotaReserved(UUID bookingId) {
        try {
            quota.getQuotaReservation(bookingId);
            return true;
        } catch (WebApplicationException e) {
            if (e.getResponse().getStatus() == 404) {
                return false;
            }
            throw e;
        }
    }

    private static String capitalize(String name) {
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }
}
