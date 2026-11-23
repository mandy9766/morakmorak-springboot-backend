-- DBeaver: use build/portfolio-*/dbeaver-connection.json (isolated capture DB only).
-- Execute while a k6 load run is in progress. Keep autocommit enabled.
SHOW FULL PROCESSLIST;

SELECT NOW(6) AS observed_at, ENGINE_TRANSACTION_ID, THREAD_ID,
       OBJECT_NAME, INDEX_NAME, LOCK_TYPE, LOCK_MODE, LOCK_STATUS, LOCK_DATA
FROM performance_schema.data_locks
WHERE OBJECT_SCHEMA = 'morak'
  AND OBJECT_NAME = 'auction' AND LOCK_TYPE = 'RECORD'
ORDER BY LOCK_DATA, LOCK_STATUS, ENGINE_TRANSACTION_ID;

SELECT NOW(6) AS observed_at,
       waiting.ENGINE_TRANSACTION_ID AS waiting_trx,
       blocking.ENGINE_TRANSACTION_ID AS blocking_trx,
       waiting.OBJECT_NAME, waiting.INDEX_NAME, waiting.LOCK_DATA,
       waiting.LOCK_MODE, waiting.LOCK_STATUS
FROM performance_schema.data_lock_waits relationship
JOIN performance_schema.data_locks waiting
  ON waiting.ENGINE = relationship.ENGINE
 AND waiting.ENGINE_LOCK_ID = relationship.REQUESTING_ENGINE_LOCK_ID
JOIN performance_schema.data_locks blocking
  ON blocking.ENGINE = relationship.ENGINE
 AND blocking.ENGINE_LOCK_ID = relationship.BLOCKING_ENGINE_LOCK_ID
WHERE waiting.OBJECT_SCHEMA = 'morak' AND waiting.OBJECT_NAME = 'auction';

-- After a run: winning bid, highest accepted bid, and held balance.
SELECT a.auction_id, a.current_price, a.winning_bid_id,
       b.member_id AS winning_member, b.bid_price, b.status,
       (SELECT MAX(other.bid_price) FROM bid other WHERE other.auction_id=a.auction_id) AS highest_bid,
       w.held AS winner_held
FROM auction a JOIN bid b ON b.bid_id=a.winning_bid_id
JOIN wallet w ON w.member_id=b.member_id;

SELECT w.member_id, w.available, w.held,
       COALESCE((SELECT SUM(b.bid_price) FROM bid b
                 WHERE b.member_id=w.member_id AND b.status='WINNING'), 0) AS expected_held
FROM wallet w JOIN member m USING(member_id)
WHERE m.email LIKE 'bidder-%@portfolio.example'
  AND (w.held<>COALESCE((SELECT SUM(b.bid_price) FROM bid b
                        WHERE b.member_id=w.member_id AND b.status='WINNING'), 0)
       OR w.available+w.held<>1000000000000 OR w.available<0 OR w.held<0);
