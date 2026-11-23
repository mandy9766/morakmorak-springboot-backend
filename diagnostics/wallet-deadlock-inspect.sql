-- DBeaver: 127.0.0.1:13308 / database morak / root / diagnostic.
-- This is the separate wallet replay database, not the auction capture DB.
SELECT VERSION(), @@transaction_isolation;

SELECT member_id, available, held, version
FROM morak.wallet ORDER BY member_id;

-- Run while the test is paused at shared-locks or upgrade-wait.
SELECT ENGINE_TRANSACTION_ID AS trx_id, THREAD_ID,
       OBJECT_NAME, INDEX_NAME, LOCK_TYPE, LOCK_MODE, LOCK_STATUS, LOCK_DATA
FROM performance_schema.data_locks
WHERE OBJECT_SCHEMA='morak' AND OBJECT_NAME='wallet' AND LOCK_TYPE='RECORD'
ORDER BY LOCK_DATA, ENGINE_TRANSACTION_ID, LOCK_STATUS;

SELECT r.ENGINE_TRANSACTION_ID AS waiting_trx,
       b.ENGINE_TRANSACTION_ID AS blocking_trx,
       r.LOCK_DATA, r.LOCK_MODE AS requested_mode, b.LOCK_MODE AS held_mode
FROM performance_schema.data_lock_waits w
JOIN performance_schema.data_locks r
  ON r.ENGINE=w.ENGINE AND r.ENGINE_LOCK_ID=w.REQUESTING_ENGINE_LOCK_ID
JOIN performance_schema.data_locks b
  ON b.ENGINE=w.ENGINE AND b.ENGINE_LOCK_ID=w.BLOCKING_ENGINE_LOCK_ID
WHERE r.OBJECT_SCHEMA='morak' AND r.OBJECT_NAME='wallet';

-- After reproduction: open Status -> LATEST DETECTED DEADLOCK.
SHOW ENGINE INNODB STATUS;

-- Counter is cumulative: compare the before/after delta, not its absolute value.
SELECT NAME, `COUNT`, STATUS
FROM information_schema.innodb_metrics WHERE NAME='lock_deadlocks';
