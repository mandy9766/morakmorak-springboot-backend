CREATE TABLE wallet_charge (
    charge_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    member_id BIGINT NOT NULL,
    amount BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'READY',
    pg_provider VARCHAR(50) NOT NULL,
    pg_order_id VARCHAR(255) NOT NULL,
    pg_payment_key VARCHAR(255),
    failure_code VARCHAR(100),
    failure_message VARCHAR(255),
    requested_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    approved_at DATETIME,
    failed_at DATETIME,
    canceled_at DATETIME,
    refunded_at DATETIME,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_wallet_charge_member
        FOREIGN KEY (member_id)
        REFERENCES member(member_id),
    CONSTRAINT uk_wallet_charge_order
        UNIQUE (pg_order_id),
    CONSTRAINT uk_wallet_charge_payment
        UNIQUE (pg_payment_key),
    CONSTRAINT ck_wallet_charge_status
        CHECK (status IN ('READY', 'APPROVED', 'FAILED', 'CANCELED', 'REFUNDED')),
    CONSTRAINT ck_wallet_charge_amount
        CHECK (amount > 0),

    INDEX idx_wallet_charge_member_created (member_id, created_at),
    INDEX idx_wallet_charge_status_created (status, created_at)
);
