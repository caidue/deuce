package io.github.caidue.deuce.lab.adapter;

import io.github.caidue.deuce.lab.application.command.port.BookingDesk;
import io.github.caidue.deuce.lab.application.command.port.ClubGate;
import io.github.caidue.deuce.lab.application.command.port.CoachingDesk;
import io.github.caidue.deuce.lab.application.command.port.TournamentDesk;
import io.github.caidue.deuce.lab.application.command.port.NetworkFaults;
import io.github.caidue.deuce.lab.application.command.port.PaymentDesk;
import io.github.caidue.deuce.lab.application.command.port.PlayerRegistry;
import io.github.caidue.deuce.lab.application.command.port.Weather;
import io.github.caidue.deuce.lab.domain.Fault;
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
import java.util.concurrent.CopyOnWriteArrayList;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.eclipse.microprofile.config.ConfigProvider;

/**
 * Stands in for booking-, player-, payment-, weather-, coaching- and tournament-service and the gateway: plays a doubles
 * saga, a lesson and an entry list in memory and reports the sagas' steps to
 * lab.saga-steps like the real participants would, so the lab's whole path (run, telemetry, metrics, invariants)
 * is tested without the other services.
 */
@Mock
@ApplicationScoped
class FakeClub implements BookingDesk, PlayerRegistry, PaymentDesk, NetworkFaults, Weather, ClubGate, CoachingDesk,
        TournamentDesk {

    private final Map<String, String> memberships = new ConcurrentHashMap<>();
    private final Map<UUID, Booking> bookings = new ConcurrentHashMap<>();
    private final Map<UUID, List<ServiceStates.Charge>> charges = new ConcurrentHashMap<>();
    private final Map<UUID, String> sagaTypes = new ConcurrentHashMap<>();
    private final List<UUID> bookingOrder = new CopyOnWriteArrayList<>();
    private final Map<String, UUID> holds = new ConcurrentHashMap<>();
    private final Map<String, java.util.concurrent.atomic.AtomicInteger> attemptsAtTheGate = new ConcurrentHashMap<>();
    private volatile List<String> declined = List.of();
    private volatile List<String> unreachablePayees = List.of();
    private final Map<String, Integer> ratings = new ConcurrentHashMap<>();
    private final Map<UUID, Lesson> lessons = new ConcurrentHashMap<>();
    private final Map<UUID, Instant> lessonStarts = new ConcurrentHashMap<>();
    private final Map<UUID, Long> captured = new ConcurrentHashMap<>();
    private final Map<UUID, Long> paidOut = new ConcurrentHashMap<>();
    private final java.util.Set<String> lessonCourts = ConcurrentHashMap.newKeySet();
    private final Map<UUID, List<Place>> entryLists = new ConcurrentHashMap<>();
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
    public List<String> registerRated(UUID runId, List<Integer> wanted) {
        List<String> ids = new ArrayList<>();
        for (Integer rating : wanted) {
            String id = "fake-" + UUID.randomUUID();
            memberships.put(id, "MEMBER");
            ratings.put(id, rating);
            ids.add(id);
        }
        return ids;
    }

    @Override
    public void setFaults(List<String> declinedPlayers, int delayMillis, List<String> unreachable) {
        declined = List.copyOf(declinedPlayers);
        unreachablePayees = List.copyOf(unreachable);
    }

    @Override
    public long capturedCents(UUID bookingId) {
        return captured.getOrDefault(bookingId, 0L);
    }

    @Override
    public long paidOutCents(UUID reference) {
        return paidOut.getOrDefault(reference, 0L);
    }

    // ---- coaching-service: the lesson saga in memory (ADR 0018), reported like coaching-service reports it ----

    @Override
    public Optional<Lesson> book(String coachId, String playerId, String courtId, Instant startsAt) {
        UUID lesson = UUID.randomUUID();
        UUID booking = UUID.randomUUID();
        lessonStarts.put(lesson, startsAt);
        report(lesson, "lesson", "coaching-service", "RESERVE_COACH", false, false, null, playerId, 6000L);
        report(lesson, "lesson", "coaching-service", "HOLD_SLOT", false, false, null, playerId, null);
        report(lesson, "lesson", "coaching-service", "CONFIRM_BOOKING", false, false, null, null, null);
        if (declined.contains(playerId)) {
            report(lesson, "lesson", "coaching-service", "CHARGE_LESSON", false, true, "PAYMENT_DECLINED", playerId, 6000L);
            report(lesson, "lesson", "coaching-service", "CANCEL_BOOKING", true, false, "PAYMENT_DECLINED", null, null);
            report(lesson, "lesson", "coaching-service", "RELEASE_COACH", true, false, "PAYMENT_DECLINED", playerId, null);
            lessons.put(lesson, new Lesson(lesson, "FAILED", "PAYMENT_DECLINED", booking, 6000));
            return Optional.of(lessons.get(lesson));
        }
        report(lesson, "lesson", "coaching-service", "CHARGE_LESSON", false, false, null, playerId, 6000L);
        captured.put(booking, 6000L);
        lessonCourts.add(courtId + "@" + startsAt);
        lessons.put(lesson, new Lesson(lesson, "BOOKED", null, booking, 6000));
        payOut(lesson, "club", 1500);
        Thread.ofVirtual().start(() -> {
            while (unreachablePayees.contains("coach:" + coachId)) {
                pauseBriefly();
            }
            payOut(lesson, "coach:" + coachId, 4500);
            report(lesson, "lesson", "coaching-service", "SETTLE_LESSON", false, false, null, playerId, 6000L);
            lessons.put(lesson, new Lesson(lesson, "SETTLED", null, booking, 6000));
        });
        return Optional.of(lessons.get(lesson));
    }

    private void payOut(UUID lesson, String payee, long cents) {
        paidOut.merge(lesson, cents, Long::sum);
        report(lesson, "lesson", "coaching-service", "PAY_OUT", false, false, null, payee, cents);
    }

    private static void pauseBriefly() {
        try {
            Thread.sleep(50);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public Lesson cancel(UUID lessonId) {
        Lesson lesson = lessons.get(lessonId);
        long fee = lessonStarts.get(lessonId).isBefore(Instant.now().plusSeconds(24 * 3600)) ? 1500 : 0;
        report(lessonId, "lesson", "coaching-service", "CANCEL_LESSON", false, false, fee > 0 ? "LATE_CANCELLATION" : null,
                null, 6000L - fee);
        report(lessonId, "lesson", "coaching-service", "CANCEL_BOOKING", true, false, "CANCELLED_BY_PLAYER", null, null);
        lessonCourts.clear();
        captured.put(lesson.bookingId(), fee);
        report(lessonId, "lesson", "coaching-service", "REFUND_LESSON", true, false, "CANCELLED_BY_PLAYER", null, 6000L - fee);
        if (fee == 0) {
            reverse(lessonId, "club", 1500);
        }
        lessons.put(lessonId, new Lesson(lessonId, "CANCELLED", null, lesson.bookingId(), 6000, fee));
        Thread.ofVirtual().start(() -> {
            while (unreachablePayees.contains("coach:mila")) {
                pauseBriefly();
            }
            reverse(lessonId, "coach:mila", 4500);
            report(lessonId, "lesson", "coaching-service", "CLOSE_LESSON", false, false, null, null, null);
            lessons.put(lessonId, new Lesson(lessonId, "REFUNDED", null, lesson.bookingId(), 6000, fee));
        });
        return lessons.get(lessonId);
    }

    private void reverse(UUID lesson, String payee, long cents) {
        paidOut.merge(lesson, -cents, Long::sum);
        report(lesson, "lesson", "coaching-service", "REVERSE_PAYOUT", true, false, "CANCELLED_BY_PLAYER", payee, cents);
    }

    @Override
    public Optional<Lesson> lesson(UUID lessonId) {
        return Optional.ofNullable(lessons.get(lessonId));
    }

    // ---- tournament-service: an entry list in memory (ADR 0017) ----

    @Override
    public UUID announce(String name, Instant startsAt, int drawSize, Instant entriesCloseAt) {
        UUID tournament = UUID.randomUUID();
        entryLists.put(tournament, new CopyOnWriteArrayList<>());
        return tournament;
    }

    @Override
    public EntryAnswer enter(UUID tournamentId, String playerId) {
        List<Place> list = entryLists.get(tournamentId);
        synchronized (list) {
            list.add(new Place(playerId, ratings.get(playerId)));
            list.sort(java.util.Comparator.comparingInt(Place::rating).reversed());
            int rank = list.indexOf(new Place(playerId, ratings.get(playerId))) + 1;
            return rank <= 8 ? new EntryAnswer("IN_DRAW", rank) : new EntryAnswer("WAITLISTED", rank - 8);
        }
    }

    @Override
    public void withdraw(UUID tournamentId, String playerId) {
        entryLists.get(tournamentId).removeIf(place -> place.playerId().equals(playerId));
    }

    @Override
    public Board board(UUID tournamentId) {
        List<Place> list = List.copyOf(entryLists.get(tournamentId));
        return new Board("Fake Cup", 8, list.subList(0, Math.min(8, list.size())),
                list.size() <= 8 ? List.of() : list.subList(8, list.size()));
    }

    /** The fake has no network: a cut ends at once. */
    @Override
    public void apply(Fault fault, Runnable whenRestored) {
        if (fault.kind() == Fault.Kind.CUT) {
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
        sagaTypes.put(saga, sagaType);
        bookingOrder.add(saga);
        return Attempt.started(saga);
    }

    /**
     * What booking-service does with rain (ADR 0013), at once: every confirmed outdoor booking in the window is rained
     * out; the earliest moves to indoor-1 if it is free then, the others are cancelled, refunded and released.
     */
    @Override
    public void rain(Instant from, Instant until) {
        List<UUID> hit = bookingOrder.stream().map(bookings::get)
                .filter(b -> b.status().equals("CONFIRMED") && !b.courtId().startsWith("indoor"))
                .filter(b -> !b.startsAt().isBefore(from) && b.startsAt().isBefore(until))
                .map(Booking::id).toList();
        hit.forEach(id -> report(id, sagaTypes.get(id), "booking-service", "RAIN_OUT", false, false, "RAINED_OUT", null));
        for (UUID id : hit) {
            Booking booking = bookings.get(id);
            String sagaType = sagaTypes.get(id);
            if (slotStatus("indoor-1", null, booking.startsAt()).equals("FREE")) {
                bookings.put(id, new Booking(id, "CONFIRMED", null, "indoor-1", booking.startsAt()));
                report(id, sagaType, "booking-service", "MOVE_INDOORS", false, false, "RAINED_OUT", null);
                continue;
            }
            bookings.put(id, new Booking(id, "CANCELLED", "RAINED_OUT", booking.courtId(), booking.startsAt()));
            report(id, sagaType, "booking-service", "CANCEL_BOOKING", true, false, "RAINED_OUT", null);
            charges.put(id, charges.get(id).stream().map(charge -> {
                report(id, sagaType, "payment-service", "REFUND_SHARE", true, false, null, charge.playerId());
                return new ServiceStates.Charge(charge.playerId(), "REFUNDED");
            }).toList());
            report(id, sagaType, "player-service", "RELEASE_QUOTA", true, false, null, null);
        }
    }

    /** The gateway (ADR 0014): five attempts per player, then 429; one hold per court and time, the rest 409. */
    @Override
    public Answer attempt(String sagaType, String courtId, Instant startsAt, List<String> playerIds) {
        if (attemptsAtTheGate.computeIfAbsent(playerIds.getFirst(), p -> new java.util.concurrent.atomic.AtomicInteger())
                .incrementAndGet() > 5) {
            return new Answer(429, Optional.empty());
        }
        String slot = courtId + "@" + startsAt;
        UUID ticket = UUID.randomUUID();
        if (holds.putIfAbsent(slot, ticket) != null) {
            return new Answer(409, Optional.empty());
        }
        UUID booking = book(sagaType, courtId, startsAt, playerIds).bookingId().orElseThrow();
        return new Answer(202, Optional.of(booking));
    }

    @Override
    public Optional<Booking> booking(UUID bookingId) {
        return Optional.ofNullable(bookings.get(bookingId));
    }

    @Override
    public String slotStatus(String courtId, LocalDate clubDate, Instant startsAt) {
        if (lessonCourts.contains(courtId + "@" + startsAt)) {
            return "BOOKED";
        }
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
        report(saga, sagaType, service, step, compensation, rejected, reason, player, player == null ? null : 600L);
    }

    private void report(UUID saga, String sagaType, String service, String step, boolean compensation, boolean rejected,
                        String reason, String player, Long cents) {
        String json = """
                {"stepId":"%s","sagaId":"%s","sagaType":"%s","service":"%s","step":"%s","compensation":%s,
                 "outcome":"%s"%s%s%s,"occurredAt":"%s"}""".formatted(UUID.randomUUID(), saga, sagaType, service, step,
                compensation, rejected ? "REJECTED" : "DONE", reason == null ? "" : ",\"reason\":\"" + reason + "\"",
                player == null ? "" : ",\"playerId\":\"" + player + "\"",
                cents == null ? "" : ",\"amountCents\":" + cents, Instant.now());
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
