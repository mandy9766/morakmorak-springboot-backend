CREATE TABLE wallet (
    member_id BIGINT NOT NULL PRIMARY KEY,
    available BIGINT NOT NULL DEFAULT 0,
    held BIGINT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_wallet_member
        FOREIGN KEY (member_id)
        REFERENCES member(member_id),
    CONSTRAINT ck_wallet_nonneg
        CHECK (available >= 0 AND held >= 0)
);
