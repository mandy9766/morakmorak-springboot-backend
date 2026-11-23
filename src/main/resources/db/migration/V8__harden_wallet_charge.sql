ALTER TABLE member
    ADD COLUMN payment_customer_key VARCHAR(50);

CREATE UNIQUE INDEX uk_member_payment_customer_key ON member (payment_customer_key);

ALTER TABLE wallet_charge
    DROP CHECK ck_wallet_charge_status;

ALTER TABLE wallet_charge
    ADD COLUMN customer_key VARCHAR(50),
    ADD COLUMN idempotency_key VARCHAR(100),
    ADD COLUMN last_checked_at DATETIME,
    ADD COLUMN unknown_at DATETIME,
    ADD COLUMN expired_at DATETIME;

UPDATE wallet_charge
SET customer_key = CONCAT('legacy-', charge_id)
WHERE customer_key IS NULL;

ALTER TABLE wallet_charge
    MODIFY customer_key VARCHAR(50) NOT NULL,
    ADD CONSTRAINT ck_wallet_charge_status
        CHECK (status IN ('READY', 'CONFIRMING', 'APPROVED', 'FAILED', 'UNKNOWN', 'EXPIRED', 'CANCELED', 'REFUNDED'));

CREATE INDEX idx_wallet_charge_recoverable ON wallet_charge (status, updated_at);
