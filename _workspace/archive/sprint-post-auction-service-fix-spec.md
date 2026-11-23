# sprint-post-auction-service-fix-spec.md — PostService→AuctionMapper 직접 호출 제거

> **입력**: Codex(구현자). 이 스펙만 보고 작업한다.
> **목적**: 검증에서 발견된 **유일한 실질 규칙 위반** 해소 — `PostService`(post 도메인)가
> 다른 도메인(auction)의 `AuctionMapper`를 **직접 주입/호출**하는 것을 금지한다(CLAUDE.md §10 금지 패턴 ②).
> **방식**: auction 패키지에 얇은 `AuctionService`를 두고, PostService는 Mapper 대신 그 Service만 호출한다.
> **검증 게이트**: macOS 환경이므로 `./gradlew build` / `./gradlew test`로 검증한다(`.bat` 아님).

---

## 0. 배경 (왜 이 작업인가)

- 규칙(CLAUDE.md §10): **서비스는 다른 도메인의 Mapper를 직접 호출하지 않는다.** 상대 도메인의 Service를 경유한다.
- 현재 위반: [`post/service/PostService.java`](../src/main/java/com/ssafy/nanum/post/service/PostService.java)가
  `com.ssafy.nanum.auction.repository.AuctionMapper`를 생성자 주입하고 3곳에서 직접 호출한다.
  - `create(...)` L113-121 — 경매 게시글이면 `auctionMapper.insert(...)`
  - `findAuction(Post)` L309-314 — `auctionMapper.findByPostId(...)`
  - `toListResponses(List<Post>)` L68-81 — `auctionMapper.listByPostIds(...)` (목록 N+1 제거용 1회 IN 조회)
- auction은 **핵심 도메인(전술 DDD)** 이나 현재는 게시글 등록용 최소 mapper만 존재한다(입찰/마감 Service는 Sprint 4).
  이번 작업은 **입찰 로직을 만들지 않는다.** 오직 위 3개 호출을 감싸는 **얇은 application 서비스**만 추가해 의존 방향을 바로잡는다.

### 절대 하지 말 것 (범위 밖)
- Auction 애그리거트/입찰/즉시구매/마감 스케줄러 구현 ❌ (Sprint 4)
- `AuctionMapper`의 SQL/시그니처 변경 ❌
- `PostListResponse` / `PostDetailResponse`의 `from(...)` 시그니처 변경 ❌ (계속 `Auction` 도메인 객체를 받는다)
- post의 다른 로직(이미지 diff, 찜, 상태전이) 손대기 ❌
- 무관한 포맷팅/리팩터링 ❌

---

## T01 — `AuctionService` 신설 (auction 도메인의 application 레이어)

**파일(신규)**: `src/main/java/com/ssafy/nanum/auction/application/AuctionService.java`

**레이어 책임**: auction 핵심 도메인의 application 서비스. `AuctionMapper`를 이 패키지 안에 숨기고,
다른 컨텍스트(post)에는 Service만 노출한다. 비즈니스 규칙 없음(현 단계는 등록/조회 위임만).

**클래스 골격**
```java
package com.ssafy.nanum.auction.application;

@Service
@Transactional(readOnly = true)
public class AuctionService {

    private final AuctionMapper auctionMapper;   // 같은 도메인이므로 직접 주입 OK

    public AuctionService(AuctionMapper auctionMapper) { ... }

    /** 게시글 등록 트랜잭션 안에서 호출됨(전파 REQUIRED). 경매 row 생성. */
    @Transactional
    public Auction createForPost(Long postId, Long startPrice, Long buyNowPrice, java.time.LocalDateTime endAt) {
        Auction auction = Auction.create(postId, startPrice, buyNowPrice, endAt);
        auctionMapper.insert(auction);
        return auction;
    }

    /** 단건 조회 — 경매글이 아니거나 없으면 null. (PostService.findAuction 대체) */
    public Auction findByPostId(Long postId) {
        return auctionMapper.findByPostId(postId).orElse(null);
    }

    /** 목록 N+1 제거용 1회 IN 조회 → postId 기준 Map. 빈 입력이면 빈 Map. (CLAUDE.md §12) */
    public java.util.Map<Long, Auction> mapByPostIds(java.util.List<Long> postIds) {
        if (postIds == null || postIds.isEmpty()) {
            return java.util.Map.of();
        }
        return auctionMapper.listByPostIds(postIds).stream()
            .collect(java.util.stream.Collectors.toMap(Auction::getPostId, a -> a));
    }
}
```
- `Auction.create(...)`, `AuctionMapper`의 현재 시그니처(`insert`/`findByPostId`/`listByPostIds`)를 **그대로** 쓴다.
- 인자 타입(`startPrice`/`buyNowPrice`의 Long 등)은 현재 `PostService.create`가 `request.startPrice()` 등을 넘기는 타입과 동일하게 맞춘다.

---

## T02 — `PostService`에서 AuctionMapper 제거, AuctionService 주입으로 교체

**파일(수정)**: `src/main/java/com/ssafy/nanum/post/service/PostService.java`

1. **import/필드/생성자 교체**
   - 제거: `import com.ssafy.nanum.auction.repository.AuctionMapper;`, 필드 `auctionMapper`, 생성자 파라미터.
   - 추가: `import com.ssafy.nanum.auction.application.AuctionService;`, 필드 `private final AuctionService auctionService;`, 생성자 파라미터.
   - `import com.ssafy.nanum.auction.domain.Auction;` 는 **유지**(반환 타입으로 계속 사용).

2. **`create(...)` L113-121** — 경매 분기 교체:
   ```java
   if (post.getTradeType() == Post.TradeType.AUCTION) {
       auctionService.createForPost(
           post.getPostId(), request.startPrice(), request.buyNowPrice(), request.endAt());
   }
   ```

3. **`findAuction(Post)` L309-314** — 교체:
   ```java
   private Auction findAuction(Post post) {
       if (post.getTradeType() != Post.TradeType.AUCTION) {
           return null;
       }
       return auctionService.findByPostId(post.getPostId());
   }
   ```

4. **`toListResponses(List<Post>)` L68-81** — Map 조립을 AuctionService로 위임:
   ```java
   private List<PostListResponse> toListResponses(List<Post> posts) {
       List<Long> auctionPostIds = posts.stream()
           .filter(post -> post.getTradeType() == Post.TradeType.AUCTION)
           .map(Post::getPostId)
           .toList();
       Map<Long, Auction> auctionsByPostId = auctionService.mapByPostIds(auctionPostIds);
       return posts.stream()
           .map(post -> PostListResponse.from(post, auctionsByPostId.get(post.getPostId())))
           .toList();
   }
   ```
   - `java.util.Map` / `java.util.stream.Collectors` 인라인 FQN은 정리해도 되지만 **그 줄들에 한해서만** — 다른 곳 포맷 변경 금지.

5. 작업 후 PostService 안에 `auctionMapper`·`AuctionMapper` 참조가 **0건**이어야 한다.

---

## T03 — `@MapperScan` 확인 (변경 거의 없음)

**파일**: `src/main/java/com/ssafy/nanum/NanumApplication.java`
- `AuctionMapper`는 **계속** 스캔되어야 한다(이제 AuctionService가 사용). 기존 스캔 패키지에 auction repository가 이미 포함돼 있으면 **수정 불필요** — 확인만 하고 그대로 둔다.

---

## 검토 결과 손대지 말 것 (위반 아님 — Codex는 변경 금지)

- **PostController try/catch** ([`PostController.java` L54-59, L148-156](../src/main/java/com/ssafy/nanum/post/controller/PostController.java#L54-L156)):
  예외를 삼키지 않고 INSERT 실패 시 고아 이미지 보상 삭제 후 **원본 예외 재던짐**. §10 금지(예외 삼킴)의 취지에 부합 → **유지**.
- **CLAUDE.md §15 진행상태 표 drift**: 문서 갱신 건으로 기획자(Claude)가 별도 처리. **Codex 범위 아님.**

---

## DoD (완료 기준 — Codex 자가 검증)

```
[ ] 1. PostService에 AuctionMapper import/필드/호출이 0건 (grep 확인)
[ ] 2. AuctionService가 auction.application 패키지에 생성됨, 같은 도메인 Mapper만 주입
[ ] 3. 경매 등록/단건/목록 동작이 기존과 동일 (N+1 1회 IN 조회 유지)
[ ] 4. ./gradlew build 성공
[ ] 5. ./gradlew test 전부 통과 (현재 44개 그린 유지 — PostCreateIntegrationTest 포함)
[ ] 6. 응답/DTO 시그니처·외부 API 동작 변화 없음 (리팩터링만)
[ ] 7. docs/code-graph.md 갱신:
       - 인덱스: auction 상태를 "등록 application 서비스 + 최소 mapper"로 갱신
       - auction 앵커: 배선을 PostService→AuctionService→AuctionMapper 로 수정
       - post 앵커: list/getDetail/create의 auction 연결을 AuctionService 경유로 수정
[ ] 8. 체크리스트 짝 파일 동기화(해당 항목 있으면):
       docs/구현_체크리스트.md ↔ docs_taesun/구현_체크리스트_최태선.md
```

## 검증 명령 (macOS)
```bash
./gradlew build
./gradlew test
# 위반 잔존 여부
grep -rn "AuctionMapper" src/main/java/com/ssafy/nanum/post/   # → 결과 없어야 함
```

## 리뷰 (구현자 자가 통과 선언 금지)
- 구현 후 통과 선언은 별도 패스(`nanum-review` / `/code-review`)에서 DoD·§10 의존 방향을 재검증한다.
