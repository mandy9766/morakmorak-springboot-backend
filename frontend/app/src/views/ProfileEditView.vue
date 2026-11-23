<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { HttpError } from '@/types/auth'
import { useMember } from '@/composables/useMember'
import { useAuthStore } from '@/stores/auth'
import type { MyProfile } from '@/types/member'
import { mediaUrl } from '@/utils/media'

const MAX_IMAGE_SIZE = 5 * 1024 * 1024

const router = useRouter()
const member = useMember()
const authStore = useAuthStore()

const profile = ref<MyProfile | null>(profileFromSession())
const nickname = ref(profile.value?.nickname ?? '')
const selectedImage = ref<File | null>(null)
const previewUrl = ref('')
const fieldError = ref('')
const imageError = ref('')
const successMessage = ref('')
const saving = ref(false)

const initial = computed(() => nickname.value.trim().charAt(0) || profile.value?.nickname.trim().charAt(0) || '나')
const currentImageUrl = computed(() => previewUrl.value || mediaUrl(profile.value?.profileImageUrl))
const trimmedNickname = computed(() => nickname.value.trim())
const nicknameChanged = computed(() => !!profile.value && trimmedNickname.value !== profile.value.nickname)
const canSubmit = computed(() => {
  if (!profile.value || saving.value) return false
  if (fieldError.value || imageError.value) return false
  return nicknameChanged.value || !!selectedImage.value
})

onMounted(async () => {
  try {
    profile.value = await member.fetchMe()
    nickname.value = profile.value.nickname
  } catch {
    if (!profile.value) {
      profile.value = profileFromSession()
      nickname.value = profile.value?.nickname ?? ''
    }
  }
})

onBeforeUnmount(() => {
  revokePreview()
})

function revokePreview() {
  if (previewUrl.value && previewUrl.value.startsWith('blob:')) {
    URL.revokeObjectURL(previewUrl.value)
  }
}

function profileFromSession(): MyProfile | null {
  const user = authStore.user
  if (!user) return null
  return {
    memberId: user.memberId,
    email: user.email,
    nickname: user.nickname,
    profileImageUrl: user.profileImageUrl ?? null,
    temperature: user.temperature ?? 36.5,
    role: user.role,
    status: user.status,
    tradeSummary: {
      totalCount: 0,
      inProgressCount: 0,
      completedCount: 0,
      canceledCount: 0,
    },
  }
}

function onNicknameInput() {
  fieldError.value = ''
  if (nickname.value.length > 50) {
    fieldError.value = '닉네임은 50자 이하로 입력해 주세요.'
  }
}

function onFileChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0] ?? null

  imageError.value = ''
  selectedImage.value = null
  revokePreview()
  previewUrl.value = ''

  if (!file) return

  if (!file.type.startsWith('image/')) {
    imageError.value = '이미지 파일만 업로드할 수 있어요.'
    input.value = ''
    return
  }

  if (file.size > MAX_IMAGE_SIZE) {
    imageError.value = '프로필 이미지는 5MB 이하만 업로드할 수 있어요.'
    input.value = ''
    return
  }

  selectedImage.value = file
  previewUrl.value = URL.createObjectURL(file)
}

async function save() {
  fieldError.value = ''
  imageError.value = ''
  successMessage.value = ''

  if (!trimmedNickname.value) {
    fieldError.value = '닉네임을 입력해 주세요.'
    return
  }

  if (trimmedNickname.value.length > 50) {
    fieldError.value = '닉네임은 50자 이하로 입력해 주세요.'
    return
  }

  saving.value = true
  try {
    await member.updateProfile({
      nickname: nicknameChanged.value ? trimmedNickname.value : undefined,
      profileImage: selectedImage.value,
    })
    successMessage.value = '프로필이 수정됐어요.'
    router.push({ name: 'me' })
  } catch (e) {
    if (e instanceof HttpError && e.field === 'nickname') {
      fieldError.value = e.message
    }
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="shell shell--mypage-sub">
    <header class="sub-page-head">
      <h1 class="sub-page-head__title">프로필 수정</h1>
      <p class="sub-page-head__desc">닉네임과 프로필 이미지를 변경할 수 있어요.</p>
    </header>

    <template v-if="member.loading && !profile">
      <div class="mp-empty">
        <p class="mp-empty__desc">내 정보를 불러오는 중이에요.</p>
      </div>
    </template>

    <template v-else-if="member.error && !profile">
      <div class="mp-empty">
        <h2 class="mp-empty__title">프로필 정보를 불러오지 못했어요</h2>
        <p class="mp-empty__desc">{{ member.error }}</p>
        <button type="button" class="mp-empty__btn" @click="router.push({ name: 'me' })">마이페이지로</button>
      </div>
    </template>

    <template v-else>
      <section class="ep-avatar">
        <div class="ep-avatar__wrap">
          <div class="ep-avatar__circle">
            <img v-if="currentImageUrl" :src="currentImageUrl" alt="프로필 미리보기" class="profile-edit-image" />
            <span v-else>{{ initial }}</span>
          </div>
          <label class="ep-avatar__change" aria-label="프로필 이미지 변경">
            <input class="profile-file-input" type="file" accept="image/*" @change="onFileChange" />
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                 stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z" />
              <circle cx="12" cy="13" r="4" />
            </svg>
          </label>
        </div>
        <p class="ep-avatar__hint">이미지 파일, 최대 5MB</p>
        <p v-if="imageError" class="profile-field-error">{{ imageError }}</p>
      </section>

      <section class="profile-edit-form">
        <label class="profile-field">
          <span class="profile-field__label">닉네임</span>
          <input
            v-model="nickname"
            class="profile-field__input"
            type="text"
            maxlength="50"
            autocomplete="nickname"
            @input="onNicknameInput"
          />
        </label>
        <p v-if="fieldError" class="profile-field-error">{{ fieldError }}</p>
        <p v-if="member.error" class="profile-field-error">{{ member.error }}</p>
        <p v-if="successMessage" class="profile-success">{{ successMessage }}</p>
      </section>

      <div class="fab-bar">
        <button type="button" class="fab-bar__btn fab-bar__btn--ghost" @click="router.push({ name: 'me' })">
          취소
        </button>
        <button type="button" class="fab-bar__btn fab-bar__btn--primary" :disabled="!canSubmit" @click="save">
          {{ saving ? '저장 중' : '저장' }}
        </button>
      </div>
    </template>
  </div>
</template>

<style scoped>
.ep-avatar__circle {
  background: var(--color-primary);
  overflow: hidden;
}

.profile-edit-image {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.profile-file-input {
  position: absolute;
  width: 1px;
  height: 1px;
  opacity: 0;
  pointer-events: none;
}

.profile-edit-form {
  padding: 20px;
  background: var(--color-canvas);
}

.profile-field {
  display: grid;
  gap: 8px;
}

.profile-field__label {
  font-size: 13px;
  font-weight: 700;
  color: var(--color-ink);
}

.profile-field__input {
  width: 100%;
  height: 48px;
  border: 1px solid #d9d0bf;
  border-radius: 12px;
  background: var(--color-canvas);
  color: var(--color-ink);
  padding: 0 14px;
  font-family: var(--font-body);
  font-size: 15px;
  outline: none;
}

.profile-field__input:focus {
  border-color: var(--color-ink);
  box-shadow: 0 0 0 3px rgba(232, 184, 150, 0.35);
}

.profile-field-error {
  margin: 8px 0 0;
  color: var(--color-negative-darkest);
  font-size: 12.5px;
  line-height: 18px;
}

.profile-success {
  margin: 8px 0 0;
  color: var(--color-positive-deep);
  font-size: 12.5px;
}
</style>
