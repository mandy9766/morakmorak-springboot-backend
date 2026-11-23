# sprint-fe-mypage-spec.md — 마이페이지 프론트 구현 스펙 (Codex 입력용)

> 작성: 기획·총괄 에이전트 / 대상: Codex(구현)
> 영역: 프론트엔드 (`frontend/app`)
> 선행: Sprint 1 회원/인증 완료. 백엔드 `GET/PATCH/DELETE /api/members/me` 구현 완료.

---

## 0. 배경 — 지금 왜 안 되는가 (반드시 읽기)

- BottomTabBar "마이" 버튼은 `name: 'me'` 라우트로 정상 이동한다.
- 그러나 [router/index.ts:33](../frontend/app/src/router/index.ts#L33)에서 `/me`가 **스텁**으로 `MainView.vue`를 띄운다 → 마이페이지가 아니라 메인이 다시 보임.
- `views/`에 `MyPageView.vue`가 **없다**. 이 스펙은 그 화면을 만들고 `/me` 스텁을 실제 뷰로 교체한다.

---

## 1. 범위 (Scope) — 과대구현 금지

### 1.1 In Scope — 백엔드 준비됨, 실제 배선
| 기능 | 백엔드 | 비고 |
|---|---|---|
| 프로필 홈(내 정보 조회) | `GET /api/members/me` | 닉네임·이메일·프로필이미지·매너온도·tradeSummary |
| 프로필 수정(닉네임/이미지) | `PATCH /api/members/me` (multipart) | |
| 회원 탈퇴 | `DELETE /api/members/me` | 확인 모달 → 세션 정리 → 로그인 이동 |
| 로그아웃 | 기존 `useAuth().logout` 재사용 | 신규 API 불필요 |

### 1.2 Out of Scope — 백엔드 미구현(Sprint 2~7). **메뉴 row만 렌더 + "준비중" 비활성 처리**
- 내 게시글 / 내 찜 목록(Sprint 2) · 내 거래내역(Sprint 5) · 내 입찰내역(Sprint 4) · 결제내역(Sprint 6) · 받은 감사 메시지·온도 변화 이력(Sprint 7)
- 이 메뉴들은 **클릭 시 라우팅하지 말 것**. `disabled` 시각 처리 + 클릭 시 `"준비 중인 기능이에요"` 토스트/alert만. **존재하지 않는 API 호출 코드 작성 금지.**
- StatStrip(상단 통계)에서 백엔드가 안 주는 게시글/찜 카운트는 **표시하지 않는다**. `tradeSummary`(거래)만 사용. (CLAUDE.md §14 "마이페이지 거래 요약 0 기본값" — 현재 0으로 내려옴, 정상)

> 이유: CLAUDE.md §10 "추측으로 도메인 설계 금지" + code-graph `post 미구현` 명시. 없는 API에 fetch 붙이면 404 화면이 됨.

---

## 2. 백엔드 응답 계약 (그대로 따를 것)

`GET /api/members/me` → `200 MyPageResponse`:
```jsonc
{
  "memberId": 7,
  "email": "user1@example.com",
  "nickname": "유저1",
  "profileImageUrl": "/static/profiles/xxx.png",  // null 가능
  "temperature": 36.5,        // BigDecimal → number, 소수 1자리
  "role": "USER",             // "USER" | "ADMIN"
  "status": "ACTIVE",         // "ACTIVE" | "SUSPENDED" | "WITHDRAWN"
  "tradeSummary": { "totalCount": 0, "inProgressCount": 0, "completedCount": 0, "canceledCount": 0 }
}
```

`PATCH /api/members/me` (Content-Type: `multipart/form-data`) → `200 UpdateProfileResponse`:
```jsonc
// 요청 파트(둘 다 선택): nickname (text), profileImage (file)
{ "memberId": 7, "nickname": "유저1", "profileImageUrl": "/static/profiles/yyy.png" }
```
- 닉네임 정규화/50자 제한·중복검사는 **백엔드가** 처리. 프론트는 동일 닉네임이면 보내지 않아도 됨.
- 닉네임 중복 시 서버가 `{ code: "NICKNAME_DUPLICATED", field: "nickname", message }` 반환 → 필드 에러로 표시.

`DELETE /api/members/me` → `204 No Content` (본문 없음).

> 인증: 세 엔드포인트 모두 `Authorization: Bearer <accessToken>` 필요 → `authStore.authorizationHeader` 사용.
> multipart 요청에는 **`Content-Type`을 직접 세팅하지 말 것**(브라우저가 boundary 자동 설정). Authorization 헤더만 부착.

---

## 3. 태스크 목록

### T01 — `src/types/member.ts` (신규)
마이페이지 타입 정의. `types/auth.ts`의 `User`/`MemberRole`/`MemberStatus`/`HttpError`를 재사용(중복 정의 금지, import).
```ts
export interface TradeSummary {
  totalCount: number
  inProgressCount: number
  completedCount: number
  canceledCount: number
}
export interface MyProfile {
  memberId: number
  email: string
  nickname: string
  profileImageUrl: string | null
  temperature: number
  role: MemberRole          // from '@/types/auth'
  status: MemberStatus      // from '@/types/auth'
  tradeSummary: TradeSummary
}
export interface UpdateProfilePayload {
  nickname?: string
  profileImage?: File | null
}
export interface UpdateProfileResult {
  memberId: number
  nickname: string
  profileImageUrl: string | null
}
```

### T02 — `src/composables/useMember.ts` (신규)
`useAuth.ts`의 패턴을 그대로 따른다: `loading`/`error` ref 노출, `parseResponse<T>`로 4xx/5xx → `HttpError` 변환, 실패 시 다시 throw.
- `parseResponse` 헬퍼는 `useAuth.ts`에 이미 있으나 export되지 않음 → **이 composable 안에 동일 구현을 둔다**(작은 중복 허용. 별도 공용 모듈 분리는 이번 범위 밖).
- 메서드:
  - `fetchMe(): Promise<MyProfile>` — `GET /api/members/me`, 헤더 `authStore.authorizationHeader`.
  - `updateProfile(payload: UpdateProfilePayload): Promise<UpdateProfileResult>` — `PATCH /api/members/me`, `FormData`로 `nickname`/`profileImage` append. **`Content-Type` 수동 설정 금지**, `Authorization`만. 성공 시 `authStore.user`의 nickname/profileImageUrl을 갱신(`setSession` 재호출 또는 store 액션 추가 — §T05 참고)하여 다른 화면(Header/탭바)과 동기화.
  - `withdraw(): Promise<void>` — `DELETE /api/members/me`. 성공(204) 시 `authStore.clearSession()`.
- 닉네임 중복(`field === 'nickname'`)은 `error.value`를 비우고 호출부가 필드 에러로 처리하도록 한다(`useAuth.registerMember` 동일 패턴).

### T03 — `src/views/MyPageView.vue` (신규) — 프로필 홈
디자인 참고: `frontend/claude-design/design_ver1/mypage-shared.jsx`(컴포넌트 구조), `mypage-data.jsx`(ME/MENU_ITEMS), CSS는 **이미 이식된** `src/assets/mypage.css` 클래스 사용.
- `<script setup lang="ts">`, Composition API. `onMounted`에서 `useMember().fetchMe()` 호출.
- 로딩 중 스켈레톤/플레이스홀더, 에러 시 재시도 버튼.
- 미인증 접근은 라우터 가드(`meta.requiresAuth`)가 이미 막음 — 뷰에서 재검사 불필요.
- 구성(디자인 클래스명 그대로):
  - **profile-hero**: 아바타(프로필이미지 없으면 닉네임 첫 글자 이니셜 — shared의 `Avatar` 로직 이식), `profile-hero__name`(닉네임), `profile-hero__meta`(이메일/가입 등 — 가입일은 백엔드 미제공이므로 이메일만), `profile-hero__edit-btn` → `/me/edit` 이동.
  - **매너 온도**: `temp-meter`(shared `TempMeter` 이식). `temperature`를 0~99 범위로 클램프, 36.5 기준점 눈금. `delta`는 데이터 없음 → 생략.
  - **stat-strip**: **거래 요약만** — 완료/진행/취소 카운트(`tradeSummary`). 게시글·찜 카운트는 §1.2대로 표시 안 함. (지금은 전부 0으로 보이는 게 정상)
  - **menu-group**(내 활동 / 결제와 후기 / 설정): `MenuRow` 이식.
    - 동작 메뉴: "프로필 수정"(→`/me/edit`), "로그아웃"(→ `useAuth().logout()` 후 `/login`), "회원 탈퇴"(`menu-row--danger`, → 확인 모달 → `withdraw()` → `/login`).
    - 준비중 메뉴(내 게시글/찜/거래/입찰/결제/감사/온도): `disabled` 처리 + 클릭 시 `"준비 중인 기능이에요"` 안내만. 라우팅·API 호출 없음.
- 탈퇴 확인은 네이티브 `confirm()` 또는 간단한 모달 — 새 라이브러리 도입 금지.

### T04 — `src/views/ProfileEditView.vue` (신규) — 프로필 수정
디자인 참고: `mypage.css`의 `ep-avatar*` 클래스, `fab-bar*`(하단 저장/취소 버튼).
- `onMounted`에서 `fetchMe()`로 현재 닉네임/이미지 프리필(또는 `authStore.user`로 초기값, 정확성 위해 fetch 권장).
- 입력: 닉네임 텍스트, 프로필 이미지 파일 선택(미리보기). **파일 검증: 이미지 MIME + 5MB 제한**(CLAUDE.md §11) — 초과/비이미지 시 제출 전 에러.
- 저장: `useMember().updateProfile({ nickname, profileImage })`.
  - 닉네임 미변경 + 이미지 미선택이면 제출 비활성.
  - 성공 → 토스트/alert 후 `/me`로 back. store 사용자 정보 갱신은 T02에서 처리.
  - `NICKNAME_DUPLICATED`(field=nickname) → 닉네임 입력 아래 에러 표시(`useAuth`/SignupView 에러 표기 패턴 참고).
- 취소 → `/me`.

### T05 — `src/stores/auth.ts` 사용자 정보 부분 갱신 액션 (수정)
프로필 수정 후 전체 재로그인 없이 `user`만 갱신하기 위한 액션 추가:
```ts
patchUser(partial: Partial<User>) {
  if (!this.user) return
  this.user = { ...this.user, ...partial }
  localStorage.setItem(USER_KEY, JSON.stringify(this.user))
}
```
- T02 `updateProfile` 성공 시 `authStore.patchUser({ nickname, profileImageUrl })` 호출.
- 기존 `setSession`/`clearSession` 시그니처는 건드리지 않는다.

### T06 — `src/router/index.ts` (수정) — 스텁 교체
- `/me` 라우트의 `component`를 `MainView` 스텁 → `() => import('@/views/MyPageView.vue')`로 교체. `meta: { requiresAuth: true }` 유지.
- 신규 라우트 추가:
  ```ts
  { path: '/me/edit', name: 'me-edit', component: () => import('@/views/ProfileEditView.vue'), meta: { requiresAuth: true } }
  ```
- `name: 'me-edit'`는 BottomTabBar의 `active` 계산(`n.startsWith('me-')`)에서 이미 'profile'로 잡히므로 탭 하이라이트 정상 동작. (BottomTabBar 수정 불필요)

### T07 — `src/main.ts` (수정) — CSS 등록
- `import './assets/mypage.css'` 추가(이미 파일은 이식돼 있으나 미등록). 기존 import 블록 위치 컨벤션에 맞춰 `notify.css` 다음 줄 등.

---

## 4. 비즈니스 규칙 / 보안 체크 (DoD)

- [ ] 미인증 접근은 라우터 가드가 `/login?redirect=/me`로 보냄 (기존 가드 재사용, 신규 코드 불필요)
- [ ] PATCH multipart에 `Content-Type` 수동 설정하지 않음 (boundary 깨짐 방지), `Authorization`만 부착
- [ ] 프로필 이미지: MIME(image/*) + 5MB 제한 클라이언트 검증 (CLAUDE.md §11)
- [ ] 응답/스토어에 토큰 외 민감정보 노출 없음. `profileImageUrl` null 안전 처리
- [ ] 에러는 서버 `{ code, message, field? }` → `HttpError`로 변환해 표시 (auth 패턴 일치)
- [ ] 탈퇴는 **확인 단계** 후에만 `DELETE` 호출, 성공 시 세션 정리 + `/login`
- [ ] Out of Scope 메뉴에 **존재하지 않는 API fetch 코드 없음** (준비중 처리만)
- [ ] Options API·axios·새 라이브러리 도입 없음 (CLAUDE.md §3)

---

## 5. 검증 방법

```bash
# frontend/app 기준
npm run type-check          # 타입 에러 0
npm run dev                 # 5173, 백엔드 8081 (proxy /api, /static)
```
수동 확인:
1. 로그인 → 하단 "마이" 탭 → **마이페이지가 뜬다**(메인 아님). 닉네임/이메일/온도 표시.
2. "프로필 수정" → 닉네임 변경 저장 → `/me` 복귀 + Header/탭에 갱신 반영.
3. 이미지 6MB 업로드 시도 → 클라이언트 에러로 차단.
4. 닉네임을 기존 다른 회원 닉네임으로 변경 → 필드 에러(`NICKNAME_DUPLICATED`).
5. "회원 탈퇴" → 확인 → 로그인 화면, 재로그인 시 로그인 실패(WITHDRAWN).
6. 준비중 메뉴 클릭 → 라우팅 없이 안내만.

---

## 6. 산출물 파일 목록
| 파일 | 작업 |
|---|---|
| `src/types/member.ts` | 신규 |
| `src/composables/useMember.ts` | 신규 |
| `src/views/MyPageView.vue` | 신규 |
| `src/views/ProfileEditView.vue` | 신규 |
| `src/stores/auth.ts` | 수정(patchUser 액션) |
| `src/router/index.ts` | 수정(/me 스텁 교체 + /me/edit) |
| `src/main.ts` | 수정(mypage.css import) |

> 구현 후: `nanum-review`로 리뷰 → `docs/code-graph.md` member/프론트 섹션 + 프론트 체크리스트 짝 파일(`docs/`·`docs_taesun/`) 동기화.
</content>
</invoke>
S$$