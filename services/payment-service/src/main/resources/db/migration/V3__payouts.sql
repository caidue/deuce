-- Payouts (ADR 0018): money the club collected, paid out to coaches and the club. Only paid payouts are kept; a
-- failed attempt leaves nothing behind and is retried with the same key.
CREATE TABLE payout (
    id                 uuid         PRIMARY KEY,
    reference          uuid         NOT NULL,
    payee              varchar(255) NOT NULL,
    amount_cents       bigint       NOT NULL CHECK (amount_cents > 0),
    idempotency_key    varchar(255) NOT NULL UNIQUE,
    provider_reference varchar(64)  NOT NULL,
    paid_at            timestamptz  NOT NULL
);

CREATE INDEX payout_by_reference ON payout (reference);

-- The provider's ledger records payouts too.
ALTER TABLE psp_transaction DROP CONSTRAINT psp_transaction_status_check;
ALTER TABLE psp_transaction ADD CONSTRAINT psp_transaction_status_check
    CHECK (status IN ('CAPTURED', 'DECLINED', 'REFUNDED', 'PAID_OUT'));
