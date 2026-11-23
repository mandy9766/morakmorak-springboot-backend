CREATE TABLE point_ledger (
    ledger_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    member_id BIGINT NOT NULL,
    type VARCHAR(20) NOT NULL,
    amount BIGINT NOT NULL,
    ref_key VARCHAR(100),
    ref_type VARCHAR(20),
    ref_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_ledger_member
        FOREIGN KEY (member_id)
        REFERENCES member(member_id),
    CONSTRAINT ck_ledger_type
        CHECK (type IN ('DEPOSIT', 'HOLD', 'RELEASE', 'SETTLE', 'BUYNOW'))
);

CREATE INDEX idx_ledger_member_created ON point_ledger (member_id, created_at);
