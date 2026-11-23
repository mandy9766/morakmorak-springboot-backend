/**
 * router/index.ts (발췌)
 * 로그인 화면 라우팅 + 인증 가드 예시.
 * 실제 프로젝트에서는 main.ts에서 app.use(router) 해 주세요.
 */
import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'),
    meta: { guestOnly: true },
    // query.signup === 'success' 일 때 가입완료 토스트를 띄움
  },
  {
    path: '/signup',
    name: 'signup',
    component: () => import('@/views/SignupView.vue'),
    meta: { guestOnly: true },
  },
  {
    path: '/',
    name: 'posts',
    component: () => import('@/views/MainView.vue'),
    meta: { requiresAuth: false }, // 메인은 비회원도 조회 가능
  },
  { path: '/posts/:postId', name: 'post-detail', component: () => import('@/views/PostDetailView.vue') },
  { path: '/posts/:postId/auction', name: 'auction-detail', component: () => import('@/views/AuctionDetailView.vue') },
  { path: '/posts/:postId/auction/bids', name: 'auction-bids', component: () => import('@/views/BidHistoryView.vue') },
  { path: '/posts/:postId/auction/buy-now', name: 'auction-buy-now', component: () => import('@/views/BuyNowView.vue'), meta: { requiresAuth: true } },
  { path: '/posts/:postId/apply', name: 'donation-apply', component: () => import('@/views/ApplyDonationView.vue'), meta: { requiresAuth: true } },
  { path: '/posts/:postId/applicants', name: 'donation-applicants', component: () => import('@/views/ApplicantsView.vue'), meta: { requiresAuth: true } },
  { path: '/posts/:postId/donation-complete', name: 'donation-complete', component: () => import('@/views/DonationCompleteView.vue'), meta: { requiresAuth: true } },
  { path: '/trades', name: 'trades', component: () => import('@/views/TradeTypeView.vue'), meta: { requiresAuth: true } },
  { path: '/trades/:tradeId/complete', name: 'trade-complete', component: () => import('@/views/TradeCompleteView.vue'), meta: { requiresAuth: true } },
  { path: '/trades/:tradeId/thanks', name: 'trade-thanks', component: () => import('@/views/ThanksMessageView.vue'), meta: { requiresAuth: true } },
  { path: '/chats', name: 'chat-rooms', component: () => import('@/views/ChatRoomListView.vue'), meta: { requiresAuth: true } },
  { path: '/chats/:chatRoomId', name: 'chat-room', component: () => import('@/views/ChatRoomView.vue'), meta: { requiresAuth: true, hideBottomNav: true } },
  { path: '/posts/new', name: 'post-write', component: () => import('@/views/PostWriteTypeView.vue'), meta: { requiresAuth: true } },
  { path: '/posts/new/donation', name: 'post-write-donation', component: () => import('@/views/WriteDonationView.vue'), meta: { requiresAuth: true } },
  { path: '/posts/new/auction', name: 'post-write-auction', component: () => import('@/views/WriteAuctionView.vue'), meta: { requiresAuth: true } },
  { path: '/posts/new/donation/ai', name: 'post-write-donation-ai', component: () => import('@/views/AiSuggestView.vue'), meta: { requiresAuth: true, hideBottomNav: true } },
  { path: '/posts/new/auction/ai', name: 'post-write-auction-ai', component: () => import('@/views/AiSuggestView.vue'), meta: { requiresAuth: true, hideBottomNav: true } },
  { path: '/posts/:postId/edit', name: 'post-edit', component: () => import('@/views/EditPostView.vue'), meta: { requiresAuth: true } },
  { path: '/me', name: 'me', component: () => import('@/views/MyPageView.vue'), meta: { requiresAuth: true } },
  { path: '/me/edit', name: 'me-edit', component: () => import('@/views/ProfileEditView.vue'), meta: { requiresAuth: true } },
  { path: '/me/posts', name: 'me-posts', component: () => import('@/views/MyPostsView.vue'), meta: { requiresAuth: true } },
  { path: '/me/favorites', name: 'me-favorites', component: () => import('@/views/MyFavoritesView.vue'), meta: { requiresAuth: true } },
  { path: '/me/bids', name: 'me-bids', component: () => import('@/views/MyBidsView.vue'), meta: { requiresAuth: true } },
  { path: '/me/donations', name: 'me-donations', component: () => import('@/views/MyDonationsView.vue'), meta: { requiresAuth: true } },
  { path: '/me/trades', name: 'me-trades', component: () => import('@/views/MyTradesView.vue'), meta: { requiresAuth: true } },
  { path: '/me/payments', name: 'me-payments', component: () => import('@/views/MyPaymentsView.vue'), meta: { requiresAuth: true } },
  { path: '/wallet/charge', name: 'wallet-charge', component: () => import('@/views/ChargeView.vue'), meta: { requiresAuth: true } },
  { path: '/wallet/ledger', name: 'wallet-ledger', component: () => import('@/views/PointLedgerView.vue'), meta: { requiresAuth: true } },
  { path: '/me/temperature-histories', name: 'me-temperature-histories', component: () => import('@/views/TemperatureHistoryView.vue'), meta: { requiresAuth: true } },
  { path: '/me/thanks-messages', name: 'me-thanks-messages', component: () => import('@/views/ReceivedThanksView.vue'), meta: { requiresAuth: true } },
  { path: '/notifications', name: 'notifications', component: () => import('@/views/NotificationsView.vue'), meta: { requiresAuth: true } },
]

export const router = createRouter({
  history: createWebHistory(),
  routes,
})

function redirectAfterLogin(redirect: unknown) {
  const target = Array.isArray(redirect) ? redirect[0] : redirect
  if (typeof target === 'string' && target.startsWith('/') && !target.startsWith('//')) {
    return target
  }
  return { name: 'posts' }
}

// 전역 가드: 이미 로그인된 사용자가 /login 등에 접근하면 메인으로
router.beforeEach((to) => {
  const auth = useAuthStore()
  if (to.meta.guestOnly && auth.isAuthenticated) {
    return redirectAfterLogin(to.query.redirect)
  }
  if (to.meta.requiresAuth && !auth.isAuthenticated) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  return true
})
