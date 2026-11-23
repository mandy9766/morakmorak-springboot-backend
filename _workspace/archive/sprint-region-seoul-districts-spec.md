# Sprint FE-Region 스펙 — 거래 지역 서울 25개 자치구 전체 확장 + 공용 상수화

> 작성: 2026-06-24 (기획/PM 패스 — Codex 구현 입력용)
> 대상: 프론트엔드 전용(`frontend/app/src`). 백엔드 변경 없음.
> 한 줄 요약: 현재 8개구만 있는 거래 지역 목록을 **서울 25개 자치구 전체**로 확장한다. 같은 배열이 4개 파일에 복붙돼 있으므로 **공용 상수(`constants/regions.ts`) 한 곳으로 통합**하고 각 화면이 import 하게 바꾼다(향후 드리프트 방지).

---

## 0. 배경 — 현재 상태 (검증 완료)

`REGIONS` 배열이 **4개 파일에 중복 정의**(전부 동일한 8개구: 강남·서초·송파·마포·용산·종로·성북·동작):
- [WriteAuctionView.vue:17](frontend/app/src/views/WriteAuctionView.vue#L17)
- [WriteDonationView.vue:17](frontend/app/src/views/WriteDonationView.vue#L17)
- [EditPostView.vue:16](frontend/app/src/views/EditPostView.vue#L16)
- [MainView.vue:37](frontend/app/src/views/MainView.vue#L37) — 필터용으로 맨 앞에 `'전체'` 포함, `FilterBar` 에 `:regions` 로 전달

백엔드: `region` 을 자유 문자열로 저장(enum·검증 없음 — `src/main` 에 지역 화이트리스트 없음). → **백엔드 변경 불필요.**

---

## 0b. 범위

### ✅ 구현
1. 공용 상수 `frontend/app/src/constants/regions.ts` 신설 — **서울 25개 자치구**(가나다순).
2. 위 4개 파일의 로컬 `REGIONS` 제거 → 공용 상수 import 로 교체.
3. MainView(필터)는 `'전체' + 상수` 로 구성.

### ❌ 하지 말 것
- 백엔드/DB/마이그레이션 변경 금지(region 은 자유 문자열).
- 지역을 enum 으로 강제하거나 기존 게시글 데이터 마이그레이션 금지.
- 서울 외 시/도 추가는 이번 범위 아님(서울 자치구만). 추후 확장 가능하게 상수만 분리.
- 정렬·기본값 외 다른 폼 로직 변경 금지.

---

## 1. 태스크 — T01: 공용 지역 상수 신설

**파일(신규)**: `frontend/app/src/constants/regions.ts`
```ts
// 서울특별시 25개 자치구 (가나다순)
export const SEOUL_DISTRICTS = [
  '강남구', '강동구', '강북구', '강서구', '관악구',
  '광진구', '구로구', '금천구', '노원구', '도봉구',
  '동대문구', '동작구', '마포구', '서대문구', '서초구',
  '성동구', '성북구', '송파구', '양천구', '영등포구',
  '용산구', '은평구', '종로구', '중구', '중랑구',
] as const

// 필터용(전체 포함)
export const REGION_FILTER_OPTIONS = ['전체', ...SEOUL_DISTRICTS] as const
```
**완료 기준**:
- [ ] 25개 자치구 전부 포함, 중복·오타 없음.

---

## 2. 태스크 — T02: 글쓰기/수정 화면 3곳 교체

**파일**: `WriteAuctionView.vue`, `WriteDonationView.vue`, `EditPostView.vue`
**구현 내용**(각 파일 동일 패턴):
- 로컬 `const REGIONS = [...]` 제거 → `import { SEOUL_DISTRICTS } from '@/constants/regions'`.
- `<option v-for="region in REGIONS">` → `v-for="region in SEOUL_DISTRICTS"`.
- 폼 기본값 `location: REGIONS[0]` → `SEOUL_DISTRICTS[0]`(= 강남구, 동일).
- `EditPostView` 의 `form.location = detail.region || REGIONS[0]` → `SEOUL_DISTRICTS[0]`. **기존 게시글의 region 이 목록에 없어도** 셀렉트가 빈 값이 되지 않도록, `detail.region` 이 목록 밖이면 그 값을 옵션에 임시 포함하거나 첫 값으로 폴백(드롭다운에 표시되게). 권장: `detail.region` 이 `SEOUL_DISTRICTS` 에 없으면 첫 항목으로 폴백(현 `|| REGIONS[0]` 동작 유지로 충분).
**완료 기준**:
- [ ] 세 화면 지역 드롭다운에 25개구 노출.
- [ ] 기본 선택값 강남구 유지, 저장/수정 정상.
- [ ] 로컬 `REGIONS` 잔재 없음.

---

## 3. 태스크 — T03: 메인 필터 교체

**파일**: `MainView.vue`
**구현 내용**:
- 로컬 `const REGIONS = ['전체', ...8개]` 제거 → `import { REGION_FILTER_OPTIONS } from '@/constants/regions'`.
- `<FilterBar :regions="REGIONS">` → `:regions="REGION_FILTER_OPTIONS"`.
- 기본 필터값 `region: '전체'` 유지(postStore).
**완료 기준**:
- [ ] 메인 지역 필터 드롭다운에 `전체 + 25개구` 노출.
- [ ] 지역 선택 시 기존 필터 동작(쿼리) 정상.

---

## 4. 검증 (Codex 완료 기준)
- [ ] 프론트 `npm run type-check` 통과.
- [ ] 글쓰기(경매/나눔)·수정 화면 지역 셀렉트에 서울 25개구 모두 노출, 기본값 강남구.
- [ ] 메인 필터에 `전체 + 25개구` 노출 및 필터 동작 정상.
- [ ] `REGIONS` 로컬 중복 정의가 4개 파일에서 모두 제거되고 `@/constants/regions` import 로 통일.
- [ ] 백엔드 무변경(등록/수정 시 region 자유 문자열 그대로 저장됨).

> 리뷰는 별도 패스(`nanum-review`). 배선 변화 경미(상수 분리) — 필요 시 `docs/code-graph.md` frontend 앵커에 한 줄 메모.
