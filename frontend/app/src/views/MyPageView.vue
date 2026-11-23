<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import AppHeader from '@/components/layout/Header.vue'
import { useAuth } from '@/composables/useAuth'
import { useMember } from '@/composables/useMember'
import { useWallet } from '@/composables/useWallet'
import { useAuthStore } from '@/stores/auth'
import type { MyProfile } from '@/types/member'
import type { WalletBalance } from '@/types/wallet'
import { mediaUrl } from '@/utils/media'

type MenuAction = 'edit' | 'donation-posts' | 'auction-posts' | 'favorites' | 'bids' | 'donations' | 'trades' | 'payments' | 'charge' | 'ledger' | 'thanks' | 'temperature' | 'logout' | 'withdraw'

interface MenuItem {
  label: string
  action: MenuAction
  danger?: boolean
  count?: number
}

interface MenuGroup {
  title: string
  items: MenuItem[]
}

const router = useRouter()
const member = useMember()
const auth = useAuth()
const wallet = useWallet()
const authStore = useAuthStore()

const profile = ref<MyProfile | null>(profileFromSession())
const balance = ref<WalletBalance | null>(null)

const initial = computed(() => profile.value?.nickname.trim().charAt(0) || '나')
const avatarStyle = computed(() => ({ background: 'var(--color-primary)' }))
const avatarImage = computed(() => mediaUrl(profile.value?.profileImageUrl))
const temperature = computed(() => Number(profile.value?.temperature ?? 36.5))
const clampedTemperature = computed(() => Math.min(99, Math.max(0, temperature.value)))
const temperatureFillWidth = computed(() => `${(clampedTemperature.value / 99) * 100}%`)

const menuGroups = computed<MenuGroup[]>(() => [
  {
    title: '내 활동',
    items: [
      { label: '프로필 수정', action: 'edit' },
      { label: '찜한 글', action: 'favorites' },
      { label: '나눔 관리', action: 'donation-posts' },
      { label: '경매 관리', action: 'auction-posts' },
      { label: '나눔 신청 내역', action: 'donations' },
      { label: '경매 신청 내역', action: 'bids' },
      { label: '거래 내역', action: 'trades' },
    ],
  },
  {
    title: '결제와 후기',
    items: [
      { label: '포인트 충전', action: 'charge' },
      { label: '포인트 내역', action: 'ledger' },
      { label: '결제 내역', action: 'payments' },
      { label: '받은 감사 메시지', action: 'thanks' },
      { label: '온도 변화 이력', action: 'temperature' },
    ],
  },
  {
    title: '설정',
    items: [
      { label: '로그아웃', action: 'logout' },
      { label: '회원 탈퇴', action: 'withdraw', danger: true },
    ],
  },
])

onMounted(() => {
  loadProfile()
  loadWallet()
})

async function loadProfile() {
  try {
    profile.value = await member.fetchMe()
  } catch {
    if (!profile.value) {
      profile.value = profileFromSession()
    }
  }
}

async function loadWallet() {
  try {
    balance.value = await wallet.fetchBalance()
  } catch {
    balance.value = null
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

async function handleMenu(item: MenuItem) {
  if (item.action === 'edit') {
    router.push({ name: 'me-edit' })
    return
  }

  if (item.action === 'favorites') {
    router.push({ name: 'me-favorites' })
    return
  }

  if (item.action === 'donation-posts') {
    router.push({ name: 'me-posts', query: { type: 'DONATION' } })
    return
  }

  if (item.action === 'auction-posts') {
    router.push({ name: 'me-posts', query: { type: 'AUCTION' } })
    return
  }

  if (item.action === 'trades') {
    router.push({ name: 'me-trades' })
    return
  }

  if (item.action === 'bids') {
    router.push({ name: 'me-bids' })
    return
  }

  if (item.action === 'donations') {
    router.push({ name: 'me-donations' })
    return
  }

  if (item.action === 'payments') {
    router.push({ name: 'me-payments' })
    return
  }

  if (item.action === 'charge') {
    router.push({ name: 'wallet-charge' })
    return
  }

  if (item.action === 'ledger') {
    router.push({ name: 'wallet-ledger' })
    return
  }

  if (item.action === 'thanks') {
    router.push({ name: 'me-thanks-messages' })
    return
  }

  if (item.action === 'temperature') {
    router.push({ name: 'me-temperature-histories' })
    return
  }

  if (item.action === 'logout') {
    await auth.logout()
    router.push({ name: 'login' })
    return
  }

  if (item.action === 'withdraw') {
    const confirmed = window.confirm('정말 탈퇴하시겠어요? 탈퇴 후에는 계정을 복구할 수 없어요.')
    if (!confirmed) return
    await member.withdraw()
    router.push({ name: 'login' })
    return
  }
}
</script>

<template>
  <div class="shell shell--mypage">
    <AppHeader brand="마이페이지" />

    <template v-if="member.loading && !profile">
      <section class="profile-hero">
        <div class="profile-hero__top">
          <div class="profile-hero__avatar mypage-skeleton" />
          <div class="mypage-loading-lines">
            <span />
            <span />
          </div>
        </div>
      </section>
      <div class="stat-strip">
        <div v-for="i in 3" :key="i" class="stat-strip__item">
          <div class="stat-strip__value">0</div>
          <div class="stat-strip__label">불러오는 중</div>
        </div>
      </div>
    </template>

    <template v-else-if="member.error && !profile">
      <div class="mp-empty">
        <div class="mp-empty__icon" aria-hidden="true">
          <svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <circle cx="12" cy="12" r="10" />
            <line x1="12" y1="8" x2="12" y2="12" />
            <line x1="12" y1="16" x2="12.01" y2="16" />
          </svg>
        </div>
        <h2 class="mp-empty__title">내 정보를 불러오지 못했어요</h2>
        <p class="mp-empty__desc">{{ member.error }}</p>
        <button type="button" class="mp-empty__btn" @click="loadProfile">다시 시도</button>
      </div>
    </template>

    <template v-else-if="profile">
      <section class="profile-hero">
        <div class="profile-hero__top">
          <div class="profile-hero__avatar" :style="avatarStyle">
            <img v-if="avatarImage" :src="avatarImage" :alt="`${profile.nickname} 프로필`" class="profile-avatar-image" />
            <span v-else>{{ initial }}</span>
          </div>
          <div class="profile-hero__info">
            <h1 class="profile-hero__name">{{ profile.nickname }}</h1>
            <div class="profile-hero__meta">
              <span>{{ profile.email }}</span>
            </div>
          </div>
          <button type="button" class="profile-hero__edit-btn" @click="router.push({ name: 'me-edit' })">
            수정
          </button>
        </div>

        <div class="temp-meter">
          <div class="temp-meter__head">
            <span class="temp-meter__label">매너 온도</span>
            <strong class="temp-meter__value">
              {{ temperature.toFixed(1) }}<span class="temp-meter__value-unit">도</span>
            </strong>
          </div>
          <div class="temp-meter__bar" aria-hidden="true">
            <span class="temp-meter__fill" :style="{ width: temperatureFillWidth }" />
          </div>
          <div class="temp-meter__ticks">
            <span class="temp-meter__tick temp-meter__tick--min">0</span>
            <span class="temp-meter__tick temp-meter__tick--base">36.5</span>
            <span class="temp-meter__tick temp-meter__tick--max">99</span>
          </div>
        </div>
      </section>

      <div class="wallet-strip">
        <button type="button" class="wallet-strip__item" @click="router.push({ name: 'wallet-charge' })">
          <span>사용 가능 포인트</span>
          <strong>{{ (balance?.available ?? 0).toLocaleString('ko-KR') }}원</strong>
        </button>
        <button type="button" class="wallet-strip__item" @click="router.push({ name: 'wallet-ledger' })">
          <span>보관 중</span>
          <strong>{{ (balance?.held ?? 0).toLocaleString('ko-KR') }}원</strong>
        </button>
      </div>

      <section v-for="group in menuGroups" :key="group.title" class="menu-group">
        <h2 class="menu-group__head">{{ group.title }}</h2>
        <template v-for="item in group.items" :key="item.label">
          <RouterLink
            v-if="item.action === 'temperature'"
            :to="{ name: 'me-temperature-histories' }"
            class="menu-row"
          >
            <span class="menu-row__label">{{ item.label }}</span>
            <span v-if="item.count !== undefined" class="menu-row__count">{{ item.count }}</span>
            <span class="menu-row__caret" aria-hidden="true">›</span>
          </RouterLink>
          <button
            v-else
            type="button"
            class="menu-row"
            :class="{ 'menu-row--danger': item.danger }"
            @click="handleMenu(item)"
          >
            <span class="menu-row__label">{{ item.label }}</span>
            <span v-if="item.count !== undefined" class="menu-row__count">{{ item.count }}</span>
            <span class="menu-row__caret" aria-hidden="true">›</span>
          </button>
        </template>
      </section>

    </template>

  </div>
</template>

<style scoped>
.profile-hero__info {
  min-width: 0;
}

.profile-avatar-image {
  width: 100%;
  height: 100%;
  border-radius: 50%;
  object-fit: cover;
}

.wallet-strip {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  background: var(--color-canvas);
  border-bottom: 8px solid var(--color-canvas-soft);
}

.wallet-strip__item {
  border: 0;
  background: transparent;
  padding: 16px 20px;
  text-align: left;
  display: flex;
  flex-direction: column;
  gap: 5px;
  cursor: pointer;
}

.wallet-strip__item + .wallet-strip__item {
  border-left: 1px solid rgba(20, 17, 13, 0.08);
}

.wallet-strip__item span {
  font-size: 12px;
  color: var(--color-mute);
}

.wallet-strip__item strong {
  font-size: 18px;
  color: var(--color-ink);
  font-variant-numeric: tabular-nums;
}

.menu-row--disabled {
  color: var(--color-mute);
}

.menu-row--disabled .menu-row__label {
  color: var(--color-body);
}

.mypage-toast {
  position: fixed;
  left: 50%;
  bottom: 88px;
  transform: translateX(-50%);
  width: calc(100% - 40px);
  max-width: 440px;
  margin: 0;
  padding: 12px 16px;
  border-radius: 9999px;
  background: var(--color-ink);
  color: var(--color-canvas);
  text-align: center;
  font-size: 13.5px;
  font-weight: 600;
  z-index: 60;
}

.mypage-inline-error {
  margin: 14px 20px 0;
  color: var(--color-negative-darkest);
  font-size: 13px;
}

.mypage-skeleton {
  background: var(--color-canvas-soft);
}

.mypage-loading-lines {
  display: grid;
  gap: 10px;
  flex: 1;
}

.mypage-loading-lines span {
  display: block;
  height: 14px;
  border-radius: 9999px;
  background: var(--color-canvas-soft);
}

.mypage-loading-lines span:first-child {
  width: 45%;
}

.mypage-loading-lines span:last-child {
  width: 72%;
}
</style>
