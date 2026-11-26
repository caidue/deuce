package io.github.caidue.deuce.lab.adapter;

import io.github.caidue.deuce.lab.application.command.port.BookingDesk;
import io.github.caidue.deuce.lab.application.command.port.NetworkFaults;
import io.github.caidue.deuce.lab.application.command.port.PaymentDesk;
import io.github.caidue.deuce.lab.application.command.port.PlayerRegistry;
import io.github.caidue.deuce.lab.domain.NetworkFault;
import io.github.caidue.deuce.lab.domain.ServiceStates;
import io.quarkus.test.Mock;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.eclipse.microprofile.config.ConfigProvider;

/**
 * Stands in for booking-, player- and payment-service: plays a doubles saga in memory and reports its steps to
 * lab.saga-steps like the real participants would, so the lab's whole path (run, telemetry, metrics, invariants)
 * is tested without the other services.
 */
@Mock
@ApplicationScoped
class FakeClub implements BookingDesk, PlayerRegistry, PaymentDesk, NetworkFaults {

    private final Map<String, String> memberships = new ConcurrentHashMap<>();
    private final Map<UUID, Booking> bookings = new ConcurrentHashMap<>();
    private final Map<UUID, List<ServiceStates.Charge>> charges = new ConcurrentHashMap<>();
    private volatile List<String> declined = List.of();
    private KafkaProducer<String, String> producer;

    @Override
    public List<String> registerFresh(UUID runId, List<String> wanted) {
        List<String> ids = new ArrayList<>();
        for (String membership : wanted) {
            String id = "fake-" + UUID.randomUUID();
            memberships.put(id, membership);
            ids.add(id);
        }
        return ids;
    }

    @Override
    public void setFaults(List<String> declinedPlayers, int delayMillis) {
        declined = List.copyOf(declinedPlayers);
    }

    /** The fake has no network: a cut ends at once. */
    @Override
    public void apply(NetworkFault fault, Runnable whenRestored) {
        if (fault.kind() == NetworkFault.Kind.CUT) {
            whenRestored.run();
        }
    }

    @Override
    public void clear() {}

    @Override
    public Attempt book(String sagaType, String courtId, Instant startsAt, List<String> playerIds) {
        UUID saga = UUID.randomUUID();
        List<ServiceStates.Charge> taken = new ArrayList<>();
        report(saga, sagaType, "booking-service", "HOLD_SLOT", false, false, null, null);
        Optional<String> noMember = playerIds.stream().filter(p -> "NONE".equals(memberships.get(p))).findFirst();
        String outcome = "CONFIRMED";
        String reason = null;
        if (noMember.isPresent()) {
            report(saga, sagaType, "player-service", "RESERVE_QUOTA", false, true, "NO_MEMBERSHIP", noMember.get());
            outcome = "FAILED";
            reason = "QUOTA_REJECTED";
        } else {
            report(saga, sagaType, "player-service", "RESERVE_QUOTA", false, false, null, null);
            for (String player : playerIds) {
                boolean declines = declined.contains(player);
                report(saga, sagaType, "payment-service", "CHARGE_SHARE", false, declines, declines ? "DECLINED" : null, player);
                if (declines) {
                    outcome = "FAILED";
                    reason = "PAYMENT_DECLINED";
                    break;
                }
                taken.add(new ServiceStates.Charge(player, "CAPTURED"));
            }
        }
        if (outcome.equals("CONFIRMED")) {
            report(saga, sagaType, "booking-service", "CONFIRM_BOOKING", false, false, null, null);
        } else {
            report(saga, sagaType, "booking-service", "FAIL_BOOKING", true, false, reason, null);
            List<ServiceStates.Charge> refunded = new ArrayList<>();
            for (ServiceStates.Charge charge : taken) {
                report(saga, sagaType, "payment-service", "REFUND_SHARE", true, false, null, charge.playerId());
                refunded.add(new ServiceStates.Charge(charge.playerId(), "REFUNDED"));
            }
            taken = refunded;
            if (reason.equals("PAYMENT_DECLINED")) {
                report(saga, sagaType, "player-service", "RELEASE_QUOTA", true, false, null, null);
            }
        }
        charges.put(saga, taken);
        bookings.put(saga, new Booking(saga, outcome, reason, courtId, startsAt));
        return Attempt.started(saga);
    }

    @Override
    public Optional<Booking> booking(UUID bookingId) {
        return Optional.ofNullable(bookings.get(bookingId));
    }

    @Override
    public String slotStatus(String courtId, LocalDate clubDate, Instant startsAt) {
        return bookings.values().stream()
                .filter(b -> b.courtId().equals(courtId) && b.startsAt().equals(startsAt) && b.status().equals("CONFIRMED"))
                .findAny().map(b -> "BOOKED").orElse("FREE");
    }

    @Override
    public boolean quotaReserved(UUID bookingId) {
        return bookings.get(bookingId).status().equals("CONFIRMED");
    }

    @Override
    public List<ServiceStates.Charge> charges(UUID bookingId) {
        return charges.getOrDefault(bookingId, List.of());
    }

    private void report(UUID saga, String sagaType, String service, String step, boolean compensation, boolean rejected,
                        String reason, String player) {
        String json = """
                {"stepId":"%s","sagaId":"%s","sagaType":"%s","service":"%s","step":"%s","compensation":%s,
                 "outcome":"%s"%s%s,"occurredAt":"%s"}""".formatted(UUID.randomUUID(), saga, sagaType, service, step,
                compensation, rejected ? "REJECTED" : "DONE", reason == null ? "" : ",\"reason\":\"" + reason + "\"",
                player == null ? "" : ",\"playerId\":\"" + player + "\",\"amountCents\":600", Instant.now());
        producer().send(new ProducerRecord<>("lab.saga-steps", saga.toString(), json));
    }

    private synchronized KafkaProducer<String, String> producer() {
        if (producer == null) {
            producer = new KafkaProducer<>(Map.of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                    ConfigProvider.getConfig().getValue("kafka.bootstrap.servers", String.class)),
                    new StringSerializer(), new StringSerializer());
        }
        return producer;
    }

    @PreDestroy
    void close() {
        if (producer != null) {
            producer.close();
        }
    }
}
