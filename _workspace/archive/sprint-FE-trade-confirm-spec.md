# Sprint FE-trade-confirm 구현 스펙 — 채팅방 구매자 "구매 확인" 진입 버튼

> 작성: 2026-06-22 / 개정: 2026-06-22 (코드 재조사 후 범위 축소)
> 대상: **프론트엔드 전용** (Vue 3 + TS, `frontend/app`)
> 배경: 채팅까지는 동작하나, 구매자가 채팅방에서 거래완료(구매 확정) 화면으로 갈 진입점이 없다.

---

## ⚠️ 재조사 결과 — 이미 존재하는 것 (다시 만들지 말 것)

코드를 확인하니 거래완료 기능은 **백엔드·프론트 모두 이미 구현돼 있다.** 빠진 건 **채팅방의 버튼 하나뿐**이다.

| 이미 존재 | 위치 |
|---|---|
| 백엔드 거래완료 API | `PATCH /api/trades/{tradeId}/complete` (`TradeController` → `TradeService.completeAuctionTrade` → `Trade.completeByBuyer`) — 경매·구매자(receiver)·IN_TRADE 한정 |
| 거래완료 API composable | `frontend/app/src/composables/useTrade.ts` → `completeTrade(tradeId)` **이미 있음** |
| 거래완료/취소 화면 | `frontend/app/src/views/TradeCompleteView.vue` (구매확정/취소 탭) |
| 라우트 | `name: 'trade-complete'`, path `/trades/:tradeId/complete`, `?postId=` 쿼리 받음 |

→ **새 composable·새 화면·백엔드 수정 전부 불필요.** `ChatRoomView.vue` 에 기존 `trade-complete` 라우트로 보내는 버튼만 추가한다.

---

## 0. 범위

### ✅ 구현 (단 1개 태스크)
- `ChatRoomView.vue` 거래 상태 영역에 **경매 거래의 구매자**에게만 "구매 확인" 버튼 노출.
- 클릭 시 기존 거래완료 화면으로 이동: `router.push({ name: 'trade-complete', params: { tradeId }, query: { postId } })`.

### ❌ 하지 말 것
- `useTrade.ts` 새로 만들지 말 것(이미 있음). `TradeCompleteView.vue` 수정 금지(범위 밖).
- 백엔드 수정 금지.
- **나눔(DONATION)·판매자(SELLER)에게 버튼 노출 금지.** 나눔 완료는 작성자(provider)만(R07), 거래완료 API는 receiver(구매자)만 허용하므로 그 외엔 무의미/403.
- 채팅방에서 인라인으로 `completeTrade` 직접 호출하지 말 것 — 확인·취소 UI가 이미 `TradeCompleteView` 에 있으니 그 화면으로 보낸다(중복 UI 금지).
- 새 색상값 하드코딩·새 라이브러리 금지.

---

## T01 — `ChatRoomView.vue` 에 "구매 확인" 버튼 추가

**파일:** `frontend/app/src/views/ChatRoomView.vue` (이 파일만 수정)

### (1) script — 노출 조건 computed 추가
`room` ref·`router` 는 이미 있다. computed 만 추가:
```ts
const canConfirmPurchase = computed(() =>
  room.value?.tradeType === 'AUCTION' &&
  room.value?.myRole === 'BUYER' &&
  room.value?.roomStatus === 'ACTIVE' &&
  room.value?.tradeStatus === 'IN_TRADE'
)

function goToTradeComplete() {
  if (!room.value) return
  router.push({
    name: 'trade-complete',
    params: { tradeId: String(room.value.tradeId) },
    query: { postId: String(room.value.postId) },
  })
}
```
- 노출 판단은 서버가 내려준 `myRole`/`tradeType`/`roomStatus`/`tradeStatus` 만 사용(클라 memberId 재비교 금지). 이 필드들은 `ChatRoom` 타입(`types/chat.ts`)에 **이미 다 있다** → 타입 변경 불필요.

### (2) template — `trade-state` 블록에 버튼 추가
현재 `<div class="trade-state"><div class="trade-state__info">…</div></div>` 구조. info 다음에 버튼 추가:
```vue
<div class="trade-state">
  <div class="trade-state__info">
    ...기존 그대로...
  </div>
  <button
    v-if="canConfirmPurchase"
    type="button"
    class="trade-state__confirm"
    @click="goToTradeComplete"
  >
    구매 확인
  </button>
</div>
```

### (3) style (`<style scoped>` 하단) — 기존 토큰 재사용
`TradeCompleteView.vue` 가 쓰는 토큰과 맞춘다(`--color-primary` caramel, fallback 포함):
```css
.trade-state__confirm {
  margin-left: auto;
  border: 0;
  border-radius: 9999px;
  padding: 8px 16px;
  font-weight: 700;
  font-size: 13px;
  cursor: pointer;
  background: var(--color-primary, #c98a4b);
  color: #fff;
}
```
> Codex: `trade-state` 가 flex 가 아니면 `display:flex; align-items:center;` 를 scoped 로 추가(전역 CSS 수정 금지). `margin-left:auto` 로 버튼을 우측 정렬.

---

## 동작 시나리오 (수동 검증)
1. 경매 낙찰 → IN_TRADE → 구매자 계정으로 채팅방 진입 → 상단에 "구매 확인" 버튼 보임.
2. 클릭 → `/trades/{tradeId}/complete` (기존 TradeCompleteView)로 이동 → "구매 확정" 누르면 완료.
3. 판매자 계정 → 버튼 **안 보임**. 나눔 거래 채팅방 → 버튼 **안 보임**.
4. 완료 후 채팅방으로 돌아오면(재진입/새로고침) 상태 "거래 완료", 입력창 잠김(기존 `locked` 로직).

---

## 완료 기준 (DoD)
```
[ ] 1. ChatRoomView 에만 변경이 있고, useTrade/TradeCompleteView/백엔드는 손대지 않았다.
[ ] 2. 버튼은 tradeType=AUCTION & myRole=BUYER & roomStatus=ACTIVE & tradeStatus=IN_TRADE 에서만 보인다.
[ ] 3. 나눔(DONATION)·판매자(SELLER)에게는 안 보인다.
[ ] 4. 클릭 시 name:'trade-complete', params.tradeId, query.postId 로 이동한다.
[ ] 5. 새 색상값 하드코딩·새 라이브러리·전역 CSS 수정이 없다.
[ ] 6. npm run type-check 통과.
```

검증(`frontend/app`):
```bash
npm run type-check
npm run dev   # 시나리오 1~4 확인
```

---

## 리뷰 포인트 (nanum-review)
- 노출 조건이 서버 값만으로 판단되는가(R07 위반 — 나눔 받는 사람에게 노출 — 없는가)?
- 기존 `TradeCompleteView` 재사용으로 끝났는가(인라인 중복 UI 없는가)?
- `code-graph.md` frontend 앵커의 "채팅방 → 거래완료 진입점 없음" 갭 줄을 작업 후 삭제했는가?
