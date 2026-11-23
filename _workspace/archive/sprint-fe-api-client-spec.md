# Sprint FE-api-client 구현 스펙 — 전역 fetch 래퍼 + 401 자동 refresh·재시도

> 작성: 2026-06-23
> 대상: **프론트엔드 전용** (Vue 3 + TS, `frontend/app`)
> 배경: access token 유효기간이 30분(`JWT_ACCESS_VALIDITY=PT30M`)인데, 만료 시 자동 재발급(refresh) 로직이 **`useAuction` 한 곳에만** 있다. 다른 화면(알림·게시글·마이페이지·채팅·지갑 등)은 native `fetch`를 직접 호출해 401을 받아도 refresh를 시도하지 않고 그대로 에러로 떨어진다. 토큰 문자열은 localStorage에 남아 UI는 "로그인됨"으로 보이므로(`isAuthenticated = !!accessToken`), 사용자는 **"로그아웃은 안 됐는데 다시 인증하라"** 는 모순 상태를 겪는다.

---

## 0. 목표 / 범위

### ✅ 구현
1. **전역 fetch 래퍼**(`apiFetch`)를 만들어 모든 `/api` 호출을 감싼다.
   - 요청에 `authStore.authorizationHeader`(Bearer) 자동 주입.
   - 응답이 **401**이면 → `refreshOnce()`로 access token 1회 재발급 → **원 요청 1회 재시도**.
   - 재발급도 실패하면 → `authStore.clearSession()` 후 로그인으로 보낸다.
2. **single-flight**: 동시에 여러 요청이 401을 맞아도 `/api/auth/refresh`는 **단 한 번만** 호출되고, 나머지는 같은 refresh 결과를 공유한다.
3. `useAuction`이 가진 사설 refresh 패턴(`refreshAccessToken`/`requestWithAuthRetry`)을 **공통 모듈로 추출**하고, `useAuction`은 공통 모듈을 쓰도록 전환(중복 제거).
4. 나머지 composable들(아래 목록)을 공통 래퍼로 통일.

### ❌ 하지 말 것 (범위 밖)
- 백엔드 수정 금지. refresh 엔드포인트/토큰 TTL은 그대로 둔다.
- **WebSocket/STOMP 연결 자체의 토큰 갱신은 범위 밖.** `useNotification`/`useChat`의 SockJS CONNECT 프레임 토큰 재발급은 이번에 다루지 않는다. (단 같은 파일 안의 **REST(fetch) 호출**은 마이그레이션 대상)
- axios 등 신규 HTTP 라이브러리 도입 금지(네이티브 `fetch` 유지 — CLAUDE.md §3).
- `isAuthenticated` 게터 의미 변경 금지(이번엔 401 기반 처리로 충분). JWT exp 디코드 방식은 다른 스프린트.
- 새 색상 토큰/디자인 변경 없음.

---

## 1. 사전 확인 — 이미 존재하는 것 (재사용, 다시 만들지 말 것)

| 이미 존재 | 위치 | 비고 |
|---|---|---|
| refresh 엔드포인트 | `POST /api/auth/refresh`, body `{ refreshToken }`, 응답 `{ accessToken, refreshToken, user }` | `AuthController.refresh` |
| 세션 스토어 | `frontend/app/src/stores/auth.ts` — `setSession()`, `setAccessToken()`, `clearSession()`, `authorizationHeader`, `refreshToken` | 그대로 사용 |
| HttpError 타입 | `frontend/app/src/types/auth.ts` — `HttpError(status, code, message, field?)` | 그대로 사용 |
| AuthResponse 타입 | `frontend/app/src/types/auth.ts` — `{ accessToken, refreshToken, user }` | refresh 응답 파싱에 사용 |
| 참조 구현(single-flight 아님) | `useAuction.ts`의 `refreshAccessToken` / `requestWithAuthRetry` / `withAuthHeader` / `headersToRecord` | **공통 모듈로 이전 후 useAuction에서 제거** |
| Vite proxy | `/api`, `/static` → `localhost:8081` | 호출은 `/api/...` 상대경로 그대로 |

> ⚠️ `useAuction`의 현재 `refreshAccessToken`은 동시 401 시 각자 refresh를 호출한다(중복). 공통 모듈에서는 **module-level single-flight**로 고친다.

---

## T01 — 핵심: 전역 fetch 래퍼 모듈 생성

**신규 파일:** `frontend/app/src/lib/apiClient.ts` (stateless 순수 모듈 — 컴포넌트 상태 없음)

> single-flight refresh 프라미스는 **모든 호출자가 공유해야** 하므로 composable(함수 호출마다 새 스코프)이 아니라 **모듈 레벨 싱글톤**으로 둔다. 이게 이 파일을 composable이 아닌 `lib/`에 두는 이유다.

### 책임
1. `authStore.authorizationHeader` 자동 주입(호출부가 넘긴 헤더와 병합, 호출부 헤더 우선 아님 — 토큰은 항상 최신).
2. 401 → `refreshOnce()` → 성공 시 **새 토큰으로 헤더 다시 만들어** 원 요청 1회 재시도.
3. refresh 실패 → `clearSession()` + 로그인 이동 + 원래 401 `HttpError` throw.
4. 공통 응답 파서(`parseOrThrow`) — 각 composable에 흩어진 중복 제거.

### 구현 스케치 (이대로 따르되 타입/스타일은 기존 코드에 맞춤)
```ts
import { useAuthStore } from '@/stores/auth'
import { HttpError, type AuthResponse } from '@/types/auth'
import { router } from '@/router'   // named export (export const router) — default import 아님

/** 동시 401 다발 시 refresh를 1회로 합치는 single-flight 프라미스 */
let refreshPromise: Promise<boolean> | null = null

function headersToRecord(headers?: HeadersInit): Record<string, string> {
  if (!headers) return {}
  if (headers instanceof Headers) return Object.fromEntries(headers.entries())
  if (Array.isArray(headers)) return Object.fromEntries(headers)
  return { ...(headers as Record<string, string>) }
}

async function parseOrThrow<T>(res: Response, fallback: string): Promise<T> {
  if (res.ok) {
    if (res.status === 204) return undefined as T
    return (await res.json()) as T
  }
  let code = 'UNKNOWN_ERROR'
  let message = fallback
  let field: string | undefined
  try {
    const data = await res.json()
    if (typeof data?.code === 'string') code = data.code
    if (typeof data?.message === 'string') message = data.message
    if (typeof data?.field === 'string') field = data.field
  } catch { /* 본문이 JSON 아닐 수 있음 */ }
  throw new HttpError(res.status, code, message, field)
}

/** 실제 refresh 1회. 성공 시 세션 갱신, 실패 시 세션 정리. */
async function doRefresh(): Promise<boolean> {
  const auth = useAuthStore()
  if (!auth.refreshToken) { auth.clearSession(); return false }
  try {
    const res = await fetch('/api/auth/refresh', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ refreshToken: auth.refreshToken }),
    })
    if (!res.ok) { auth.clearSession(); return false }
    const data = (await res.json()) as AuthResponse
    auth.setSession(data.accessToken, data.refreshToken, data.user)
    return true
  } catch {
    auth.clearSession()
    return false
  }
}

/** single-flight 래퍼: 진행 중인 refresh가 있으면 그 결과를 공유한다. */
function refreshOnce(): Promise<boolean> {
  if (!refreshPromise) {
    refreshPromise = doRefresh().finally(() => { refreshPromise = null })
  }
  return refreshPromise
}

function redirectToLogin() {
  const current = router.currentRoute.value
  if (current.name === 'login') return            // 로그인 화면이면 루프 방지
  router.push({ name: 'login', query: { redirect: current.fullPath } })
}

/**
 * 전역 fetch 래퍼.
 * - 인증 헤더 자동 주입
 * - 401(인증 엔드포인트 제외) → refresh 1회 후 원 요청 1회 재시도
 * - refresh 실패 → 세션 정리 + 로그인 이동 후 401 throw
 */
export async function apiFetch<T>(
  input: string,
  init: Omit<RequestInit, 'headers'> & { headers?: HeadersInit } = {},
  fallback = '요청을 처리하지 못했어요.',
): Promise<T> {
  const auth = useAuthStore()
  // /api/auth/login·refresh·signup 은 401이어도 refresh/재시도 대상이 아니다(무한루프·오작동 방지)
  const isAuthEndpoint = input.startsWith('/api/auth/')

  const exec = () => fetch(input, {
    ...init,
    headers: { ...headersToRecord(init.headers), ...auth.authorizationHeader },
  })

  let res = await exec()
  if (res.status === 401 && !isAuthEndpoint && auth.refreshToken) {
    const ok = await refreshOnce()
    if (ok) {
      res = await exec()                 // 새 토큰으로 1회만 재시도
    } else {
      redirectToLogin()                  // 세션은 doRefresh가 이미 정리함
    }
  }
  return parseOrThrow<T>(res, fallback)
}
```

### 주의
- **재시도는 정확히 1회.** 재시도 응답이 또 401이면 그대로 throw(루프 금지).
- `init.body`가 `FormData`/문자열인 경우 `exec()`가 동일 객체로 재요청 가능(이미지 업로드 OK). `ReadableStream` 바디는 재사용 불가 — 현재 코드엔 없음. 새로 쓰지 말 것.
- **`Content-Type`을 래퍼가 강제 주입하지 말 것.** `FormData`(이미지 업로드)는 브라우저가 boundary 포함해 자동 설정해야 한다. 호출부가 넘긴 헤더만 병합한다.
- **순환참조 없음(확정).** 의존 그래프 `apiClient → router → stores/auth → types/auth`는 비순환이다: `router/index.ts`는 `stores/auth`만 정적 import + View는 전부 지연 로딩(`() => import`)이고, `router`도 `stores/auth`도 apiClient를 되돌아 import하지 않는다. 따라서 `import { router }` 직접 사용 OK. 이벤트 버스/가드 위임 방식은 채택하지 않는다(상태 흐름만 늘림). 기존 `router.beforeEach`의 `{ name: 'login', query: { redirect } }` 패턴과 동일하게 한 곳에서 처리 = 단일 진실원천.

---

## T02 — 편의 composable 래퍼 (reactive loading/error)

**신규 파일:** `frontend/app/src/composables/useApi.ts`

각 composable이 공통으로 갖는 `loading`/`error` ref + try/catch 보일러플레이트를 한 곳으로:
```ts
import { ref } from 'vue'
import { HttpError } from '@/types/auth'
import { apiFetch } from '@/lib/apiClient'

export function useApi() {
  const loading = ref(false)
  const error = ref('')

  async function request<T>(
    input: string,
    init: Omit<RequestInit, 'headers'> & { headers?: HeadersInit } = {},
    fallback = '요청을 처리하지 못했어요.',
  ): Promise<T> {
    loading.value = true
    error.value = ''
    try {
      return await apiFetch<T>(input, init, fallback)
    } catch (e) {
      error.value = e instanceof HttpError ? e.message : fallback
      throw e
    } finally {
      loading.value = false
    }
  }

  return { loading, error, request }
}
```
> composable들은 자기 `loading`/`error`를 그대로 노출하면서 내부 fetch만 `request()`로 교체하면 된다. (대량 리팩터링이 부담이면 `apiFetch`를 직접 써도 됨 — 단 화면에 쓰는 loading/error는 유지)

---

## T03 — `useAuction.ts` 공통화 (참조 구현 제거)

**파일:** `frontend/app/src/composables/useAuction.ts`

- 사설 `refreshAccessToken` / `requestWithAuthRetry` / `withAuthHeader` / `headersToRecord` / `parseOrThrow` / `request` **삭제**.
- 입찰/즉시구매/입찰내역 호출을 `useApi().request(...)` 또는 `apiFetch(...)` 로 교체.
- 동작은 동일하되 refresh가 이제 single-flight로 동작(동시 입찰 재시도 시 refresh 1회).
- 기존에 export 하던 시그니처(`placeBid`, `buyNow`, `fetchBidHistory`, `loading`, `error` 등)는 **그대로 유지** — 호출하는 view 수정 불필요.

---

## T04 — 나머지 composable 마이그레이션

각 파일의 로컬 `fetch(...)` + 중복 `parseOrThrow`/`parseResponse`를 `useApi().request()` 또는 `apiFetch()`로 교체. **export 시그니처와 화면(View) 코드는 변경하지 않는다.**

| 파일 | REST 호출 마이그레이션 | 비고 |
|---|---|---|
| `composables/usePost.ts` | 게시글 CRUD/목록/찜 토글 등 | 가장 호출 많음 |
| `composables/useMember.ts` | 내 정보·수정·탈퇴 | `PATCH /members/me`는 FormData → Content-Type 강제 금지 확인 |
| `composables/useDonation.ts` | 나눔 신청/선택 | |
| `composables/useTrade.ts` | 거래 완료/취소 | |
| `composables/useWallet.ts` | 충전/원장/잔액 | |
| `composables/useFavorites.ts` | 찜 목록 | |
| `composables/useTemperature.ts` | 온도/감사 | |
| `composables/useMyPageLists.ts` | 마이페이지 목록 | |
| `composables/useImageUpload.ts` | 이미지 업로드(FormData) | **Content-Type 수동 설정 금지** — 브라우저 boundary |
| `composables/useChat.ts` | 채팅방 목록/메시지 조회 등 **REST만** | STOMP 연결부는 손대지 말 것 |
| `composables/useNotification.ts` | 알림 목록/읽음 처리 등 **REST만** | SockJS CONNECT 토큰은 범위 밖 |
| `composables/useAuth.ts` | login/signup/logout 유지, **refreshAccessToken 삭제** | **이 파일은 예외** — login/signup/logout은 인증 엔드포인트 자신이라 `apiFetch`로 감싸지 말고 직접 `fetch` 유지. `refreshAccessToken`은 외부 호출처가 없고(미사용) refresh는 `apiClient.refreshOnce`로 단일화하므로 **제거**(churn 없음). refresh가 필요하면 `apiClient`에서 export한 `refreshOnce` 사용 |

> 한 번에 전부가 부담이면 **T03(useAuction) + 호출 빈도 높은 usePost/useMember/useWallet 먼저**, 나머지는 후속 커밋으로 나눠도 됨. 단 한 PR 안에서 끝내는 걸 권장.

---

## T05 — 회귀 검증 (수동 + 타입)

```bash
cd frontend/app
npm run type-check      # 타입 깨짐 없어야 함
npm run dev
```

**시나리오 검증**
1. 로그인 → access token TTL을 짧게 해서(예: `JWT_ACCESS_VALIDITY=PT1M`로 백엔드 재기동) 1분 대기 → 아무 화면(알림/마이페이지/지갑)에서 API 호출 → **자동으로 토큰 재발급되고 정상 동작**(재로그인 요구 없음).
2. refresh token까지 만료/위조 상태로 401 → **로그인 화면으로 이동 + 세션 정리**.
3. 한 화면에서 **동시에 여러 API**가 401 → 네트워크 탭에서 `/api/auth/refresh`가 **1회만** 호출되는지 확인(single-flight).
4. 이미지 업로드(프로필 수정/게시글 등록)가 정상(멀티파트 boundary 깨지지 않음).
5. 입찰/즉시구매(useAuction)가 기존과 동일 동작.

---

## 완료 기준 (DoD)

```
[ ] 1. apiFetch가 인증 헤더 자동 주입 + 401 시 refresh 1회 후 1회 재시도
[ ] 2. refresh single-flight (동시 401에 /auth/refresh 1회만)
[ ] 3. refresh 실패 시 clearSession + 로그인 이동, 무한루프 없음
[ ] 4. /api/auth/* 는 재시도 대상에서 제외 (루프 방지)
[ ] 5. useAuction 사설 refresh 제거, 공통 모듈 사용 (중복 0)
[ ] 6. 대상 composable 전부(또는 합의된 우선순위분) 마이그레이션, View 코드 무변경
[ ] 7. FormData 업로드 Content-Type 미강제
[ ] 8. npm run type-check 통과
[ ] 9. 토큰 만료 자동 갱신 / refresh 만료 재로그인 / single-flight 수동 검증 통과
```

---

## 체크리스트·문서 동기화 (구현 후)

- 프론트 체크리스트 두 짝 파일 모두 갱신:
  - `docs/구현_체크리스트_프론트엔드.md`
  - `docs_taesun/구현_체크리스트_최태선_프론트엔드.md`
- `docs/code-graph.md` frontend 앵커에 **공통 API 계층(`lib/apiClient.ts` → `/api/**`, 401 자동 refresh)** 추가. 기존 "별도 api client 폴더 없음 — composable이 API 계층" 서술을 **"공통 `lib/apiClient.ts` 도입, composable이 이를 래핑"** 으로 갱신.

## 설계 결정 — 확정됨 (2026-06-23 arch-consult)
1. **401 → 로그인 이동: `apiClient.ts`에서 `import { router } from '@/router'` 직접 사용.** 의존 그래프(`apiClient → router → stores/auth`)가 비순환임을 확인 — router는 store만 정적 import하고 View는 지연 로딩, 어느 것도 apiClient를 되돌아 import하지 않는다. 이벤트 버스/가드 위임 불채택. 단, `router`는 **named export**이므로 default import 금지.
2. **refresh는 `apiClient.refreshOnce` 단일 구현.** `useAuth.refreshAccessToken`(미사용)·`useAuction`의 사설 refresh 모두 제거하고 `apiClient`로 통일. login/signup/logout만 `useAuth`에 직접 fetch로 유지(인증 엔드포인트 자신, refresh/재시도 대상 제외).
