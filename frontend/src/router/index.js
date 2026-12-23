import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import HomeView from '@/views/HomeView.vue'

/** 관리자 화면 공통 meta. layout: 'admin' 이면 App.vue 가 일반 헤더 · 푸터 대신 AdminLayout 을 렌더링한다. */
const ADMIN_META = { requiresAuth: true, requiresAdmin: true, layout: 'admin' }

/**
 * meta.requiresAuth: true  → 로그인 필요 (없으면 로그인 페이지로)
 * meta.guestOnly: true     → 비로그인 전용 (로그인 상태면 홈으로)
 * meta.requiresAdmin: true → 관리자 전용 (관리자가 아니면 홈으로 + 토스트. 화면 보호용이고 실제 권한은 서버가 확인한다)
 * meta.layout: 'admin'     → 관리자 레이아웃 (App.vue)
 * 각 화면은 담당자가 구현하면서 placeholder 를 교체한다.
 */
const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    { path: '/', name: 'home', component: HomeView },

    // 인증 · 회원 (김영효)
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/auth/LoginView.vue'),
      meta: { guestOnly: true },
    },
    {
      path: '/signup',
      name: 'signup',
      component: () => import('@/views/auth/SignupView.vue'),
      meta: { guestOnly: true },
    },
    {
      path: '/password-reset',
      name: 'password-reset',
      component: () => import('@/views/auth/PasswordResetView.vue'),
      meta: { guestOnly: true },
    },
    {
      path: '/mypage',
      name: 'mypage',
      component: () => import('@/views/member/MyPageView.vue'),
      // 탭 · 목록 페이지 · 목록으로 이동(section)은 쿼리만 바뀐다. 스크롤은 화면이 맡는다. (scrollBehavior 참고)
      meta: { requiresAuth: true, keepScrollOnQueryChange: true },
    },
    {
      path: '/mypage/follows',
      name: 'my-follows',
      component: () => import('@/views/member/FollowListView.vue'),
      meta: { requiresAuth: true },
    },
    {
      // 내가 좋아요한 게시글 (좋아요한 최근순)
      path: '/mypage/likes',
      name: 'my-likes',
      component: () => import('@/views/member/MyLikedBoardsView.vue'),
      meta: { requiresAuth: true },
    },
    {
      // 회원 검색 (닉네임, 로그인 없이도 쓸 수 있다)
      path: '/members/search',
      name: 'member-search',
      component: () => import('@/views/member/MemberSearchView.vue'),
    },
    {
      path: '/members/:memberId(\\d+)',
      name: 'member-profile',
      component: () => import('@/views/member/MemberProfileView.vue'),
    },
    {
      // 다른 회원의 팔로잉 · 팔로워 목록 (내 목록 /mypage/follows 와 같은 화면을 쓴다)
      path: '/members/:memberId(\\d+)/follows',
      name: 'member-follows',
      component: () => import('@/views/member/FollowListView.vue'),
    },

    // 커뮤니티 (김영효)
    {
      path: '/boards',
      name: 'boards',
      component: () => import('@/views/community/BoardListView.vue'),
    },
    {
      path: '/boards/new',
      name: 'board-new',
      component: () => import('@/views/community/BoardFormView.vue'),
      meta: { requiresAuth: true },
    },
    {
      path: '/boards/:boardId(\\d+)',
      name: 'board-detail',
      component: () => import('@/views/community/BoardDetailView.vue'),
    },
    {
      path: '/boards/:boardId(\\d+)/edit',
      name: 'board-edit',
      component: () => import('@/views/community/BoardFormView.vue'),
      meta: { requiresAuth: true },
    },

    // 챌린지 (김영효)
    {
      path: '/challenges',
      name: 'challenges',
      component: () => import('@/views/challenge/ChallengeListView.vue'),
    },
    {
      path: '/challenges/new',
      name: 'challenge-new',
      component: () => import('@/views/challenge/ChallengeFormView.vue'),
      meta: { requiresAuth: true },
    },
    {
      path: '/challenges/:challengeId(\\d+)',
      name: 'challenge-detail',
      component: () => import('@/views/challenge/ChallengeDetailView.vue'),
    },

    // 문제은행 · 풀이 · 개념 트레일 · 오답 클리닉 · 대시보드 (최경환)
    {
      path: '/problems',
      name: 'problems',
      component: () => import('@/views/problem/ProblemListView.vue'),
    },
    {
      path: '/problems/:problemId(\\d+)',
      name: 'problem-solve',
      component: () => import('@/views/problem/ProblemSolveView.vue'),
    },
    {
      path: '/trails',
      name: 'trails',
      component: () => import('@/views/trail/TrailListView.vue'),
      meta: { requiresAuth: true },
    },
    {
      path: '/trails/nodes/:conceptId(\\d+)',
      name: 'trail-node',
      component: () => import('@/views/trail/TrailNodeView.vue'),
      meta: { requiresAuth: true },
    },
    {
      path: '/trails/:category',
      name: 'trail-detail',
      component: () => import('@/views/trail/TrailDetailView.vue'),
      meta: { requiresAuth: true },
    },
    {
      path: '/wrong-notes',
      name: 'wrong-notes',
      component: () => import('@/views/wrongnote/WrongNoteListView.vue'),
      meta: { requiresAuth: true },
    },
    {
      path: '/wrong-notes/:detailId(\\d+)',
      name: 'wrong-note-detail',
      component: () => import('@/views/wrongnote/WrongNoteDetailView.vue'),
      meta: { requiresAuth: true },
    },
    {
      path: '/dashboard',
      name: 'dashboard',
      component: () => import('@/views/dashboard/DashboardView.vue'),
      meta: { requiresAuth: true },
    },
    // 관리자 (김영효)
    {
      // 관리자 화면: 일반 헤더 · 푸터 대신 AdminLayout (App.vue 가 meta.layout 을 본다). 모두 lazy-load
      path: '/admin',
      children: [
        {
          path: '',
          name: 'admin-dashboard',
          component: () => import('@/views/admin/AdminDashboardView.vue'),
          meta: { ...ADMIN_META, adminTitle: '대시보드' },
        },
        {
          path: 'members',
          name: 'admin-members',
          component: () => import('@/views/admin/AdminMemberListView.vue'),
          meta: { ...ADMIN_META, adminTitle: '회원 관리' },
        },
        {
          path: 'boards',
          name: 'admin-boards',
          component: () => import('@/views/admin/AdminBoardListView.vue'),
          meta: { ...ADMIN_META, adminTitle: '커뮤니티 관리' },
        },
        {
          // 공지 작성은 일반 글쓰기 폼을 그대로 쓴다. (BoardFormView 가 라우트 이름으로 공지 모드를 켠다)
          path: 'boards/notice/new',
          name: 'admin-notice-new',
          component: () => import('@/views/community/BoardFormView.vue'),
          meta: { ...ADMIN_META, adminTitle: '공지 작성' },
        },
        {
          path: 'reports',
          name: 'admin-reports',
          component: () => import('@/views/admin/AdminReportListView.vue'),
          meta: { ...ADMIN_META, adminTitle: '신고 처리' },
        },
        {
          // 탭(tab 쿼리): 문제 목록 · 오류 신고 · 품질 지표
          path: 'problems',
          name: 'admin-problems',
          component: () => import('@/views/admin/AdminProblemListView.vue'),
          meta: { ...ADMIN_META, adminTitle: '문제 관리' },
        },
        {
          path: 'problems/:problemId(\\d+)/edit',
          name: 'admin-problem-edit',
          component: () => import('@/views/admin/AdminProblemEditView.vue'),
          meta: { ...ADMIN_META, adminTitle: '문제 수정' },
        },
        {
          path: 'ai',
          name: 'admin-ai',
          component: () => import('@/views/admin/AdminAiView.vue'),
          meta: { ...ADMIN_META, adminTitle: 'AI 모니터링' },
        },
        {
          path: 'learning',
          name: 'admin-learning',
          component: () => import('@/views/admin/AdminLearningView.vue'),
          meta: { ...ADMIN_META, adminTitle: '학습 통계' },
        },
        {
          path: 'challenges',
          name: 'admin-challenges',
          component: () => import('@/views/admin/AdminChallengeListView.vue'),
          meta: { ...ADMIN_META, adminTitle: '챌린지 관리' },
        },
        {
          // 공식 챌린지 개설은 일반 챌린지 폼을 그대로 쓴다. (ChallengeFormView 가 라우트 이름으로 공식 모드를 켠다)
          path: 'challenges/new',
          name: 'admin-challenge-new',
          component: () => import('@/views/challenge/ChallengeFormView.vue'),
          meta: { ...ADMIN_META, adminTitle: '공식 챌린지 개설' },
        },
        {
          path: 'payments',
          name: 'admin-payments',
          component: () => import('@/views/admin/AdminPaymentListView.vue'),
          meta: { ...ADMIN_META, adminTitle: '결제 조회' },
        },
        {
          // 탭(tab 쿼리): 공지 배너 · 금칙어
          path: 'operations',
          name: 'admin-operations',
          component: () => import('@/views/admin/AdminOperationsView.vue'),
          meta: { ...ADMIN_META, adminTitle: '운영 도구' },
        },
        {
          path: 'audit-logs',
          name: 'admin-audit-logs',
          component: () => import('@/views/admin/AdminAuditLogListView.vue'),
          meta: { ...ADMIN_META, adminTitle: '활동 로그' },
        },
      ],
    },
    // 3분 개념 진단 (최경환)
    {
      path: '/diagnostic',
      name: 'diagnostic',
      component: () => import('@/views/diagnostic/DiagnosticView.vue'),
    },
    // 결제 (최경환)
    {
      path: '/pricing',
      name: 'pricing',
      component: () => import('@/views/payment/PricingView.vue'),
    },
    {
      path: '/payments/success',
      name: 'payment-success',
      component: () => import('@/views/payment/PaymentSuccessView.vue'),
      meta: { requiresAuth: true },
    },
    {
      path: '/payments/fail',
      name: 'payment-fail',
      component: () => import('@/views/payment/PaymentFailView.vue'),
    },
    // 아케이드 (최경환)
    {
      path: '/arcade',
      name: 'arcade',
      component: () => import('@/views/arcade/ArcadeView.vue'),
    },

    {
      path: '/:pathMatch(.*)*',
      name: 'not-found',
      component: () => import('@/views/NotFoundView.vue'),
    },
  ],
  // 페이지를 옮기면 맨 위로. 단, keepScrollOnQueryChange 인 화면에서 쿼리만 바뀌거나 특정 목록(section)으로 갈 때는
  // 스크롤을 그대로 두고 화면이 직접 맞춘다. (false = 스크롤하지 않음)
  scrollBehavior: (to, from) =>
    to.meta.keepScrollOnQueryChange && (to.path === from.path || to.query.section)
      ? false
      : { top: 0 },
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  if (auth.isLoggedIn && !auth.member) {
    const restoring = auth.initialize()
    // 권한 · 작성자 확인에 회원 정보가 필요한 화면만 기다린다
    if (to.meta.requiresAuth) await restoring
  }
  if (to.meta.requiresAuth && !auth.isLoggedIn) {
    // 로그인 화면이 "왜 여기로 왔는지" 안내할 수 있게 reason 을 함께 넘긴다.
    // (새로고침 직후 토큰이 만료된 것으로 확인된 경우에도 만료 안내가 나오도록 store 의 sessionExpired 를 본다)
    const reason = auth.sessionExpired ? 'expired' : 'required'
    return { name: 'login', query: { redirect: to.fullPath, reason } }
  }
  if (to.meta.requiresAdmin && !auth.isAdmin) {
    useToastStore().error('관리자만 접근할 수 있습니다.')
    return { name: 'home' }
  }
  if (to.meta.guestOnly && auth.isLoggedIn) {
    return { name: 'home' }
  }
})

export default router
