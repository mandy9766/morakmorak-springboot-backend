# sprint-2-post-review-fix-spec.md — Sprint 2(게시글/이미지/찜) 리뷰 & 수정 스펙

> 작성: 기획·총괄(리뷰) / 대상: Codex(수정 구현)
> 리뷰 범위: `post` 도메인 전체 + `auction` row 생성 연동 + `global/storage`
> 결론: **기능은 동작하나 컨벤션 위반 1건(N+1)·정합성 버그 1건(찜 목록 상태필터)·트랜잭션 안전성 보완 필요.** 아래 F1~F2는 반드시 수정, F3~F6은 권장.

---

## 0. 먼저 — 정상 구현 확인된 부분 (건드리지 말 것)

- ✅ 정렬(`sort`)은 XML `<choose>` 화이트리스트 — **SQL 인젝션 안전**. keyword/category 등 모두 `#{}` 바인딩.
- ✅ 파일 업로드 검증 정상: `LocalFileStorage` MIME 화이트리스트(png/jpeg/webp) + 5MB + 10장 제한 (CLAUDE.md §11 충족).
- ✅ 찜 동시성: `exists` 선검사 + `DuplicateKeyException` catch + `syncFavoriteCount`(COUNT 재계산)로 경쟁 안전. `uk_post_favorite` 활용.
- ✅ ERD 정합: post.`location`, auction(start_price/current_price/buy_now_price/bid_unit/end_at), `idx_post_favorite_member_created` 등 컬럼·인덱스 일치. `Auction.create`가 `current_price=start_price`, `bid_unit=100` 초기화 정상.
- ✅ ErrorCode 등록 완료: POST_NOT_FOUND / POST_NOT_EDITABLE / FAVORITE_DUPLICATED / FORBIDDEN.
- ✅ 상태 전이 가드 `canChangeStatus`는 CLAUDE.md §8 Post 전이표와 일치.

---

## 1. 수정 항목 (심각도 순)

### F1 [필수·HIGH] 목록 조회 N+1 쿼리 — CLAUDE.md §12 명시 위반
**위치**: `post/service/PostService.java:56-72` (`list`, `listFavorites`)
```java
postMapper.list(condition).stream()
    .map(post -> PostListResponse.from(post, findAuction(post)))  // ← post마다 auctionMapper.findByPostId 1회
```
**문제**: 게시글 N건(최대 50) 중 AUCTION이면 각각 `auctionMapper.findByPostId` 추가 호출 → 1(list) + N(auction) 쿼리. `listFavorites`도 동일. CLAUDE.md §12 "목록 API: N+1 쿼리 없음. JOIN 또는 ResultMap collection으로 해결" 위반.

**수정 지시** (둘 중 하나, **A 권장**):
- **A. 배치 조회**: `AuctionMapper`에 `list listByPostIds(@Param("postIds") List<Long> postIds)` 추가(`WHERE post_id IN (...)` + `<foreach>`). 서비스에서 AUCTION 타입 postId만 모아 한 번에 조회 → `Map<Long, Auction>`으로 매핑. postIds 비면 쿼리 생략.
- **B. JOIN + ResultMap**: `PostMapper.list`에서 `LEFT JOIN auction`으로 경매 컬럼까지 한 번에 select하고, 목록 전용 ResultMap(association)으로 매핑.
- 두 경로 모두 결과는 기존 `PostListResponse.from(post, auction)` 형태 유지. **단건 경로(`getDetail`)는 현행 `findByPostId` 유지**(N+1 아님).

---

### F2 [필수·MEDIUM-HIGH] 찜 목록이 `status=OPEN` 게시글만 노출 — 정합성 버그
**위치**: `post/repository/PostSearchCondition.java:20` + `mapper/post/FavoriteMapper.xml:55-57`
```java
condition.status = Post.Status.OPEN;   // of()가 무조건 OPEN 고정
```
`FavoriteMapper.listByMember`가 `condition.status`(=OPEN)를 필터로 적용 → **사용자가 찜한 글이 RESERVED/IN_TRADE/COMPLETED로 바뀌면 찜 목록에서 사라진다.** 메인 목록은 OPEN만 보이는 게 맞지만, **내 찜 목록은 상태와 무관하게 보여야** 추적이 된다(예약·완료된 찜도 확인).

**수정 지시**:
- `listFavorites` 경로에서는 `status=OPEN` 강제 필터를 **적용하지 않는다**. (`DELETED`/`HIDDEN`만 제외 권장 — 작성자가 지운/숨긴 글은 빼고 나머지 상태는 모두 노출.)
- 구현 방법(택1): (a) 찜 전용 조건 생성 메서드 `PostSearchCondition.forFavorites(...)`를 추가해 `status=null`(또는 제외 리스트)로 두고 XML에서 `status NOT IN ('DELETED','HIDDEN')` 처리, 또는 (b) `FavoriteMapper.listByMember`/`countByMember` 쿼리에서 OPEN 동등필터를 `p.status NOT IN ('DELETED','HIDDEN')`로 교체하고 `condition.status` 참조 제거.
- **메인 `GET /api/posts`(PostService.list)의 OPEN 필터는 그대로 유지** — 이건 의도된 동작.

> ⚠️ 이건 제품 결정 포함 — "찜 목록에 완료/취소된 글까지 보일지". 현재 코드는 **무조건 숨김**이라 거의 확실히 버그다. 위 지시(DELETED/HIDDEN만 제외)를 기본 채택하되, 다르게 가려면 기획에 먼저 확인.

---

### F3 [권장·MEDIUM] 게시글 등록 시 파일이 트랜잭션 밖에서 저장 → 실패 시 orphan
**위치**: `post/controller/PostController.java:51-53`
```java
postService.validateCreateRequest(request);                 // 1차 검증
List<StoredFile> storedImages = fileStorage.storeAll(...);  // 파일 디스크 저장 (TX 밖)
Post post = postService.create(memberId, request, storedImages);  // 여기서 DB INSERT (TX)
```
**문제**: `create()` 트랜잭션 안에서 DB INSERT가 실패(제약 위반 등)하면 이미 디스크에 쓴 이미지가 **고아 파일로 남는다**(보상 삭제 없음). 또 `validateCreateRequest`가 컨트롤러·서비스 양쪽에서 중복 호출됨.

**수정 지시**(MVP 허용 범위에서 택1):
- 최소: `create()` 내부에서 예외 발생 시 `fileStorage.delete(storedImages)`로 보상 삭제(`FileStorage`에 delete 시그니처 없으면 추가). 또는
- `PostService.create`를 try/catch로 감싸 실패 시 저장 파일 정리 후 rethrow.
- `validateCreateRequest` 중복 호출 정리: 컨트롤러에서 호출하는 이유(파일 저장 전 빠른 차단)가 유효하면 **서비스 `create()` 내부의 중복 `validateCreateRequest`만 제거**하고 컨트롤러 1회 유지. (단 `validateImages`는 서비스에 유지 — 저장 결과 검증)

---

### F4 [권장·LOW] 도메인 메서드 있는데 service가 raw setter 사용 — CLAUDE.md §10 금지③ 취지 위반
**위치**: `post/service/PostService.java`
- L171 `post.setStatus(newStatus)` → 도메인에 `Post.changeStatus(Status)` 존재하는데 미사용.
- L78 `post.setViewCount(...)`, L105 `post.setThumbnailImageUrl(...)` — 응답 동기화용 raw setter.
**문제**: Post는 단순 도메인(계층형)이라 setter 자체는 허용이나, **이미 의미 있는 도메인 메서드(`changeStatus`, `update`)가 있는데 setter로 우회**하면 §10 "상태 직접 세팅 금지" 취지에 어긋나고 일관성이 깨짐.
**수정 지시**: `changeStatus` 서비스 메서드는 `post.setStatus` → `post.changeStatus(newStatus)`로 교체. 조회수/썸네일 in-memory 갱신은 응답 일관성 목적이라 유지 가능하나, 가능하면 도메인에 `increaseView()` 헬퍼를 두고 사용.

---

### F5 [권장·LOW] 등록 시 INSERT 후 UPDATE로 썸네일 2회 쓰기
**위치**: `post/service/PostService.java:91-106`
`Post.create(..., null)`로 썸네일 null INSERT 후, 이미지 저장하고 `post.setThumbnailImageUrl(storedImages.get(0).url())` 다시 `postMapper.update(post)`. 첫 이미지 URL은 INSERT 전에 이미 알 수 있음.
**수정 지시**: `storedImages.get(0).url()`을 `Post.create`의 thumbnail 인자로 바로 넘겨 INSERT 1회로 처리(별도 update 제거). 단 이미지 검증(`validateImages`)을 INSERT 전에 수행하는 현재 순서 유지.

---

### F6 [확인·LOW] 상세 조회가 매 요청 쓰기 트랜잭션 + 조회수 중복 방지 없음
**위치**: `post/service/PostService.java:74-84` (`getDetail`, `@Transactional` write + `incrementView`)
- `incrementView`는 SQL 원자 증가라 동시성 정합은 OK. 다만 익명 포함 **모든 상세 GET이 쓰기 트랜잭션**이 됨.
- 동일 사용자 새로고침마다 +1 (중복 방지 없음). 체크리스트 2.3에서 "동일 세션 중복 방지는 후순위"로 명시했으므로 **지금 단계에선 보류 가능**.
**수정 지시**: 이번엔 수정 불필요(기록만). 추후 트래픽 증가 시 조회수는 비동기/세션 dedup으로 분리 고려.

---

## 2. 수정 후 검증 (DoD)

```bash
./gradlew test --tests "com.ssafy.nanum.post.*"
./gradlew build
```
- [x] F1: `AuctionMapper.listByPostIds`(IN 배치) 도입 — `PostService.toListResponses`가 경매 postId를 모아 1회 조회. 단건 `getDetail`은 `findByPostId` 유지.
- [x] F2: `PostSearchCondition.forFavorites`(status=null) + `FavoriteMapper.xml` `status NOT IN ('DELETED','HIDDEN')`. 회귀 테스트 `listMyFavoritesKeepsNonOpenPostsButExcludesDeleted` 추가(RESERVED 노출, DELETED 제외 검증).
- [x] F3: `PostController.create` try/catch로 INSERT 실패 시 `FileStorage.delete` 보상. 서비스 `create` 내부 중복 `validateCreateRequest` 제거(컨트롤러 1회 유지).
- [x] F4: `changeStatus` → `Post.changeStatus`, `getDetail` 조회수 → `Post.increaseView()` 도메인 메서드 경유.
- [x] F5: 첫 이미지 URL을 `Post.create` thumbnail 인자로 넘겨 INSERT 1회(별도 update 제거).
- [x] F6: 수정 불필요(기록만) — 추후 트래픽 증가 시 조회수 비동기/세션 dedup 분리 고려.
- [x] 회귀: `./gradlew test --tests "com.ssafy.nanum.post.*"` + `./gradlew build` 모두 BUILD SUCCESSFUL.

## 3. 영향 파일
| 파일 | 변경 |
|---|---|
| `post/service/PostService.java` | F1, F3, F4, F5 |
| `auction/repository/AuctionMapper.java` + `mapper/auction/AuctionMapper.xml` | F1-A(listByPostIds 추가 시) |
| `mapper/post/PostMapper.xml` | F1-B(JOIN 방식 택할 시) |
| `post/repository/PostSearchCondition.java` | F2 |
| `mapper/post/FavoriteMapper.xml` | F2 |
| `post/controller/PostController.java` | F3(중복 검증 정리) |
| `global/storage/FileStorage.java` (+Local 구현) | F3(delete 시그니처 필요 시) |

> 수정 완료 후: `docs/code-graph.md` `post` 섹션을 **구현됨**으로 승격 + 배선 기록(엔드포인트/서비스/매퍼/auction 연동), 백엔드 체크리스트 짝 파일(`docs/`·`docs_taesun/`) 동기화.
</content>
