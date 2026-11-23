<!--
  LoginView.vue
  나눔마켓 — 로그인 화면
  Vue 3 + <script setup lang="ts"> + Pinia + Vue Router
-->
<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuth } from '@/composables/useAuth'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const { login, loading, error: serverError } = useAuth()

// 회원가입 완료 후 진입한 경우 토스트 노출
const showSignupToast = ref(false)

// 이미 로그인된 사용자면 메인으로 리다이렉트 / 가입완료 토스트 처리
onMounted(() => {
  if (authStore.isAuthenticated) {
    router.replace({ name: 'posts' })
    return
  }
  if (route.query.signup === 'success') {
    showSignupToast.value = true
    setTimeout(() => (showSignupToast.value = false), 4200)
  }
})

const form = reactive({
  email: '',
  password: '',
})

const errors = reactive({
  email: '',
  password: '',
})

const touched = reactive({
  email: false,
  password: false,
})

const showPassword = ref(false)
const emailInput = ref<HTMLInputElement | null>(null)

const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

function validateEmail(v: string): string {
  if (!v) return '이메일을 입력해 주세요.'
  if (!EMAIL_RE.test(v)) return '올바른 이메일 형식이 아니에요.'
  return ''
}

function validatePassword(v: string): string {
  if (!v) return '비밀번호를 입력해 주세요.'
  return ''
}

function onBlur(field: 'email' | 'password') {
  touched[field] = true
  if (field === 'email') errors.email = validateEmail(form.email)
  if (field === 'password') errors.password = validatePassword(form.password)
}

function onInput(field: 'email' | 'password') {
  if (touched[field]) {
    if (field === 'email') errors.email = validateEmail(form.email)
    if (field === 'password') errors.password = validatePassword(form.password)
  }
  // 서버 에러 메시지는 사용자가 다시 입력하면 사라지도록
  if (serverError.value) serverError.value = ''
}

const isInvalid = computed(
  () => !!errors.email || !!errors.password || !form.email || !form.password,
)

async function onSubmit() {
  // 전체 재검사
  errors.email = validateEmail(form.email)
  errors.password = validatePassword(form.password)
  touched.email = true
  touched.password = true

  if (errors.email || errors.password) {
    if (errors.email) emailInput.value?.focus()
    return
  }

  try {
    await login({ email: form.email, password: form.password })
    // 성공 시 메인(게시글 목록) 페이지로
    router.push({ name: 'posts' })
  } catch {
    // useAuth가 serverError에 메시지를 채워줌
  }
}
</script>

<template>
  <div class="stage">
    <!-- 회원가입 완료 토스트 -->
    <div v-if="showSignupToast" class="toast--top" role="status">
      <span class="toast-dot" aria-hidden="true">
        <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor"
             stroke-width="3" stroke-linecap="round" stroke-linejoin="round">
          <polyline points="20 6 9 17 4 12" />
        </svg>
      </span>
      <span>회원가입이 완료됐어요. 로그인해 주세요.</span>
    </div>

    <div class="login-card">
      <!-- 브랜드 -->
      <div class="brand">
        <div class="brand-mark" aria-hidden="true">나</div>
        <div>
          <div class="brand-name">나눔마켓</div>
          <div class="brand-tagline">필요한 사람에게, 나눔과 경매로</div>
        </div>
      </div>

      <!-- 폼 -->
      <form class="form" novalidate @submit.prevent="onSubmit">
        <!-- 서버 에러 배너 -->
        <div v-if="serverError" class="server-error" role="alert">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
            <circle cx="12" cy="12" r="10" />
            <line x1="12" y1="8" x2="12" y2="12" />
            <line x1="12" y1="16" x2="12.01" y2="16" />
          </svg>
          <span>{{ serverError }}</span>
        </div>

        <!-- 이메일 -->
        <div class="field" :class="{ 'field--error': touched.email && errors.email }">
          <label class="field-label" for="email">이메일</label>
          <div class="input-wrap">
            <input
              id="email"
              ref="emailInput"
              v-model.trim="form.email"
              type="email"
              class="field-input"
              placeholder="you@example.com"
              autocomplete="email"
              inputmode="email"
              :disabled="loading"
              :aria-invalid="!!(touched.email && errors.email)"
              :aria-describedby="touched.email && errors.email ? 'email-err' : undefined"
              @blur="onBlur('email')"
              @input="onInput('email')"
            />
          </div>
          <div v-if="touched.email && errors.email" id="email-err" class="field-error">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                 stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <circle cx="12" cy="12" r="10" />
              <line x1="12" y1="8" x2="12" y2="12" />
              <line x1="12" y1="16" x2="12.01" y2="16" />
            </svg>
            <span>{{ errors.email }}</span>
          </div>
        </div>

        <!-- 비밀번호 -->
        <div class="field field--has-toggle"
             :class="{ 'field--error': touched.password && errors.password }">
          <label class="field-label" for="password">비밀번호</label>
          <div class="input-wrap">
            <input
              id="password"
              v-model="form.password"
              :type="showPassword ? 'text' : 'password'"
              class="field-input"
              placeholder="비밀번호를 입력하세요"
              autocomplete="current-password"
              :disabled="loading"
              :aria-invalid="!!(touched.password && errors.password)"
              :aria-describedby="touched.password && errors.password ? 'pw-err' : undefined"
              @blur="onBlur('password')"
              @input="onInput('password')"
            />
            <button
              type="button"
              class="eye-btn"
              :aria-label="showPassword ? '비밀번호 숨기기' : '비밀번호 보기'"
              tabindex="-1"
              @click="showPassword = !showPassword"
            >
              <svg v-if="!showPassword" width="20" height="20" viewBox="0 0 24 24" fill="none"
                   stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z" />
                <circle cx="12" cy="12" r="3" />
              </svg>
              <svg v-else width="20" height="20" viewBox="0 0 24 24" fill="none"
                   stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <path d="M9.88 9.88a3 3 0 1 0 4.24 4.24" />
                <path d="M10.73 5.08A10.43 10.43 0 0 1 12 5c6.5 0 10 7 10 7a13.16 13.16 0 0 1-1.67 2.68" />
                <path d="M6.61 6.61A13.526 13.526 0 0 0 2 12s3.5 7 10 7a9.74 9.74 0 0 0 5.39-1.61" />
                <line x1="2" y1="2" x2="22" y2="22" />
              </svg>
            </button>
          </div>
          <div v-if="touched.password && errors.password" id="pw-err" class="field-error">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                 stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <circle cx="12" cy="12" r="10" />
              <line x1="12" y1="8" x2="12" y2="12" />
              <line x1="12" y1="16" x2="12.01" y2="16" />
            </svg>
            <span>{{ errors.password }}</span>
          </div>
        </div>

        <!-- 로그인 버튼 -->
        <button type="submit" class="btn-submit" :disabled="loading">
          <template v-if="loading">
            <span class="spinner" aria-hidden="true" />
            <span>로그인 중…</span>
          </template>
          <template v-else>
            <span>로그인</span>
          </template>
        </button>

        <!-- 회원가입 링크 -->
        <div class="signup-row">
          <span>아직 계정이 없으신가요?</span>
          <RouterLink :to="{ name: 'signup' }" class="signup-link">회원가입</RouterLink>
        </div>
      </form>
    </div>
  </div>
</template>

<style scoped>
/*
  스타일은 디자인 시스템 토큰만 사용합니다. (assets/colors_and_type.css)
  styles는 styled-scoped로 격리되며, 컴포넌트 외부에 영향을 주지 않습니다.
*/
.stage {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: var(--space-xl);
  background: var(--color-canvas-soft);
  position: relative;
  overflow: hidden;
}
.stage::before,
.stage::after {
  content: '';
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
  z-index: 0;
}
.stage::before {
  width: 320px; height: 320px;
  background: var(--color-primary-pale);
  top: -120px; left: -120px;
  opacity: 0.7;
}
.stage::after {
  width: 240px; height: 240px;
  background: var(--color-primary);
  bottom: -100px; right: -80px;
  opacity: 0.18;
}

.login-card {
  position: relative;
  z-index: 1;
  width: 100%;
  max-width: 400px;
  background: var(--color-canvas);
  border-radius: var(--radius-xl);
  padding: 36px 28px 28px;
  display: flex;
  flex-direction: column;
  gap: var(--space-xl);
}

.brand { display: flex; flex-direction: column; gap: var(--space-md); }
.brand-mark {
  width: 44px; height: 44px;
  border-radius: 14px;
  background: var(--color-primary);
  color: var(--color-on-primary);
  display: grid; place-items: center;
  font-family: var(--font-display);
  font-weight: 900;
  font-size: 22px;
  letter-spacing: -0.02em;
}
.brand-name {
  font-family: var(--font-display);
  font-weight: 900;
  font-size: 32px;
  line-height: 1.05;
  letter-spacing: -0.025em;
  color: var(--color-ink);
}
.brand-tagline {
  font-size: 14px; line-height: 20px;
  color: var(--color-body); margin-top: 2px;
}

.form { display: flex; flex-direction: column; gap: var(--space-lg); }
.field { display: flex; flex-direction: column; gap: 6px; }
.field-label {
  font-size: 13px; font-weight: 600;
  color: var(--color-ink); letter-spacing: -0.005em;
}
.input-wrap { position: relative; display: flex; align-items: center; }
.field-input {
  font-family: var(--font-body);
  font-size: 16px; line-height: 24px; font-weight: 400;
  background: var(--color-canvas); color: var(--color-ink);
  border: 1px solid #d9d0bf;
  border-radius: var(--radius-md);
  padding: 14px 16px;
  width: 100%; outline: none;
  transition: border-color 120ms ease, box-shadow 120ms ease;
}
.field-input::placeholder { color: var(--color-mute); }
.field-input:hover { border-color: var(--color-primary-neutral); }
.field-input:focus {
  border-color: var(--color-ink);
  box-shadow: 0 0 0 3px var(--color-primary-pale);
}
.field--error .field-input,
.field--error .field-input:focus {
  border-color: var(--color-negative-deep);
  box-shadow: 0 0 0 3px rgba(232, 168, 168, 0.35);
}
.field--has-toggle .field-input { padding-right: 48px; }

.eye-btn {
  position: absolute; right: 6px; top: 50%;
  transform: translateY(-50%);
  width: 36px; height: 36px;
  border: 0; background: transparent;
  border-radius: 10px;
  display: grid; place-items: center;
  cursor: pointer; color: var(--color-body);
  transition: background 120ms ease, color 120ms ease;
}
.eye-btn:hover { background: var(--color-primary-pale); color: var(--color-ink); }

.field-error {
  font-size: 13px; line-height: 18px;
  color: var(--color-negative-darkest);
  display: flex; align-items: center; gap: 6px;
  margin-top: 2px;
}

.server-error {
  display: flex; align-items: flex-start; gap: 10px;
  background: #fbe6e6;
  color: var(--color-negative-darkest);
  border-radius: var(--radius-md);
  padding: 12px 14px;
  font-size: 14px; line-height: 20px; font-weight: 500;
}

.btn-submit {
  margin-top: var(--space-xs);
  width: 100%; height: 52px;
  background: var(--color-primary); color: var(--color-on-primary);
  border: 0; border-radius: var(--radius-xl);
  font-family: var(--font-body);
  font-weight: 600; font-size: 16px;
  cursor: pointer;
  display: inline-flex; align-items: center; justify-content: center;
  gap: 10px;
  transition: background 120ms ease, transform 80ms ease, opacity 120ms ease;
}
.btn-submit:hover  { background: var(--color-primary-active); }
.btn-submit:active { transform: translateY(1px); background: var(--color-primary-neutral); }
.btn-submit:disabled { cursor: not-allowed; opacity: 0.7; }
.btn-submit:disabled:hover { background: var(--color-primary); }

.spinner {
  width: 18px; height: 18px;
  border-radius: 50%;
  border: 2.5px solid rgba(42, 26, 12, 0.25);
  border-top-color: var(--color-on-primary);
  animation: spin 0.7s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }

.signup-row {
  display: flex; justify-content: center; align-items: center;
  gap: 6px; font-size: 14px; color: var(--color-body);
  padding-top: 4px;
}
.signup-link {
  color: var(--color-ink); font-weight: 600;
  text-decoration: none;
  border-bottom: 1.5px solid var(--color-primary);
  padding-bottom: 1px;
}
.signup-link:hover { border-bottom-color: var(--color-ink); }

@media (max-width: 420px) {
  .stage { padding: var(--space-lg); }
  .login-card { padding: 32px 22px 22px; }
  .brand-name { font-size: 28px; }
}

.toast--top {
  position: fixed; top: 16px; left: 50%;
  transform: translateX(-50%);
  z-index: 100;
  background: var(--color-ink); color: var(--color-canvas);
  border-radius: var(--radius-pill);
  padding: 10px 18px 10px 14px;
  font-size: 14px; font-weight: 500;
  display: inline-flex; align-items: center; gap: 8px;
  box-shadow: 0 6px 18px rgba(26, 18, 11, 0.18);
  max-width: calc(100vw - 32px);
}
.toast-dot {
  width: 18px; height: 18px;
  border-radius: 50%;
  background: var(--color-primary); color: var(--color-on-primary);
  display: grid; place-items: center;
}
</style>
