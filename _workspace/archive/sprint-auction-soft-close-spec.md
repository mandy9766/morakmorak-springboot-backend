# Sprint Spec — 경매 마감 자동 연장 (soft-close / anti-sniping)

> 입력: Codex 구현용. 출력: 마감 임박 입찰 시 마감시간을 자동 연장해 막판 스나이핑을 방지하고,
> 경매 구독자/입찰자에게 연장 사실을 알린다.
> 패턴: eBay 'Going, going, gone' / 야후옥션 popcorn bidding 의 표준 soft-close.

생성: 2026-06-22 / 연장 방식 결정: **now + 60초** (막판 입찰마다 항상 최소 1분 남도록 보장)

---

## 0. 배경 (as-built)

- 입찰 성공 경로: `AuctionController.requestBid → AuctionService.placeBid(@DistributedLock,@Transactional NOT_SUPPORTED) → AuctionConfirmProcessor.confirmBid(@Transactional, FOR UPDATE) → Auction.placeBid(domain)`.
- 도메인 이벤트는 `Auction.pullEvents()` 로 수집 → `AuctionConfirmProcessor.publishEvents()` 가 발행 → `AuctionEventListener` 가 `AFTER_COMMIT` 으로 소비(WebSocket 브로드캐스트 + `NotificationService`).
- 현재 `Auction` 에 `endAt` 은 있으나 **연장 로직 없음**. `validateOpen` 이 `now < endAt` 만 검사.
- WebSocket 브로드캐스트 DTO: `AuctionBidBroadcast(auctionId, postId, price, type)`, 토픽 `/topic/auction/{auctionId}`.

---

## 규칙

- 연장 윈도우 = **60초**(상수). 입찰 성공 시 **남은 시간 ≤ 60초**면 `endAt = now + 60초` 로 갱신.
- 즉시구매(`buyNow`)는 경매를 종료(RESERVED)시키므로 **연장 대상 아님**. 입찰(`placeBid`)에서만.
- 연장은 **입찰이 유효해 성공한 경우에만**(가격 검증 통과 후). 거부된 입찰은 연장 없음.
- 동시성: 연장은 `confirmBid` 의 `FOR UPDATE` 트랜잭션 안에서 일어나므로 추가 락 불필요.
- 마감 스케줄러(`AuctionCloseScheduler`)는 `endAt` 기준으로 닫으므로 연장과 자동 정합. 별도 수정 불필요(확인만).

---

## 태스크

### T1. 도메인 — `Auction` 에 연장 로직 + 이벤트
- 파일: `auction/domain/Auction.java`
- 상수: `private static final Duration SOFT_CLOSE_WINDOW = Duration.ofSeconds(60);`
- 메서드 추가:
  ```java
  // placeBid 성공 처리 말미(currentPrice/winningBid 갱신 후)에서 호출
  private void extendIfClosingSoon(LocalDateTime now) {
      if (status != Status.OPEN) return;
      if (now.isBefore(endAt.minus(SOFT_CLOSE_WINDOW))) return; // 남은 시간 > 60초면 연장 안 함
      LocalDateTime newEndAt = now.plus(SOFT_CLOSE_WINDOW);
      if (!newEndAt.isAfter(endAt)) return; // 안전장치: 단조 증가만
      this.endAt = newEndAt;
      events.add(new AuctionExtended(auctionId, postId, endAt));
  }
  ```
- `placeBid(...)` 마지막에 `extendIfClosingSoon(now);` 호출 추가. (validateBid 통과 후 상태 갱신 뒤)
- ⚠️ `setEndAt` 직접 호출 금지 — 도메인 메서드(`extendIfClosingSoon`)로만 변경(§10 상태 외부 set 금지).

### T2. 도메인 이벤트 — `AuctionExtended`
- 파일: `auction/domain/event/AuctionExtended.java`
  ```java
  public record AuctionExtended(Long auctionId, Long postId, LocalDateTime newEndAt) {}
  ```

### T3. 영속화 확인 — `endAt` 갱신 보장
- `AuctionConfirmProcessor.confirmBid` 는 `placeBid` 직후 `auctionRepository.save(auction)` 호출 → 이미 영속화 경로 존재.
- **확인 필요**: `AuctionMapper.xml` 의 update(저장) 쿼리가 `end_at` 컬럼을 갱신하는지. 누락 시 update SET 절에 `end_at = #{endAt}` 추가.

### T4. 리스너 — 브로드캐스트 + 알림
- 파일: `auction/application/AuctionEventListener.java`
- 핸들러 추가:
  ```java
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void handle(AuctionExtended event) {
      messagingTemplate.convertAndSend(
          "/topic/auction/" + event.auctionId(),
          new AuctionExtendedBroadcast(event.auctionId(), event.postId(), event.newEndAt(), "AUCTION_EXTENDED"));
      // 입찰 참여자에게 알림
      for (Long bidderId : auctionQuery.listDistinctBidderIds(event.auctionId())) {
          notificationService.notifyAuctionExtended(bidderId, event.postId(), event.newEndAt());
      }
  }
  ```
- 브로드캐스트 DTO 신규: `auction/dto/AuctionExtendedBroadcast.java`
  ```java
  public record AuctionExtendedBroadcast(Long auctionId, Long postId, LocalDateTime newEndAt, String type) {}
  ```
  (기존 `AuctionBidBroadcast` 를 재사용하지 않는 이유: payload 가 price 가 아니라 newEndAt)

### T5. 알림 서비스 — `notifyAuctionExtended`
- 파일: `notification/service/NotificationService.java`
- 메서드 추가: `void notifyAuctionExtended(Long memberId, Long postId, LocalDateTime newEndAt)` — 기존 `notify*` 패턴(알림 이벤트 적재) 동일하게.
- 알림 타입/문구: "경매 마감이 연장되었습니다" 류. 기존 알림 enum/타입 컨벤션 따를 것.

### T6. 입찰자 목록 조회 — `listDistinctBidderIds`
- **확인 필요**: 경매의 distinct 입찰자 member_id 목록 조회. `BidMapper` 또는 `MyBidQueryMapper` 에 있는지 확인 후 없으면 추가:
  ```sql
  SELECT DISTINCT member_id FROM bid WHERE auction_id = #{auctionId}
  ```
- 핵심 도메인 규칙(§10): 리스너가 Mapper 를 직접 호출하지 않도록 application 계층 조회 메서드(예: `AuctionService.listBidders` 또는 별도 query 서비스) 경유 권장. (간단 조회라 query 서비스로 묶어도 됨 — 배선은 code-graph 와 일관되게)

### T7. 테스트
- 파일: `src/test/.../auction/`
- 케이스:
  - 남은 시간 90초에 입찰 → `endAt` 변화 없음, `AuctionExtended` 미발행
  - 남은 시간 30초에 입찰 → `endAt == now+60초`, `AuctionExtended` 1건 발행
  - 연장 후 다시 막판 입찰 → 또 60초 연장(단조 증가)
  - 거부되는 입찰(낮은 가격) → 연장 없음
  - 마감 스케줄러: 연장된 `endAt` 이후에만 닫히는지(회귀)

---

## DoD
```
[ ] 남은 시간 ≤ 60초 입찰 성공 시에만 endAt = now+60초
[ ] buyNow / 거부된 입찰은 연장 안 함
[ ] endAt 이 DB에 실제로 영속화됨(AuctionMapper update에 end_at 포함)
[ ] AuctionExtended 이벤트가 AFTER_COMMIT 으로 브로드캐스트(/topic/auction/{id}) + 입찰자 알림
[ ] 상태 직접 set 금지 — extendIfClosingSoon 도메인 메서드로만 endAt 변경
[ ] 마감 스케줄러가 연장된 endAt 기준으로 동작(회귀 통과)
[ ] 동시 막판 입찰에서 endAt 단조 증가(역행 없음)
```

## 변경 후 code-graph 갱신
- auction 앵커: placeBid 경로에 `extendIfClosingSoon` + `AuctionExtended` 이벤트 → 리스너 브로드캐스트/알림 추가 기록.
