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
  // Stubs — 아래는 다음 단계에서 추가될 라우트들. 지금은 BottomTabBar 가 참조하므로 선언만 해 둠.
  { path: '/posts/:postId', name: 'post-detail', component: () => import('@/views/MainView.vue') },
  { path: '/chats', name: 'chat-rooms', component: () => import('@/views/MainView.vue') },
  { path: '/posts/new', name: 'post-write', component: () => import('@/views/MainView.vue'), meta: { requiresAuth: true } },
  { path: '/me', name: 'me', component: () => import('@/views/MainView.vue'), meta: { requiresAuth: true } },
  { path: '/notifications', name: 'notifications', component: () => import('@/views/MainView.vue'), meta: { requiresAuth: true } },
]

export const router = createRouter({
  history: createWebHistory(),
  routes,
})

// 전역 가드: 이미 로그인된 사용자가 /login 등에 접근하면 메인으로
router.beforeEach((to) => {
  const auth = useAuthStore()
  if (to.meta.guestOnly && auth.isAuthenticated) {
    return { name: 'posts' }
  }
  if (to.meta.requiresAuth && !auth.isAuthenticated) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  return true
})
