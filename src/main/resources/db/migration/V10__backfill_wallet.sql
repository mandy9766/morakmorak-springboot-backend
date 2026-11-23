INSERT INTO wallet (member_id, available, held, version)
SELECT m.member_id, 0, 0, 0
FROM member m
WHERE NOT EXISTS (
    SELECT 1
    FROM wallet w
    WHERE w.member_id = m.member_id
);
