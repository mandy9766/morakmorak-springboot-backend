ALTER TABLE chat_room
ADD COLUMN last_message_id BIGINT;

CREATE INDEX idx_chat_room_last_message_id
ON chat_room (last_message_id);
