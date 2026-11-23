<!--
  SignupView.vue
  모락 — 회원가입 화면 (S03)
  Vue 3 + <script setup lang="ts">
-->
<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAuth } from '@/composables/useAuth'
import { useAuthStore } from '@/stores/auth'
import { HttpError, AUTH_ERROR_CODES } from '@/types/auth'

const router = useRouter()
const authStore = useAuthStore()
const { registerMember, loading, error: serverError } = useAuth()

// 이미 로그인된 사용자면 메인으로 리다이렉트
onMounted(() => {
  if (authStore.isAuthenticated) {
    router.replace({ name: 'posts' })
  }
})

interface Form {
  email: string
  nickname: string
  password: string
  passwordConfirm: string
}

const form = reactive<Form>({
  email: '',
  nickname: '',
  password: '',
  passwordConfirm: '',
})

const errors = reactive<Record<keyof Form, string>>({
  email: '',
  nickname: '',
  password: '',
  passwordConfirm: '',
})

const touched = reactive<Record<keyof Form, boolean>>({
  email: false,
  nickname: false,
  password: false,
  passwordConfirm: false,
})

const showPassword = ref(false)
const showPasswordConfirm = ref(false)
const emailInput = ref<HTMLInputElement | null>(null)
const nicknameInput = ref<HTMLInputElement | null>(null)

const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

function validateEmail(v: string): string {
  if (!v) return '이메일을 입력해 주세요.'
  if (!EMAIL_RE.test(v)) return '올바른 이메일 형식이 아니에요.'
  return ''
}

function validateNickname(v: string): string {
  if (!v) return '닉네임을 입력해 주세요.'
  if (v.length < 2) return '닉네임은 2자 이상이어야 해요.'
  if (v.length > 50) return '닉네임은 50자 이하로 입력해 주세요.'
  return ''
}

function validatePassword(v: string): string {
  if (!v) return '비밀번호를 입력해 주세요.'
  if (v.length < 8) return '비밀번호는 8자 이상이어야 해요.'
  return ''
}

function validatePasswordConfirm(v: string, password: string): string {
  if (!v) return '비밀번호를 한 번 더 입력해 주세요.'
  if (v !== password) return '비밀번호가 일치하지 않아요.'
  return ''
}

function validateField(field: keyof Form): string {
  switch (field) {
    case 'email':
      return validateEmail(form.email)
    case 'nickname':
      return validateNickname(form.nickname)
    case 'password':
      return validatePassword(form.password)
    case 'passwordConfirm':
      return validatePasswordConfirm(form.passwordConfirm, form.password)
  }
}

function onBlur(field: keyof Form) {
  touched[field] = true
  errors[field] = validateField(field)
}

function onInput(field: keyof Form) {
  if (touched[field]) errors[field] = validateField(field)
  // 비밀번호가 바뀌면 확인 필드도 재검증
  if (field === 'password' && touched.passwordConfirm) {
    errors.passwordConfirm = validatePasswordConfirm(form.passwordConfirm, form.password)
  }
  // 사용자가 다시 입력하면 폼 공통 서버 에러는 사라지도록
  if (serverError.value) serverError.value = ''
}

async function onSubmit() {
  // 전체 재검사
  errors.email = validateEmail(form.email)
  errors.nickname = validateNickname(form.nickname)
  errors.password = validatePassword(form.password)
  errors.passwordConfirm = validatePasswordConfirm(form.passwordConfirm, form.password)
  touched.email = true
  touched.nickname = true
  touched.password = true
  touched.passwordConfirm = true

  if (errors.email || errors.nickname || errors.password || errors.passwordConfirm) {
    if (errors.email) emailInput.value?.focus()
    else if (errors.nickname) nicknameInput.value?.focus()
    return
  }

  try {
    await registerMember({                        
      email: form.email,
      password: form.password,
      nickname: form.nickname,
    })
    // 성공 → 토스트와 함께 로그인 화면으로
    router.push({ name: 'login', query: { signup: 'success' } })
  } catch (e) {
    if (e instanceof HttpError) {
      // 필드 단위 에러는 인라인으로
      if (e.code === AUTH_ERROR_CODES.EMAIL_DUPLICATED || e.field === 'email') {
        errors.email = e.message || '이미 사용 중인 이메일입니다'
        emailInput.value?.focus()
        return
      }
      if (e.code === AUTH_ERROR_CODES.NICKNAME_DUPLICATED || e.field === 'nickname') {
        errors.nickname = e.message || '이미 사용 중인 닉네임입니다'
        nicknameInput.value?.focus()
        return
      }
      // 그 외 → useAuth가 이미 serverError에 메시지를 채워둠
    }
  }
}
</script>

<template>
  <div class="stage">
    <div class="auth-card auth-card--white">
      <!-- 브랜드 -->
      <div class="brand">
        <div class="brand-name">🌿 모락</div>
        <div class="brand-tagline">3분이면 가입 끝, 바로 시작할 수 있어요</div>
      </div>

      <!-- 폼 -->
      <form class="form" novalidate @submit.prevent="onSubmit">
        <!-- 폼 공통 서버 에러 -->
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

        <!-- 닉네임 -->
        <div class="field" :class="{ 'field--error': touched.nickname && errors.nickname }">
          <label class="field-label" for="nickname">닉네임</label>
          <div class="input-wrap">
            <input
              id="nickname"
              ref="nicknameInput"
              v-model="form.nickname"
              type="text"
              class="field-input"
              placeholder="다른 사람에게 보일 이름"
              autocomplete="nickname"
              maxlength="50"
              :disabled="loading"
              :aria-invalid="!!(touched.nickname && errors.nickname)"
              :aria-describedby="touched.nickname && errors.nickname ? 'nickname-err' : 'nickname-hint'"
              @blur="onBlur('nickname')"
              @input="onInput('nickname')"
            />
          </div>
          <div v-if="touched.nickname && errors.nickname" id="nickname-err" class="field-error">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                 stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <circle cx="12" cy="12" r="10" />
              <line x1="12" y1="8" x2="12" y2="12" />
              <line x1="12" y1="16" x2="12.01" y2="16" />
            </svg>
            <span>{{ errors.nickname }}</span>
          </div>
          <div v-else id="nickname-hint" class="field-hint">2자 이상 50자 이하</div>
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
              placeholder="8자 이상 입력하세요"
              autocomplete="new-password"
              :disabled="loading"
              :aria-invalid="!!(touched.password && errors.password)"
              :aria-describedby="touched.password && errors.password ? 'pw-err' : 'pw-hint'"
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
          <div v-else id="pw-hint" class="field-hint">8자 이상</div>
        </div>

        <!-- 비밀번호 확인 -->
        <div class="field field--has-toggle"
             :class="{ 'field--error': touched.passwordConfirm && errors.passwordConfirm }">
          <label class="field-label" for="passwordConfirm">비밀번호 확인</label>
          <div class="input-wrap">
            <input
              id="passwordConfirm"
              v-model="form.passwordConfirm"
              :type="showPasswordConfirm ? 'text' : 'password'"
              class="field-input"
              placeholder="비밀번호를 다시 입력하세요"
              autocomplete="new-password"
              :disabled="loading"
              :aria-invalid="!!(touched.passwordConfirm && errors.passwordConfirm)"
              :aria-describedby="touched.passwordConfirm && errors.passwordConfirm ? 'pwc-err' : undefined"
              @blur="onBlur('passwordConfirm')"
              @input="onInput('passwordConfirm')"
            />
            <button
              type="button"
              class="eye-btn"
              :aria-label="showPasswordConfirm ? '비밀번호 숨기기' : '비밀번호 보기'"
              tabindex="-1"
              @click="showPasswordConfirm = !showPasswordConfirm"
            >
              <svg v-if="!showPasswordConfirm" width="20" height="20" viewBox="0 0 24 24" fill="none"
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
          <div v-if="touched.passwordConfirm && errors.passwordConfirm" id="pwc-err" class="field-error">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                 stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <circle cx="12" cy="12" r="10" />
              <line x1="12" y1="8" x2="12" y2="12" />
              <line x1="12" y1="16" x2="12.01" y2="16" />
            </svg>
            <span>{{ errors.passwordConfirm }}</span>
          </div>
        </div>

        <!-- 회원가입 버튼 -->
        <button type="submit" class="btn-submit" :disabled="loading">
          <template v-if="loading">
            <span class="spinner" aria-hidden="true" />
            <span>가입 중…</span>
          </template>
          <template v-else>
            <span>회원가입</span>
          </template>
        </button>

        <!-- 로그인 링크 -->
        <div class="foot-row">
          <span>이미 계정이 있으신가요?</span>
          <RouterLink :to="{ name: 'login' }" class="foot-link">로그인</RouterLink>
        </div>
      </form>
    </div>
  </div>
</template>

<style scoped>
/*
  SignupView 전용 스타일은 LoginView와 톤을 동일하게 유지합니다.
  공유 클래스(.stage, .auth-card, .field, .btn-submit 등)의 정의는
  로그인 화면과 동일하므로, 실제 프로젝트에서는 별도 _auth.scss 등으로 빼는 것을 권장합니다.
  여기서는 컴포넌트 자기완결성을 위해 같은 스타일을 scoped로 복제했습니다.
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

.auth-card {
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
}
.eye-btn:hover { background: var(--color-primary-pale); color: var(--color-ink); }

.field-error {
  font-size: 13px; line-height: 18px;
  color: var(--color-negative-darkest);
  display: flex; align-items: center; gap: 6px;
  margin-top: 2px;
}
.field-hint {
  font-size: 12px; line-height: 16px;
  color: var(--color-mute); margin-top: 2px;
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
}
.btn-submit:hover  { background: var(--color-primary-active); }
.btn-submit:active { transform: translateY(1px); background: var(--color-primary-neutral); }
.btn-submit:disabled { cursor: not-allowed; opacity: 0.7; }

.spinner {
  width: 18px; height: 18px;
  border-radius: 50%;
  border: 2.5px solid rgba(42, 26, 12, 0.25);
  border-top-color: var(--color-on-primary);
  animation: spin 0.7s linear infinite;
}
@keyframes spin { to { transform: rotate(360deg); } }

.foot-row {
  display: flex; justify-content: center; align-items: center;
  gap: 6px; font-size: 14px; color: var(--color-body);
  padding-top: 4px;
}
.foot-link {
  color: var(--color-ink); font-weight: 600;
  text-decoration: none;
  border-bottom: 1.5px solid var(--color-primary);
  padding-bottom: 1px;
}

@media (max-width: 420px) {
  .stage { padding: var(--space-lg); }
  .auth-card { padding: 32px 22px 22px; }
  .brand-name { font-size: 28px; }
}
</style>
