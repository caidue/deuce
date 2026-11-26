-- Payout reversals (ADR 0021): a cancelled lesson takes its payouts back from coach and club.
ALTER TABLE payout ADD COLUMN status varchar(16) NOT NULL DEFAULT 'PAID' CHECK (status IN ('PAID', 'REVERSED'));
ALTER TABLE payout ADD COLUMN reversed_at timestamptz;
ALTER TABLE payout ADD COLUMN reversal_reference varchar(64);

ALTER TABLE psp_transaction DROP CONSTRAINT psp_transaction_status_check;
ALTER TABLE psp_transaction ADD CONSTRAINT psp_transaction_status_check
    CHECK (status IN ('CAPTURED', 'DECLINED', 'REFUNDED', 'PAID_OUT', 'PAYOUT_REVERSED'));
