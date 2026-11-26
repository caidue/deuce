-- Partial refunds (ADR 0022): a late lesson cancellation refunds the price minus the club's court fee.
ALTER TABLE charge ADD COLUMN refunded_cents bigint NOT NULL DEFAULT 0;
ALTER TABLE charge ALTER COLUMN status TYPE varchar(24);
ALTER TABLE psp_transaction ALTER COLUMN status TYPE varchar(24);
UPDATE charge SET refunded_cents = amount_cents WHERE status = 'REFUNDED';
ALTER TABLE charge DROP CONSTRAINT charge_status_check;
ALTER TABLE charge ADD CONSTRAINT charge_status_check
    CHECK (status IN ('CAPTURED', 'DECLINED', 'REFUNDED', 'PARTIALLY_REFUNDED'));

ALTER TABLE psp_transaction DROP CONSTRAINT psp_transaction_status_check;
ALTER TABLE psp_transaction ADD CONSTRAINT psp_transaction_status_check
    CHECK (status IN ('CAPTURED', 'DECLINED', 'REFUNDED', 'PARTIALLY_REFUNDED', 'PAID_OUT', 'PAYOUT_REVERSED'));
