ALTER TABLE message
DROP CHECK chk_message_type;

ALTER TABLE message
ADD CONSTRAINT chk_message_type
CHECK (message_type IN ('TEXT', 'IMAGE', 'SYSTEM', 'LOCATION'));

CREATE TABLE message_location (
    message_id BIGINT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    address VARCHAR(255),
    latitude DECIMAL(10,7) NOT NULL,
    longitude DECIMAL(10,7) NOT NULL,
    provider VARCHAR(20),
    place_id VARCHAR(100),

    CONSTRAINT fk_message_location_message
        FOREIGN KEY (message_id)
        REFERENCES message(message_id)
);
