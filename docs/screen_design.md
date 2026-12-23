# 🖥️ Re:Solve 화면 설계서 (`v1.5`)

> **문서 목적**: Vue 3 Mobile-First 웹 애플리케이션의 전체 정보 구조(IA), 공통 레이아웃, 화면별 구성 요소·사용자 흐름·연동 API를 정의합니다.  
> **디자인 시스템**: `Pretendard` 타이포그래피, 전용 R 로고(`logo-mark.png`), `word-break: keep-all`, 시맨틱 컬러(코발트 블루 `#2f54eb`=학습 / 바이올렛 `#6d28d9`=AI·PRO / 에메랄드=정복 완료 / 앰버=취약 진단 / 레드=오답·구멍)

---

## 1. 전체 사이트맵 & 화면 구조 (`src/router/index.js`)

```text
Re:Solve (/)
 ├── 홈 (HomeView) — 모눈종이 Hero · AI 검산 라이브 프리뷰 · 오늘 학습 요약 · 참여 챌린지 배너
 ├── 인증 · 회원 · 소셜
 │    ├── /login (LoginView) — 이메일/아이디 로그인 · 비밀번호 찾기 링크 · Google OAuth · 탈퇴 계정 복구 모달
 │    ├── /password-reset (PasswordResetView) — 이메일 6자리 인증번호 기반 비밀번호 재설정
 │    ├── /signup (SignupView) — 이메일 6자리 인증번호 · 아이디/닉네임 중복확인 · 학교급/목표 설정
 │    ├── /mypage (MyPageView) — 3탭 개편(프로필 · 내 활동[작성 글/댓글/참여 챌린지] · 계정/멤버십/비밀번호 확인 탈퇴)
 │    ├── /mypage/likes (MyLikedBoardsView) — 내가 좋아요한 커뮤니티 게시글 목록
 │    ├── /mypage/follows (FollowListView) — 내 팔로잉/팔로워 목록(닉네임 검색·맞팔 배지·팔로워 삭제)
 │    ├── /members/search (MemberSearchView) — 닉네임 기반 학습 메이트 검색 · 즉시 팔로우
 │    └── /members/:memberId (MemberProfileView) & /follows — 회원 공개 프로필 · 맞팔로우 표시
 ├── 핵심 학습 루프 & 수학 아케이드
 │    ├── /diagnostic (DiagnosticView) — 3분 개념 진단 (5문항 일괄 채점 · 진단 이력 재열람)
 │    ├── /trails (TrailListView) — 11개 영역별 단계별 개념 트레일 목록
 │    │    ├── /trails/:category (TrailDetailView) — 영역 로드맵 + 🎮 영역 워밍업 게임 직결
 │    │    └── /trails/nodes/:conceptId (TrailNodeView) — 개념 설명 · 추천 영상 · 난이도별 연습
 │    ├── /arcade (ArcadeView) — 개념 트레일 1:1 연계 수학 사고력 아케이드 5종
 │    ├── /problems (ProblemListView) — 1,918문항 다중 필터 문제은행
 │    │    └── /problems/:problemId (ProblemSolveView) — 풀이 · 자동채점 · 지식그래프 · AI 튜터 · 웹연습장/Vision · 문제 오류 신고
 │    ├── /wrong-notes (WrongNoteListView) — 오답 목록 · 다중 선택 시험지 PDF 모달
 │    │    └── /wrong-notes/:detailId (WrongNoteDetailView) — 3단계 오답 처방전 · 쌍둥이 극복 졸업
 │    └── /dashboard (DashboardView) — 4탭 입체 대시보드(학습요약·16주 잔디·45종 뱃지·AI 리포트·학습일지)
 ├── 커뮤니티 · 챌린지 · 결제
 │    ├── /boards (BoardListView · 인기순 정렬) / /boards/new, :id/edit (BoardFormView · 수식 툴바·분할 미리보기·이미지 첨부) / /boards/:id (BoardDetailView · 좋아요·댓글 이미지/수식·즉시 팔로우·신고)
 │    ├── /challenges (ChallengeListView) / /challenges/new (ChallengeFormView · 추천 템플릿 칩·배너 미리보기) / /challenges/:challengeId (ChallengeDetailView · 바로 학습 CTA·완주 인증글 공유)
 │    └── /pricing (PricingView) — 요금제 5종 · 토스 결제창 · 결제 내역/영수증/취소
 │         ├── /payments/success (PaymentSuccessView) — 서버 승인 및 PRO/크레딧 지급 확인 (504/무응답 재확인 지원)
 │         └── /payments/fail (PaymentFailView) — 결제 실패/취소 안내
 ├── 통합 관리자 콘솔 (/admin/** · AdminLayout · ROLE_ADMIN 전용 · lazy-load)
 │    ├── /admin (AdminDashboardView) — 서비스 요약 · 최근 활동 · 시스템 상태
 │    ├── /admin/members (AdminMemberListView) — 회원 검색 · 정지/해제 · 제재 이력 · 멤버십 조회
 │    ├── /admin/boards & /admin/boards/notice/new — 게시글/댓글 숨김·삭제 · 공지 작성/고정
 │    ├── /admin/reports (AdminReportListView) — 게시글·댓글 신고 큐 및 일괄 처리
 │    ├── /admin/problems & /admin/problems/:id/edit — 문제 비활성/수정 · 오류 신고 · 품질 지표
 │    ├── /admin/ai & /admin/learning — AI 호출·실패 모니터링(`ai_call_log`) · 영역/취약개념 학습 통계
 │    ├── /admin/challenges & /admin/challenges/new — 공식 챌린지 개설 · 강제 종료/삭제
 │    └── /admin/payments · /admin/operations · /admin/audit-logs — 결제 조회 · 공지 배너/금칙어 · 활동 로그
 └── 전역 배너 · 플로팅 · 알림 · 모달
      ├── SiteNoticeBanner — 관리자가 등록한 서비스 상단 공지 배너 (브라우저별 닫기 유지)
      ├── AppToast — 챌린지 진행/등급 도달·공식 챌린지 AI 크레딧 적립·아케이드 신기록 실시간 토스트
      ├── UpgradeModal — AI 무료 5회 소진(`402`) 시 서버 가격 연동 업그레이드 유도 모달
      └── KakaoChatButton — 카카오톡 채널 1:1 상담 버튼 (인쇄 시 자동 숨김)
```

---

## 2. 공통 레이아웃 & 반응형 설계 (`AppHeader.vue`)

### 데스크톱 (`> 900px`)

```text
┌─────────────────────────────────────────────────────────────────────────────────────────────────┐
│ [R Re:Solve]  3분 진단  개념 트레일  문제은행  오답 클리닉  대시보드  커뮤니티  챌린지  아케이드 │ [🔍] [✦ PRO D-30] [리드 PRO] │
└─────────────────────────────────────────────────────────────────────────────────────────────────┘
```

- **브랜드 로고**: 헤더·푸터·관리자 레이아웃 공통 R 로고 이미지(`logo-mark.png`) 적용.
- **회원 검색 아이콘**: 헤더 우측에서 닉네임 기반 학습 메이트 검색 화면(`MemberSearchView`)으로 즉시 진입.
- **멤버십 배지**: PRO 회원은 `✦ PRO D-30` + 닉네임 옆 `PRO` 미니 태그 표시, 일반 회원은 `⚡ AI 5/5` 표시 (클릭 시 `/pricing` 이동).
- **관리자**: `ROLE_ADMIN` 계정 로그인 시 내비게이션 우측에 `관리자` 메뉴 자동 노출.

### 모바일 (`≤ 900px`)

- **상단 바**: 로고 + 멤버십 배지(`✦ PRO`/`⚡ 멤버십`) + 프로필 아바타 + 슬라이드 드로어 토글(문제은행·질문방·챌린지·수학 아케이드·회원 찾기·멤버십·관리자·로그아웃).
- **하단 고정 5탭 바**: `홈` · `3분진단` · `트레일` · `오답` · `대시보드` (Safe-Area 하단 패딩 대응, 카카오톡 버튼은 하단 탭바 위로 자동 회피 배치).

---

## 3. 주요 화면별 상세 설계

### SCR-01. 홈 랜딩 (`HomeView.vue` · `/`)

- **주요 구성**: 모눈종이 배경 Hero 섹션(핵심 가치 카피 + `3분 개념 진단 시작하기` / `개념 트레일 보기` CTA) + 우측 **실시간 AI 검산 라이브 프리뷰 카드** + 로그인 시 `오늘 학습 현황` KPI 4카드 및 **참여 중인 챌린지 요약 배너**.
- **연동 API**: 로그인 시 `GET /api/dashboard/summary`, `GET /api/challenges?joined=true`.

### SCR-02. 회원가입 · 로그인 · 비밀번호 찾기 · 마이페이지 3탭 · 소셜 (`SignupView`, `LoginView`, `PasswordResetView`, `MyPageView`, `MyLikedBoardsView`, `MemberSearchView`, `FollowListView`)

- **주요 구성**:
  - 회원가입: 이메일 중복 확인 → 6자리 인증번호 발송(60초 쿨다운 타이머) 및 검증 → 아이디·비밀번호(실시간 규칙 체크)·닉네임·학교급·학년·일일 목표·약관 동의.
  - 로그인 & 비밀번호 찾기: 아이디/이메일 통합 입력 + 비밀번호 찾기(`/password-reset`) + Google OAuth 버튼. `403 WITHDRAWN_MEMBER` 수신 시 탈퇴 계정 복구 모달 자동 팝업, `403 SUSPENDED_ACCOUNT` 수신 시 정지 사유 안내.
  - 마이페이지 3탭 & 좋아요한 글: **프로필 · 내 활동(작성 글·댓글·참여 챌린지·좋아요한 글) · 계정(비밀번호 변경·최초 아이디 설정·비밀번호 본인 확인 탈퇴)**.
  - 회원 검색 & 팔로우: 닉네임 검색, `맞팔로우` 관계 배지(`FollowRelationBadge`), 팔로잉/팔로워 목록 내 닉네임 검색 및 팔로워 삭제.
- **연동 API**: `POST /api/auth/*`, `GET /api/members/me/boards|comments|activity-summary|likes`, `GET /api/members/search`, `GET/POST/DELETE /api/members/*/follow*`.

### SCR-03. 3분 빠른 개념 진단 (`DiagnosticView.vue` · `/diagnostic`)

- **주요 구성**: 학교급 선택 바 → 5문항 카드(진행 바 + 객관식/주관식 입력) → 일괄 제출 결과 리포트(총점, 영역별 정답률 바, 최취약 영역 추천 트레일 바로가기, 과거 진단 이력 다시 보기). 제출 시 챌린지 합산 반영 토스트 및 공식 챌린지 AI 크레딧 보상 토스트 자동 노출.
- **연동 API**: `GET /api/problems/diagnostic`, `POST /api/study-logs/diagnostic-submit`, `GET /api/study-logs`.

### SCR-04. 단계별 개념 트레일 & 노드 상세 (`TrailListView`, `TrailDetailView`, `TrailNodeView`)

- **주요 구성**:
  - 목록: 학교급 필터 + 영역별 정복률 프로그레스 바 + 추천 영역 배지 + 다음 도전 개념 바로가기.
  - 상세 로드맵: 학년·학기순 단계 카드(`UNTRIED` / `WEAK` / `MASTERED` 상태 색상 구분) + 상단 **`🎮 이 영역 워밍업 게임 →`**(`/arcade?game=...` 직결).
  - 노드 상세: 개념 설명(`MathContent`) + **추천 개념 영상 패널(`ConceptVideoPanel` — 칸아카데미/YouTube 인앱 재생)** + 직계 선수/후속 개념 칩 + 난이도(`하→중→상`)순 연습 문제 리스트.
- **연동 API**: `GET /api/trails`, `GET /api/trails/detail?category=`, `GET /api/trails/nodes/{conceptId}`.

### SCR-05. 문제은행 목록 (`ProblemListView.vue` · `/problems`)

- **주요 구성**: 4단 드롭다운 필터(학교급·영역·난이도·유형) + 키워드 검색 바 + 2열 문제 카드 그리드(`formatMathPreview`로 수식·표 절단 방지) + 페이지네이션.
- **연동 API**: `GET /api/problems/filters`, `GET /api/problems`.

### SCR-06. 문제 풀이 · 지식 그래프 · AI 튜터 · 웹 연습장 (`ProblemSolveView.vue` · `/problems/:problemId`)

- **화면 와이어프레임**:

```text
[ ← 문제은행으로 ]                                     [ ✏️ 웹 연습장 ] [ ● 풀이 시간 01:24 ]
┌────────────────────────────────────────────────────────────────────────────────────────┐
│ [중1] [문자와 식] [난이도 하] [식의 값]                                #240 문제 오류 신고 │
│ 문제 본문 (KaTeX 수식 + HTML 표 안전 렌더링)                                             │
│ [ 객관식 ①~⑤ 2열 버튼 또는 주관식 입력란 ]                                               │
│ [✓] 오답 시 오답노트에 자동 등록                              [ 답안 제출 · 자동 채점 ]  │
└────────────────────────────────────────────────────────────────────────────────────────┘
┌────────────────────────────────────────────────────────────────────────────────────────┐
│ [ 선수 개념 · 추천 ]         [ AI 개념 역추적 튜터 ]         [ 손글씨 Vision 채점 ]      │
│ ────────────────────────────────────────────────────────────────────────────────────── │
│ • TAB 1: 인터랙티브 지식 그래프 (드래그·줌·구멍 펄스·노드 클릭 영상) + 쌍둥이/징검다리   │
│ • TAB 2: AI 쿼터 바 + 질문 입력 + 3단계 로딩 UX + gpt-5.4-mini Markdown/LaTeX 해설     │
│ • TAB 3: AI 쿼터 바 + [웹 손글씨·수식 연습장 | 공책 사진 업로드] 전환 + 부분점수/첨삭    │
│ • 하단 : 이 문제의 과거 AI 코칭 · Vision 첨삭 아코디언 이력                              │
└────────────────────────────────────────────────────────────────────────────────────────┘
```

- **핵심 인터랙션**: 제출 시 진행 중인 챌린지 반영·등급 달성 및 공식 챌린지 크레딧 적립 토스트 자동 출력. 문제 전환 시 요청 순번(`problemSeq`)으로 이전 문제 비동기 응답 덮어쓰기 차단. AI 호출 시 쿼터 소진(`402`)이면 `UpgradeModal` 팝업.
- **연동 API**: `GET /api/problems/{id}`, `/concepts`, `/recommend`, `POST /api/problems/{id}/reports`, `POST /api/study-logs/submit`, `POST /api/ai/tutor`, `POST /api/ai/vision-grade`, `GET /api/ai/coaching-logs`.

### SCR-07. 오답 클리닉 목록 & 나만의 오답 시험지 PDF (`WrongNoteListView`, `WrongNoteExamModal`)

- **주요 구성**: 극복 상태(`미극복`/`극복 완료`)·오답 원인·영역 필터 + 문항 다중 체크박스(페이지 이동 시 선택 유지) + **`오답 시험지 만들기 (N문항)`** 모달(시험지 제목·1단/2단 조판·풀이 여백·빠른 정답표/모범 해설 포함 옵션 → 브라우저 네이티브 `@page` A4 PDF 인쇄). 제외 실패 시 목록을 유지하고 토스트로 안내.
- **연동 API**: `GET /api/wrong-notes`, `DELETE /api/wrong-notes/{detailId}`.

### SCR-08. 오답 클리닉 처방전 상세 (`WrongNoteDetailView.vue` · `/wrong-notes/:detailId`)

- **주요 구성**: 상단 3단계 진행 배너(`원인·메모` → `선수 개념·징검다리` → `쌍둥이 극복 졸업`)
  1. **원문제 요약**: 객관식 `①~⑤` 파싱 + 내 오답(`내 답안`)·정답(`정답`) 배지 하이라이트 + `AI 튜터 질문 →` / `손글씨 첨삭 →` 탭 직행 버튼(`?tab=tutor|vision`).
  2. **STEP 01 원인·메모**: 4종 원인 칩(`개념부족`/`계산실수`/`문제오독`/`시간부족`, 재클릭 해제 가능) + 회고 메모 저장 (저장 실패 시 `saveError`로 분리 표시해 입력 내용 보존).
  3. **STEP 02 선수 개념·징검다리**: 지식 그래프 구멍 진단 + 징검다리 쉬운 문항 워밍업.
  4. **STEP 03 쌍둥이 극복 졸업**: 쌍둥이 탭(비동기 전환 경합 방어) + **접이식 `✏️ 풀이 연습장`(`HandwritingPad`)** + 실제 경과 시간 측정 제출 → 오답 시 정답·해설 비공개, 정답 시 자동 졸업 및 챌린지/공식 크레딧 토스트 반영.
- **연동 API**: `GET/PATCH /api/wrong-notes/{detailId}`, `POST /api/wrong-notes/{detailId}/verify`.

### SCR-09. 입체 학습 대시보드 (`DashboardView.vue` · `/dashboard`)

- **4개 세부 탭 (`?tab=overview|badges|report|logs`)**:
  1. **학습 요약**: 제목 옆 `✦ PRO D-30` 배지, KPI 4카드, **2단 벤토 그리드(좌: 16주 학습 잔디 `StudyHeatmapCard` / 우: 대표 뱃지 9개 `BadgePreviewCard`)**, 영역별 밸런스(정답률 vs Vision), 최근 7일 막대 차트, 취약 개념 TOP 5 & 뿌리 개념 처방.
  2. **성취 뱃지 (`AchievementBadgesCard`)**: 학습자 등급(`Lv.1~6`)·티어별 획득 수·카테고리 필터·**45종 성취·영역 마스터·챌린지·아케이드·`Re:Solve PRO` 뱃지 도감**.
  3. **AI 주간 리포트**: 잔여 AI 쿼터 칩 + 3단계 로딩 리포트 생성 + 주차별 아카이브 탭.
  4. **내 학습 일지 (`StudyLogPanel`)**: 일일 학습 세션 CRUD (풀이 기록이 포함된 일지는 날짜 입력 비활성화).
- **연동 API**: `GET /api/dashboard/overview`, `GET/POST/PUT/DELETE /api/study-logs`, `GET/POST /api/ai/reports/weekly`, `GET /api/challenges?joined=true&myStatus=COMPLETED`.

### SCR-10. 학습 습관 챌린지 (`ChallengeListView`, `ChallengeFormView`, `ChallengeDetailView`)

- **목록 (`/challenges`)**: 상태 탭(`진행 중`/`시작 전`/`끝난 챌린지`/`내 챌린지`) + 영역 드롭다운 + 5종 목표 유형 필터(`문제 풀기`/`정답 맞히기`/`매일 출석`/`오답 극복`/`연속 풀기`) + 공식 챌린지 상단 고정 카드(`ChallengeCard`).
- **개설 (`/challenges/new`)**: 상단 **원클릭 추천 템플릿 칩 6종(`challengeTemplates.js`)**, 5종 목표 유형 선택 카드, 대상 영역, 시작일/종료일, 목표 수치, 하루 최소 문제 수(`STUDY_DAYS`/`STREAK_SOLVE`), 정원, 제목·설명·배너 URL 입력(**`ChallengeBanner` 실시간 미리보기 & 로드 실패 시 유형별 기본 배너 대체**) + 우측 실시간 카드 미리보기.
- **상세 (`/challenges/:challengeId`)**: 상단 배너(`ChallengeBanner`)·메타 정보, 목표 안내, **활동/출석 달력(`ChallengeAttendanceCalendar`)**, **참여자 랭킹(`ChallengeRanking`)**, 우측 **내 진행 카드**(진행률 바·현재 순위·연속 기록·**브론즈~마스터 등급 사다리 `ChallengeTierLadder`**·**바로 학습하러 가기 주 CTA**·진행도 새로고침·참여/취소·**완주 인증글 공유(`/boards/new?fromChallenge=`)**·개설자 삭제). 공식 챌린지 `GOLD(+1)`·`완주(+2)` 달성 시 AI 크레딧 자동 적립.
- **연동 API**: `GET/POST/DELETE /api/challenges*`, `POST /join`, `DELETE /leave`, `PATCH /progress`.

### SCR-11. 멤버십 · AI 크레딧 · 토스페이먼츠 결제 (`PricingView`, `PaymentSuccessView`, `PaymentFailView`, `UpgradeModal`)

- **주요 구성**:
  - 상단 현재 플랜 현황 배너(`PRO 멤버십 이용 중` 또는 `오늘 무료 N/5회 · 영구 크레딧 M회`).
  - `요금제 · 크레딧 충전` 탭: 무제한 PRO 패스 3종(7일/30일/90일) + 영구 크레딧 2종(15회/55회, 공식 챌린지 크레딧 보상 안내 포함) + Basic vs PRO 비교표 → 클릭 시 토스페이먼츠 SDK v2 결제창 실행.
  - `결제 내역 · 영수증 · 환불` 탭: 주문 상태 배지, 매출전표 링크(`영수증 ↗`), `결제 취소` 버튼(혜택 자동 회수).
  - 승인/실패 콜백 화면: `/payments/success`에서 65초 타임아웃으로 서버 승인 API 호출 후 영수증 요약 출력 및 전역 `PRO` 배지 즉시 갱신. 응답 미수신/`504` 시 중복 결제를 막기 위해 **`결과 다시 확인`** 버튼 제공. `UpgradeModal`은 `GET /api/payments/plans` 서버 가격과 무료 한도를 동적 표시.
- **연동 API**: `GET /api/payments/plans`, `/membership`, `/orders`, `POST /api/payments/prepare`, `/confirm`, `/orders/{orderId}/cancel`.

### SCR-12. 커뮤니티 · 통합 관리자 콘솔 (`Board/*`, `/admin/**`)

- **커뮤니티 목록 (`/boards`)**: 유형(`질문`/`풀이공유`/`자유`)·키워드·`팔로잉 피드` 필터 + **정렬(`최신순`/`인기순` `sort=likes`)**, `BoardListItem` 좋아요·댓글·조회수 표시.
- **커뮤니티 작성/수정 (`/boards/new`, `/boards/:id/edit`)**: **LaTeX 수식 템플릿 툴바(`MathToolbar.vue`, 그리스 문자·기호 포함, IME 조합 안전 삽입)**, **좌우 분할 실시간 KaTeX·이미지 미리보기**, **이미지 첨부(`ImageAttachButton.vue` — 파일 선택·붙여넣기·드래그 앤 드롭, 작성 칸 `![사진 N]` 축약 토큰 & 하단 본문 썸네일)**, 챌린지 완주 인증글 자동 초안(`?fromChallenge=`), 금칙어 포함 시 차단 안내.
- **커뮤니티 상세 (`/boards/:id`)**: 문제 ID 태그 연동 카드, **게시글 좋아요 토글(`LikeButton.vue`)**, `MathContent` 본문·첨부 이미지 안전 렌더링, 댓글 수식 툴바·이미지 첨부(최대 2장)·작성자 옆 즉시 팔로우 버튼·신고 버튼·숨김 댓글 안내 처리.
- **통합 관리자 콘솔 (`/admin/**`, `AdminLayout`, `ROLE_ADMIN` 전용)**: 대시보드·시스템 헬스(`/admin`), 회원 정지·제재 이력·멤버십(`/admin/members`), 게시글/댓글 숨김·삭제·공지(`/admin/boards`), 신고 큐 일괄 처리(`/admin/reports`), 문제 비활성/수정·오류 신고·품질 지표(`/admin/problems`), AI 호출 모니터링(`/admin/ai`), 학습 통계(`/admin/learning`), 공식 챌린지 관리(`/admin/challenges`), 결제 조회(`/admin/payments`), 공지 배너·금칙어(`/admin/operations`), 활동 로그(`/admin/audit-logs`).
- **연동 API**: `GET/POST/PUT/DELETE /api/boards*`, `POST/DELETE /api/boards/{id}/like`, `POST/GET /api/community/images*`, `/api/comments*`, `POST /api/reports`, `GET /api/site-notice`, `/api/admin/**`.

### SCR-13. 수학 사고력 아케이드 (`ArcadeView.vue` · `/arcade`)

- **화면 와이어프레임**:

```text
┌──────────────────────────────────────────────────────────────────────────────────────────┐
│ MATH THINKING ARCADE · 수학 사고력 아케이드                        [ 개념 트레일 전체 보기 ] │
│ [ 워들 3승 ] [ 그래프 5회 ] [ 도형 변환 4회 ] [ 통계 밸런스 3회 ] [ 스프린트 최고 120점 ]  │
├──────────────────────────────────────────────────────────────────────────────────────────┤
│ [🔢 수식 워들]   [📈 그래프 저격수]   [📐 도형 변환 랩]   [🎲 통계 밸런스]   [⚡ 60초 스프린트]│
│  수와연산·식       함수·수열·미적분         기하            확률과 통계       전영역·대학수학 │
├──────────────────────────────────────────────────────────────────────────────────────────┤
│                         선택된 인터랙티브 수학 게임 스테이지                               │
├──────────────────────────────────────────────────────────────────────────────────────────┤
│ TRAIL CONNECTION · 워밍업 완료! 관련 개념으로 이어가기    [트레일 가기 →] [관련 문제 풀기] │
└──────────────────────────────────────────────────────────────────────────────────────────┘
```

- **주요 구성**: 5대 영역 트레일과 1:1 매핑된 인터랙티브 수학 게임 5종(`MathleGame`, `GraphSniperGame`, `GeoTransformGame` — 4종 도형·`y=x` 대칭/시계 90° 회전·Par 난이도 상승, `StatsBalanceGame`, `SprintGame` — 대학수학 32 OX 비복원 덱 + 5종 동적 계산·오답 감점/잠금 연타 방지), `?game=` 쿼리 파라미터 동기화, 회원별 로컬 최고기록 저장(`arcadeStorage.js`), 하단 대응 개념 트레일·문제은행 직행 배너, 대시보드 아케이드 성취 뱃지 3종 자동 연동.
- **연동 저장소 / 라우트**: `localStorage` (`resolve:arcade:v1:{memberId|guest}`), `/trails/:category`, `/problems?category=`.