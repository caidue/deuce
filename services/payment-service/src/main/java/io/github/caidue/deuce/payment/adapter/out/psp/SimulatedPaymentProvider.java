package io.github.caidue.deuce.payment.adapter.out.psp;

import io.github.caidue.deuce.payment.domain.PayeeUnreachable;
import io.github.caidue.deuce.payment.application.command.port.PaymentProvider;
import io.github.caidue.deuce.payment.application.command.port.ProviderControls;
import io.github.caidue.deuce.payment.application.command.port.ProviderFaults;
import io.github.caidue.deuce.payment.application.command.port.ProviderResult;
import io.github.caidue.deuce.payment.application.query.port.FaultsReadModel;
import io.github.caidue.deuce.payment.application.query.view.FaultsView;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import jakarta.transaction.Transactional.TxType;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A payment provider inside payment-service, for the lab. It behaves like an external one: every call commits in
 * its own transaction (what is captured stays captured), and it remembers idempotency keys. Faults are set at
 * runtime and kept in memory.
 */
@ApplicationScoped
class SimulatedPaymentProvider implements PaymentProvider, ProviderControls, FaultsReadModel {

    private final EntityManager entityManager;
    private final Clock clock;
    private final AtomicReference<ProviderFaults> faults = new AtomicReference<>(ProviderFaults.NONE);

    SimulatedPaymentProvider(EntityManager entityManager, Clock clock) {
        this.entityManager = entityManager;
        this.clock = clock;
    }

    @Override
    @Transactional(TxType.REQUIRES_NEW)
    public ProviderResult charge(String idempotencyKey, String playerId, long amountCents) {
        ProviderFaults current = faults.get();
        pause(current.delayMillis());
        List<PspTransactionEntity> earlier = entityManager
                .createQuery("select t from PspTransactionEntity t where t.idempotencyKey = :key", PspTransactionEntity.class)
                .setParameter("key", idempotencyKey)
                .getResultList();
        PspTransactionEntity transaction = earlier.isEmpty() ? null : earlier.getFirst();
        if (transaction == null) {
            transaction = new PspTransactionEntity();
            transaction.reference = UUID.randomUUID();
            transaction.idempotencyKey = idempotencyKey;
            transaction.playerId = playerId;
            transaction.amountCents = amountCents;
            transaction.status = current.declinedPlayers().contains(playerId) ? "DECLINED" : "CAPTURED";
            transaction.createdAt = clock.instant();
            entityManager.persist(transaction);
        }
        return transaction.status.equals("DECLINED")
                ? ProviderResult.declined()
                : ProviderResult.approved(transaction.reference.toString());
    }

    @Override
    @Transactional(TxType.REQUIRES_NEW)
    public void refund(String reference, long amountCents) {
        pause(faults.get().delayMillis());
        PspTransactionEntity transaction = entityManager.find(PspTransactionEntity.class, UUID.fromString(reference));
        if (transaction != null && transaction.status.equals("CAPTURED")) {
            transaction.status = amountCents >= transaction.amountCents ? "REFUNDED" : "PARTIALLY_REFUNDED";
        }
    }

    @Override
    @Transactional(TxType.REQUIRES_NEW)
    public void refund(String reference) {
        pause(faults.get().delayMillis());
        PspTransactionEntity transaction = entityManager.find(PspTransactionEntity.class, UUID.fromString(reference));
        if (transaction != null && transaction.status.equals("CAPTURED")) {
            transaction.status = "REFUNDED";
        }
    }

    @Override
    @Transactional(TxType.REQUIRES_NEW)
    public String payOut(String idempotencyKey, String payee, long amountCents) {
        ProviderFaults current = faults.get();
        pause(current.delayMillis());
        List<PspTransactionEntity> earlier = entityManager
                .createQuery("select t from PspTransactionEntity t where t.idempotencyKey = :key", PspTransactionEntity.class)
                .setParameter("key", idempotencyKey)
                .getResultList();
        if (!earlier.isEmpty()) {
            return earlier.getFirst().reference.toString();
        }
        if (current.unreachablePayees().contains(payee)) {
            throw new PayeeUnreachable(payee);
        }
        PspTransactionEntity transaction = new PspTransactionEntity();
        transaction.reference = UUID.randomUUID();
        transaction.idempotencyKey = idempotencyKey;
        transaction.playerId = payee;
        transaction.amountCents = amountCents;
        transaction.status = "PAID_OUT";
        transaction.createdAt = clock.instant();
        entityManager.persist(transaction);
        return transaction.reference.toString();
    }

    @Override
    @Transactional(TxType.REQUIRES_NEW)
    public String reversePayout(String idempotencyKey, String payee, long amountCents) {
        ProviderFaults current = faults.get();
        pause(current.delayMillis());
        List<PspTransactionEntity> earlier = entityManager
                .createQuery("select t from PspTransactionEntity t where t.idempotencyKey = :key", PspTransactionEntity.class)
                .setParameter("key", idempotencyKey)
                .getResultList();
        if (!earlier.isEmpty()) {
            return earlier.getFirst().reference.toString();
        }
        if (current.unreachablePayees().contains(payee)) {
            throw new PayeeUnreachable(payee);
        }
        PspTransactionEntity transaction = new PspTransactionEntity();
        transaction.reference = UUID.randomUUID();
        transaction.idempotencyKey = idempotencyKey;
        transaction.playerId = payee;
        transaction.amountCents = amountCents;
        transaction.status = "PAYOUT_REVERSED";
        transaction.createdAt = clock.instant();
        entityManager.persist(transaction);
        return transaction.reference.toString();
    }

    @Override
    public void set(ProviderFaults newFaults) {
        faults.set(newFaults);
    }

    @Override
    public FaultsView current() {
        ProviderFaults current = faults.get();
        return new FaultsView(current.declinedPlayers(), current.delayMillis(), current.unreachablePayees());
    }

    private static void pause(long millis) {
        if (millis > 0) {
            try {
                Thread.sleep(millis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("interrupted while simulating provider latency", e);
            }
        }
    }
}
