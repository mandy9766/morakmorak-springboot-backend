ALTER TABLE donation_candidate
    ADD COLUMN message VARCHAR(300) NULL AFTER member_id;
