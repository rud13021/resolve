import http from './http'

/**
 * 관리자 API (ROLE_ADMIN 전용. 서버의 SecurityConfig 가 /api/admin/** 를 막는다)
 * 게시글 상세 · 댓글의 관리자 버튼(숨김 · 삭제)도 이 파일을 쓴다. 관리자 화면 컴포넌트는 views/admin, components/admin 에 둔다.
 */

/* ───── 통계 (F1321) ───── */

/**
 * 대시보드 요약 통계 (days: 1~90)
 * @returns { totalMembers, activeMembers, suspendedMembers, todayNewMembers, todaySolvedCount, todayAiCalls,
 *            hiddenBoards, hiddenComments, pendingReports, pendingProblemReports,
 *            daily: [{ date, newMembers, solvedCount, boardCount, aiCalls }] }
 */
export const getAdminStatsSummary = (days = 7) =>
  http.get('/api/admin/stats/summary', { params: { days } })

/* ───── 회원 (F1318) ───── */

/**
 * 회원 목록 (최신 가입순)
 * @param {{ keyword?: string, status?: 'ACTIVE'|'INACTIVE'|'SUSPENDED', provider?: 'LOCAL'|'GOOGLE', role?: 'ROLE_USER'|'ROLE_ADMIN', page?: number, size?: number }} params
 */
export const getAdminMembers = (params) => http.get('/api/admin/members', { params })

/** 회원 상세 (글 · 댓글 · 풀이 수, 정지 정보) */
export const getAdminMember = (memberId) => http.get(`/api/admin/members/${memberId}`)

/**
 * 회원 정지 / 해제 → 수정된 회원 상세
 * @param {{ status: 'SUSPENDED'|'ACTIVE', reason?: string }} body 정지할 때 reason 필수 (1~200자)
 */
export const changeMemberStatus = (memberId, body) =>
  http.patch(`/api/admin/members/${memberId}/status`, body)

/* ───── 커뮤니티 (F1319, F1322) ───── */

/**
 * F1319 게시글 목록 (숨긴 글 포함, 최신순)
 * @param {{ boardType?: 'QUESTION'|'SOLUTION'|'FREE', hidden?: boolean, memberId?: number, keyword?: string, page?: number, size?: number }} params
 * @returns PageResponse<{ boardId, boardType, title, writer, viewCount, commentCount, hidden, notice, createdAt }>
 */
export const getAdminBoards = (params) => http.get('/api/admin/boards', { params })

/** F1322 게시글 상세 (숨긴 글 · 숨긴 댓글도 원래 내용, 조회수 그대로) */
export const getAdminBoard = (boardId) => http.get(`/api/admin/boards/${boardId}`)

/** F1319 공지 고정 / 해제 → { boardId, notice } */
export const setBoardNotice = (boardId, notice) =>
  http.patch(`/api/admin/boards/${boardId}/notice`, { notice })

/**
 * F1319 공지글 작성 (본문은 일반 글쓰기와 같음) → { boardId }
 * @param {{ boardType, title, content, problemId? }} payload
 */
export const createNotice = (payload) => http.post('/api/admin/boards/notice', payload)

/** F1319 게시글 숨김 / 숨김 해제 → { boardId, hidden } */
export const setBoardHidden = (boardId, hidden) =>
  http.patch(`/api/admin/boards/${boardId}/hidden`, { hidden })

/** F1319 게시글 강제 삭제 (댓글 포함, 복구 불가) */
export const deleteBoardByAdmin = (boardId) => http.delete(`/api/admin/boards/${boardId}`)

/** F1319 댓글 숨김 / 숨김 해제 → { commentId, hidden } */
export const setCommentHidden = (commentId, hidden) =>
  http.patch(`/api/admin/comments/${commentId}/hidden`, { hidden })

/** F1319 댓글 강제 삭제 (복구 불가) */
export const deleteCommentByAdmin = (commentId) => http.delete(`/api/admin/comments/${commentId}`)

/* ───── 신고 (F1324) ───── */

/**
 * 신고 큐: 같은 대상의 신고를 묶어 누적 건수와 함께 (대기 중은 신고 많은 순)
 * @param {{ status?: 'PENDING'|'RESOLVED'|'REJECTED', targetType?: 'BOARD'|'COMMENT', page?: number, size?: number }} params
 */
export const getAdminReports = (params) => http.get('/api/admin/reports', { params })

/** 신고 대상 상세: 원문(숨긴 것도) + 들어온 신고 전체 */
export const getAdminReport = (targetType, targetId) =>
  http.get(`/api/admin/reports/${targetType}/${targetId}`)

/**
 * 대기 중 신고 일괄 처리
 * @param {{ action: 'RESOLVE'|'REJECT', hideTarget?: boolean, suspendWriter?: boolean, suspendReason?: string, restoreTarget?: boolean }} body
 */
export const handleAdminReport = (targetType, targetId, body) =>
  http.patch(`/api/admin/reports/${targetType}/${targetId}`, body)

/* ───── 문제 (F1320, F1326, F1327) ───── */

/**
 * 문제 목록 (비활성 포함, 문제 번호순)
 * @param {{ school?, grade?, category?, difficulty?, problemType?, conceptId?, active?: boolean, reported?: boolean, keyword?, page?, size? }} params
 */
export const getAdminProblems = (params) => http.get('/api/admin/problems', { params })

/** 문제 상세 (원문 LaTeX · HTML, 제출 수 · 정답 수, 처리 중 오류 신고 수) */
export const getAdminProblem = (problemId) => http.get(`/api/admin/problems/${problemId}`)

/** 문제 활성 / 비활성 → { problemId, active } */
export const setProblemActive = (problemId, active) =>
  http.patch(`/api/admin/problems/${problemId}/active`, { active })

/** 문제 내용 수정 (questionText · choices · answer · solution 중 바꾼 칸만) → 수정된 상세 */
export const updateAdminProblem = (problemId, changes) =>
  http.put(`/api/admin/problems/${problemId}`, changes)

/** 품질 지표 → { minAttempts, maxCorrectRate, lowAccuracy: [...], mostReported: [...] } */
export const getProblemQuality = () => http.get('/api/admin/problems/quality')

/**
 * 문제 오류 신고 목록
 * @param {{ status?: 'PENDING'|'RESOLVED'|'REJECTED', problemId?: number, page?: number, size?: number }} params
 */
export const getProblemReports = (params) => http.get('/api/admin/problem-reports', { params })

/** 문제 오류 신고 처리 (RESOLVED | REJECTED) → 처리된 신고 */
export const handleProblemReport = (problemReportId, status) =>
  http.patch(`/api/admin/problem-reports/${problemReportId}`, { status })

/* ───── AI 모니터링 · 학습 통계 · 활동 로그 (F1328 ~ F1332) ───── */

/** AI 모니터링 통계 (최근 days 일) → { days, overall, byType, providers, daily } */
export const getAdminAiStats = (days = 7) => http.get('/api/admin/stats/ai', { params: { days } })

/**
 * AI 호출 실패 목록 (최신순)
 * @param {{ callType?: 'RAG_TUTOR'|'VISION_GRADING'|'WEEKLY_REPORT', page?: number, size?: number }} params
 */
export const getAdminAiFailures = (params) => http.get('/api/admin/ai/failures', { params })

/** 학습 통계 → { minAttempts, activeDays, categories, weakConcepts, learners } */
export const getAdminLearningStats = (minAttempts) =>
  http.get('/api/admin/stats/learning', { params: { minAttempts } })

/** 대시보드 최근 활동 (가입 + 관리자 활동, 최신순) */
export const getAdminRecentActivities = (limit = 10) =>
  http.get('/api/admin/stats/activity', { params: { limit } })

/**
 * 관리자 활동 로그 (최신순)
 * @param {{ adminId?, actionType?, targetType?, targetId?, from?: 'yyyy-MM-dd', to?: 'yyyy-MM-dd', page?, size? }} params
 */
export const getAdminAuditLogs = (params) => http.get('/api/admin/audit-logs', { params })

/** 회원 제재 이력 (정지 · 해제, 그 회원 글 · 댓글의 숨김 · 삭제 · 신고 처리, 최신 50건) */
export const getAdminMemberAuditLogs = (memberId) =>
  http.get(`/api/admin/members/${memberId}/audit-logs`)

/* ───── 챌린지 · 결제 조회 · 운영 도구 (F1320, F1333 ~ F1336) ───── */

/**
 * 챌린지 목록 (최신 개설순)
 * @param {{ status?: 'ongoing'|'upcoming'|'ended', official?: boolean, keyword?: string, page?: number, size?: number }} params
 */
export const getAdminChallenges = (params) => http.get('/api/admin/challenges', { params })

/** 챌린지 상세 */
export const getAdminChallenge = (challengeId) => http.get(`/api/admin/challenges/${challengeId}`)

/** 공식 챌린지 개설 (본문은 POST /api/challenges 와 같다) → { challengeId } */
export const createAdminChallenge = (payload) => http.post('/api/admin/challenges', payload)

/** 강제 종료 (종료일을 어제로) → 바뀐 상세 */
export const closeAdminChallenge = (challengeId) =>
  http.patch(`/api/admin/challenges/${challengeId}/close`)

/** 강제 삭제 */
export const deleteAdminChallenge = (challengeId) =>
  http.delete(`/api/admin/challenges/${challengeId}`)

/**
 * 결제 주문 목록 (조회 전용)
 * @param {{ status?, planCode?, memberId?, keyword?, from?: 'yyyy-MM-dd', to?: 'yyyy-MM-dd', page?, size? }} params
 */
export const getAdminPayments = (params) => http.get('/api/admin/payments', { params })

/** 매출 집계 (최근 days 일) → { revenue, paidOrders, canceledAmount, canceledOrders, proActiveMembers, daily, byPlan } */
export const getAdminPaymentSummary = (days = 30) =>
  http.get('/api/admin/payments/summary', { params: { days } })

/** 회원 멤버십 상태 (플랜 · 크레딧 · 결제 합계 · 최근 주문 5건) */
export const getAdminMembership = (memberId) =>
  http.get(`/api/admin/members/${memberId}/membership`)

/** 공지 배너 목록 @param {{ phase?: 'ACTIVE'|'SCHEDULED'|'ENDED', page?, size? }} params */
export const getAdminSiteNotices = (params) => http.get('/api/admin/site-notices', { params })

/** 공지 배너 작성 @param {{ message, level?: 'INFO'|'WARNING', startsAt?, endsAt }} payload */
export const createAdminSiteNotice = (payload) => http.post('/api/admin/site-notices', payload)

/** 공지 배너 수정 */
export const updateAdminSiteNotice = (noticeId, payload) =>
  http.put(`/api/admin/site-notices/${noticeId}`, payload)

/** 공지 배너 삭제 */
export const deleteAdminSiteNotice = (noticeId) =>
  http.delete(`/api/admin/site-notices/${noticeId}`)

/** 금칙어 목록 @param {{ keyword?, page?, size? }} params */
export const getAdminBannedWords = (params) => http.get('/api/admin/banned-words', { params })

/** 금칙어 등록 */
export const addAdminBannedWord = (word) => http.post('/api/admin/banned-words', { word })

/** 금칙어 수정 */
export const updateAdminBannedWord = (wordId, word) =>
  http.put(`/api/admin/banned-words/${wordId}`, { word })

/** 금칙어 삭제 */
export const deleteAdminBannedWord = (wordId) => http.delete(`/api/admin/banned-words/${wordId}`)

/** 시스템 상태 (서버 · DB · AI 서버) */
export const getAdminSystemHealth = () => http.get('/api/admin/system/health')
