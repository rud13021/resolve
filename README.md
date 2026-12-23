# Re:Solve : 개념 역추적·AI 첨삭 수학 성장 플랫폼

> **틀린 문제의 뿌리 개념까지 찾아 실력으로 완성하는 지식 그래프·Vision AI 기반 수학 성장 플랫폼**  
> SSAFY 1학기 관통 프로젝트

---

## 📌 프로젝트 소개

**Re:Solve**는 단순히 틀린 문제만 모아두는 기존 오답노트의 한계를 넘어, **3분 진단 → 개념 트레일 & 트레일 연계 수학 아케이드 워밍업 → 인터랙티브 지식 그래프 역추적 & 개념 영상 → 웹 손글씨 연습장 · 공책 사진 Vision 과정 첨삭 → 쌍둥이 극복 졸업 & 나만의 오답 시험지 PDF → 학습 습관 챌린지(5종 목표·등급·바로 학습 CTA·공식 챌린지 AI 크레딧 보상) → 수식 툴바·이미지 첨부·좋아요 기반 수학 커뮤니티 → 입체 대시보드(16주 학습 잔디·45종 성취 뱃지) · 마이페이지 3탭 → 토스페이먼츠 PRO 멤버십 & AI 크레딧 → 통합 관리자 콘솔(신고·문제오류·금칙어·공지 배너·AI 모니터링)**까지 하나의 성장 루프로 연결하는 풀스택 AI 수학 학습 플랫폼입니다.

### 핵심 차별화 4단계 성장 루프

1. **3분 빠른 개념 진단**: 학교급(중·고·대학)별 핵심 5문항으로 현재 실력과 최취약 영역을 진단하고 맞춤형 개념 트레일로 즉시 안내합니다.
2. **단계별 개념 트레일 · 수학 아케이드 & 개념 영상 학습**: 11개 수학 영역을 학년·학기순 로드맵으로 정렬해 숙련도(`UNTRIED`/`WEAK`/`MASTERED`), 칸아카데미·유튜브 개념 영상, 난이도(`하→중→상`)순 문제를 제공하며, 각 영역과 1:1로 연결된 **수학 사고력 아케이드 5종**(수식 워들·그래프 저격수·도형 변환 랩·통계 밸런스·60초 스프린트)으로 수학적 직관을 워밍업할 수 있습니다.
3. **인터랙티브 지식 그래프 & AI RAG 튜터**: MySQL `WITH RECURSIVE`로 1,631개 개념·3,446개 선수 연결 지식 그래프를 깊이 3단계까지 역추적해 방향 그래프로 시각화하고, 3중 폴백 AI 서버(`GMS → 공용 gemini-gateway → 개인 Gemini API`)가 교육과정 기반 LaTeX 해설을 제공합니다.
4. **웹 손글씨 연습장 · Vision 과정 채점, 쌍둥이 극복 & 챌린지 보상 루프**: 화면의 **웹 손글씨·수식 입력 연습장**(격자 제거 순백 PNG 자동 변환) 또는 공책 풀이 사진으로 Vision AI가 줄 단위 검산·부분점수(0~100)·오류 단계를 첨삭합니다. 쌍둥이 문제로 오답을 극복하고, 공식 챌린지 `GOLD`/`완주` 달성 시 무료 AI 크레딧 보상을 받으며, 미극복 오답은 A4 시험지 PDF로 인쇄할 수 있습니다.

---

## ✨ 주요 기능

| 영역                         | 주요 기능                                                                                                                                                                                                                                                                                                                                                       |
| :--------------------------- | :-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **진단 · 트레일 · 아케이드** | 3분 빠른 개념 진단(5문항 일괄 채점·이력 재열람), 11개 영역 개념 트레일 로드맵, 칸아카데미·유튜브 개념 영상, **개념 트레일 1:1 연계 수학 사고력 아케이드 5종**(수식 워들·그래프 저격수·도형 변환 랩 4종 도형/Par 난이도 상승·통계 밸런스·60초 스프린트 대학수학 32 OX+동적 계산/연타 방지)                                                                       |
| **문제은행 · 풀이**          | 중·고·대학 1,918문항 다중 필터 검색, LaTeX 수식·HTML 표 안전 렌더링(`KaTeX` + `DOMPurify`), 자동 채점 정규화, 풀이 시간 측정, 쌍둥이·징검다리 추천, **웹 손글씨·수식 입력 연습장**, 문제 오류 신고                                                                                                                                                                |
| **지식 그래프**              | 뿌리 개념 → 핵심 개념 방향 인터랙티브 지식 그래프(드래그·줌·구멍 개념 펄스·경로 강조·리스트 전환), 노드 클릭 시 설명·개념 영상 즉시 연동                                                                                                                                                                                                                        |
| **오답 클리닉**              | 오답 자동 등록, 원문제 보기 내 오답·정답 하이라이트, 원인 태깅(4종)·회고 메모, AI 튜터·손글씨 탭 직행, 쌍둥이 문제 접이식 웹 연습장 및 극복 졸업 인증, **나만의 오답 시험지 인쇄/PDF**(1·2단·뒷장 해설지)                                                                                                                                                       |
| **AI 심화 코칭**             | 선수 개념 역추적 RAG 튜터(`gpt-5.4-mini`), 웹 연습장·공책 사진 손글씨 Vision 채점(`gemini-3.5-flash`), AI 주간 메타인지 리포트 (**3중 자동 폴백 `v0.2.3`**, 매일 무료 5회 KST 리셋 + 크레딧/PRO 무제한, `ai_call_log` 호출 모니터링)                                                                                                                              |
| **학습 습관 챌린지**         | 5종 목표 유형(`SOLVE_COUNT`/`CORRECT_COUNT`/`STUDY_DAYS`/`WRONG_RESOLVE`/`STREAK_SOLVE`), 진행 원장 중복 방지, 브론즈~마스터 등급 사다리, **원클릭 추천 템플릿 칩 6종 · 배너 미리보기/기본 배너 · 바로 학습하러 가기 CTA · 완주 인증글 공유**, **공식 챌린지 `GOLD(+1)`·`완주(+2)` AI 크레딧 자동 적립**                                                        |
| **입체 대시보드**            | **4개 세부 탭(`학습 요약 · 성취 뱃지 · AI 주간 리포트 · 내 학습 일지`)**, 누적/일일 목표, **최근 16주 학습 잔디**, **45종 성취·영역·챌린지·아케이드·PRO 뱃지 & 학습자 칭호(Lv.1~6)**, 영역 밸런스(정답률 vs Vision), 취약 개념 TOP 5 뿌리 역추적, 학습 일지 CRUD                                                                                                |
| **결제 · 멤버십**            | **토스페이먼츠 SDK v2 연동**(학생 맞춤 PRO 7/30/90일 패스 & 영구 AI 크레딧 15/55회팩), 서버 금액 위변조 검증·`Idempotency-Key`·`FOR UPDATE` 락 승인, 헤더/대시보드 `PRO` 배지, 무료 5회 소진 모달(`402`), 결제 내역·영수증·결제 취소(혜택 회수)                                                                                                                 |
| **소셜 · 마이페이지 · 커뮤니티 · 관리자** | 이메일/아이디 로그인·이메일 인증·비밀번호 찾기·Google OAuth·**탈퇴 시 비밀번호 본인 확인 & 탈퇴 계정 복구**, **마이페이지 3탭(프로필·내 활동[작성 글/댓글/참여 챌린지]·계정)**, **닉네임 회원 검색·맞팔로우 배지·댓글 즉시 팔로우·팔로잉 피드**, **커뮤니티 좋아요·인기순·LaTeX 수식 툴바 & 분할 미리보기·글(10장)/댓글(2장) 이미지 첨부(EXIF 보정·정리 배치)·신고/금칙어 차단**, **통합 관리자 콘솔(`F1318~F1336`: 회원 정지·신고 처리·문제 비활성/수정·서비스 공지 배너·금칙어·AI 호출 모니터링·활동 로그)**, **카카오톡 채널 1:1 상담** |

---

## 🏗️ 시스템 아키텍처 및 기술 스택

```text
[Vue 3 Frontend :5173]  ──(Axios + JWT)──▶  [Spring Boot Backend :8080]  ──(RestClient)──▶  [FastAPI AI Server :8000]
   (Mobile-First UI                             │             │                                (1순위 GMS -> 2순위 공용 Gateway
    + Toss SDK v2)                              │             └──────────▶ [Toss Payments API]   -> 3순위 개인 Gemini API)
                                                └──────────────▶ [MySQL 8.4 :3306] ◀─────────────┘
                                                                 (resolve_db · 26 Tables)
```

| 계층              | 기술 스택                                                                                                                                                                    |
| :---------------- | :--------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Frontend**      | Vue 3 (Composition API), Vite, Pinia, Vue Router, Axios, KaTeX, DOMPurify, HTML5 Canvas (Pointer Events), SVG 인터랙티브 그래픽, Toss Payments SDK v2, YouTube Data API v3   |
| **Backend**       | Java 17+ (Gradle Toolchain: JDK 21), Spring Boot, Gradle, MyBatis, Spring Security / JWT, Google OAuth, JavaMailSender, RestClient (FastAPI · Toss Payments), Swagger, ImageIO/WebP · Scheduled Cleanup, KST `Clock` 통일 |
| **AI Server**     | Python 3.11+, FastAPI (`v0.2.3`), Uvicorn, AsyncOpenAI / httpx (SSAFY GMS `gpt-5.4-mini` · `gemini-3.5-flash` → 공용 `gemini-gateway` → 개인 Gemini API 3중 폴백)            |
| **Database**      | MySQL 8.4 (InnoDB, `utf8mb4`), Recursive CTE (`WITH RECURSIVE`), PyMySQL (**총 26개 테이블**, `001 ~ 012` 통합 DDL 반영)                                                       |
| **Data Pipeline** | Python (pandas, scikit-learn TF-IDF), SQL 7차 정제(`v2.5`), AI Hub / KMMLU / Orca-Math / MMMLU                                                                               |
| **Infra / Deploy**| AWS EC2 (Ubuntu Linux), Docker / Docker Compose, GitLab CI/CD (`deploy` 브랜치 자동 배포 · KST 고정)                                                                          |

---

## 🤖 AI 아키텍처 · F1316/F1317 도메인 치환 · 보안 및 로그 연동

SSAFY 기본 기획의 AI 심화 요구사항(`F1316 ~ F1317`)을 수학 교육 도메인에 맞게 치환하고, 보안·비용·관측성까지 서버 계층에서 통합 제어합니다.

### 1. F1316 / F1317 도메인 치환 매핑

| 요구사항 ID | 기본 기획서 역할 | Re:Solve 수학 도메인 구현 | 핵심 엔드포인트 (`Spring Boot` → `FastAPI`) |
| :---------- | :--------------- | :------------------------ | :------------------------------------------ |
| **F1316** | 개인화 AI 코칭 / 추천 | **지식 그래프 선수 개념 역추적 RAG 튜터 (`gpt-5.4-mini`)** + **AI 주간 메타인지 리포트** | `POST /api/ai/tutor` → `/api/ai/tutor/diagnose`<br>`POST /api/ai/reports/weekly` → `/api/ai/report/weekly` |
| **F1317** | 이미지 기반 AI 분석 | **웹 손글씨·수식 연습장(격자 제거 순백 PNG) & 공책 사진 Vision 과정 채점 (`gemini-3.5-flash`)** | `POST /api/ai/vision-grade` → `/api/ai/vision/grade` |

### 2. 서버 단 중계 & API 키 환경변수 격리 원칙

- **프론트엔드 직접 호출 금지**: Vue 3(`:5173`)는 어떠한 LLM API 키도 보유하지 않으며, 항상 JWT 인증을 거쳐 Spring Boot(`:8080`)만 호출합니다.
- **중앙 통제 파이프라인**: `Spring Boot (AiService)`가 **① `FOR UPDATE` 행 잠금 선차감(`402 AI_QUOTA_EXCEEDED`) → ② FastAPI(`:8000`) 중계 호출 → ③ 결과 저장 → ④ 실패 시 선차감 쿼터 자동 환불 → ⑤ 호출 지표 기록**을 일괄 처리합니다.
- **환경변수·시크릿 분리 (Git 제외)**:
  - `ai-server/.env`: `ai-server/.env.example` 복사 후 `GMS_API_KEY` (1순위), `GEMINI_GATEWAY_KEY` (2순위), `GEMINI_API_KEY` (3순위), DB 접속 정보 입력
  - `backend/src/main/resources/application-secret.yml`: `application-secret.yml.example` 복사 후 `spring.datasource.*`, `jwt.secret`(32바이트 이상), `app.google.client-id`, `spring.mail.*`, `app.toss.secret-key` 입력
  - `frontend/.env.local`: 공개 클라이언트 키(`VITE_TOSS_CLIENT_KEY`, `VITE_YOUTUBE_API_KEY`)만 제한 사용

### 3. AI 실사용 · 실패 · 쿼터 로그 테이블 연동

| 구분 | 저장 테이블 | 주요 기록 컬럼 | 활용 화면 / API |
| :--- | :---------- | :------------- | :-------------- |
| **실사용 결과 로그** | `ai_coaching_log`, `ai_weekly_report` | `coaching_type`, `traced_concept_ids`, `ocr_extracted_text`, `partial_score`, `ai_feedback`, `summary_json` | 문제 풀이 과거 AI 이력, 대시보드 주간 리포트 아카이브 (`GET /api/ai/*`) |
| **성공·실패·폴백 모니터링** | `ai_call_log` (`011`) | `call_type`, `used_model`(`gms/*`·`gateway/*`·`gemini/*`), `success`(1/0), `latency_ms`, `error_message` | 관리자 AI 모니터링 (`/admin/ai`, `GET /api/admin/stats/ai`, `/api/admin/ai/failures`) |
| **쿼터·크레딧·결제 로그** | `member_membership`, `payment_order` (`005`) | `plan_type`, `daily_free_used`(KST 5회), `ai_credits`(충전+공식 챌린지 보상), `order_id`, `status` | 헤더 쿼터 배지, `402` 업그레이드 모달, 요금제·결제 내역 (`/pricing`, `/admin/payments`) |

---

## 🧪 핵심 흐름 런타임 검증 요약

상세 실행 로그·동시성 부하·DB 검증 SQL은 [통합 검증 & E2E 테스트 리포트 (`docs/qa_e2e_report.md`)](docs/qa_e2e_report.md)에 정리되어 있습니다.

| 검증 영역 | 실행 근거 및 런타임 관측 결과 | 상태 |
| :--- | :--- | :--: |
| **신규 DB 구축 & 7차 SQL 정제 (`v2.5`)** | `docs/schema.sql` 26개 테이블 클린 생성 → 개념 1,631 / 엣지 3,446 / 문제 **1,918건** · 확장 회귀 검증 **0건** | **PASS** |
| **백엔드 · 프론트 자동화 검증** | `./gradlew test` (인증·비밀번호 찾기·마이페이지·커뮤니티·챌린지·결제·관리자 `010~012`·`AiCallRecorderTest`) · `npm run build` 통과 | **PASS** |
| **AI 3중 폴백 & 쿼터 보호 (`v0.2.3`)** | 1순위 `gpt-5-mini 404` + 2순위 Gateway `503` 동시 장애 시 3순위 Gemini `200 OK` 무중단 응답, `gpt-5.4-mini` 승격 후 1순위 `200 OK` 복구, 행 잠금 선차감·실패 환불 및 무료 5회 소진 시 `402` 차단 | **PASS** |
| **챌린지 동시성 & 공식 크레딧 보상** | 동일 문제 20건 병렬 제출(+1 보장), 정원 1자리 10명 경합(1성공/9 `409`), 교착 0건, HTTP 58/58, 공식 챌린지 `GOLD(+1)`/`완주(+2)` 크레딧 적립 확인 | **PASS** |
| **토스 결제 · 커뮤니티 · 관리자** | 테스트 결제 승인(`approveNo: 00000000`) → `PRO` 즉시 반영, 금칙어 `400 BANNED_WORD_INCLUDED`, 신고·활동 로그(`admin_action_log`) 적재 확인 | **PASS** |

### 주요 평가 항목(도메인 치환 · 비기능 요구사항) 실제 코드 근거

| 항목 ID | 평가 항목 (도메인 치환) | 실제 구현 파일 · API · 코드 근거 |
| :--- | :--- | :--- |
| **F1305** | 학습 · 취약점 분석 및 시각화 *(식단 분석 도메인 치환)* | • **Backend**: `backend/.../domain/dashboard` (`DashboardController`, `DashboardService`, `DashboardMapper.xml`) — `GET /api/dashboard/overview`, `/summary`, `/category-balance`, `/weak-concepts` (영역별 정답률 vs Vision 부분점수 밸런스·진단 태그, 반복 오답 TOP 5 뿌리 선수 개념 역추적, 최근 7일 추이)<br>• **Frontend**: `frontend/src/views/dashboard/DashboardView.vue` (4탭 대시보드), `components/dashboard/StudyHeatmapCard.vue` (16주 학습 잔디), `AchievementBadgesCard.vue` · `utils/badges.js` (45종 성취 뱃지·칭호) |
| **F1309** | 회원 탈퇴 · 본인 확인 · 계정 복구 | • **Backend**: `MemberController` (`DELETE /api/members/me`), `MemberService`, `WithdrawRequest` (비밀번호 본인 확인 → Soft Delete `INACTIVE`, 이메일 인증 복구 `POST /api/auth/restore`), `MemberServiceWithdrawTest` |
| **NF1301** | 사용자 편의성 (UX · 입력 보조 · 오류 안내) | • **학습·커뮤니티 UX**: `MathToolbar.vue` (LaTeX 수식 툴바·분할 미리보기), `HandwritingPad.vue` (웹 손글씨 연습장), `AppToast.vue` (실시간 진행·등급·보상 토스트), AI 3단계 스켈레톤 로딩, `utils/error.js` 필드별 오류 표시, `KakaoChatButton.vue` (1:1 상담) |
| **NF1302** | 가용성 (반응형 웹 · 크로스 디바이스) | • **Viewport**: `frontend/index.html` (`width=device-width, initial-scale=1.0`)<br>• **Media Query & 유연 레이아웃**: `AppHeader.vue` (`@media (max-width: 1040px)`, `@media (max-width: 900px)` 하단 고정 5탭 바 + 슬라이드 드로어 전환), `HomeView.vue` (`@media (max-width: 980px)`, `(max-width: 720px)` Grid 반응형), `PricingView.vue` (`960px`/`640px`), `ProblemListView.vue` (`820px`/`640px`), `assets/main.css` (`word-break: keep-all`, 버튼 줄바꿈 방지), `KakaoChatButton.vue` (모바일 하단 탭바 회피·`@media print` 숨김) |
| **NF1303** | 응답성 (성능 최적화 · 비동기 · 모니터링) | • **DB·서버**: `docs/schema.sql` 복합 인덱스(`idx_problem_filter`, `idx_detail_member_wrong`, `idx_detail_member_solved`, `idx_cp_member_status`, `idx_board_type_created`), `study_log_detail.member_id` 역정규화, `PageResponse` 서버 페이징, `ORDER BY RAND()` 배제, FastAPI `asyncio.to_thread()` DB 격리 + `AsyncOpenAI`/`httpx` 비동기 호출<br>• **프론트·관측성**: `router/index.js` 라우트 Lazy-Loading, 손글씨 사진 2000px 클라이언트 리사이즈/압축, `localStorage` 개념 영상 캐싱, `ai_call_log.latency_ms` 응답시간(평균·P95) 관리자 실시간 모니터링 |
| **NF1304** | 정확성 (채점 정규화 · 동시성 · 무결성) | • **채점·데이터**: `AnswerGrader` 수식/분수/동의어 정규화, `clean_math_problems.sql` 7차 정제(`v2.5`, 1,918문항 확장 회귀 검증 0건)<br>• **동시성·무결성**: 챌린지 진행 원장 `UNIQUE(participant_id, unit_key)` + `INSERT IGNORE` + 행 잠금 순서 통일(병렬 20건 교착 0건), AI 쿼터 `FOR UPDATE` 선차감·실패 환불, 토스 결제 `SELECT ... FOR UPDATE` + 금액 검증 + `Idempotency-Key` |

---

## 📂 레포지토리 구조

```text
resolve/
 ├── ai-server/                 # Python FastAPI AI 서버 (v0.2.3 · 3중 폴백 · RAG 튜터 · Vision 채점 · 주간 리포트)
 ├── backend/                   # Spring Boot + MyBatis REST API 서버 (Gradle · JUnit 5 단위/통합 테스트)
 ├── frontend/                  # Vue 3 Mobile-First 프론트엔드 웹 애플리케이션 (학습·아케이드·챌린지·커뮤니티·결제·관리자)
 ├── data_pipeline/
 │    ├── build_math_dataset.ipynb      # 원클릭 통합 전처리 노트북 (1~2차 수집·정제·TF-IDF 재매핑)
 │    ├── jsontocsv1.ipynb              # 초기 1차 전처리 실험 이력 보존본
 │    ├── fix_data_bugs.py              # 2차 전수 무결성 보정 스크립트
 │    ├── load_csv_to_mysql.py          # MySQL 8.4 3NF 기준 CSV 일괄 적재 스크립트
 │    ├── sql/
 │    │    └── clean_math_problems.sql  # 3~7차 SQL 일괄 정제 스크립트 (v2.5, 최종 1,918문항 · 0건 회귀 검증)
 │    └── output_csv/                   # 정제 마스터 CSV 3종 (개념 1,631 · 엣지 3,446 · 문제 1,976)
 └── docs/
      ├── requirements_spec.md          # 요구사항 정의서 (v1.3)
      ├── usecase_diagram.md            # Use-Case Diagram & 유스케이스 명세서 (v1.2)
      ├── wbs_gantt.md                  # WBS & Gantt Chart (v1.4)
      ├── screen_design.md              # 화면 설계서 (v1.4)
      ├── db_design_guide.md            # ERD(26개 테이블), 테이블 명세, 로컬 DB 세팅 가이드 (v2.7)
      ├── api_spec.md                   # 전체 REST API 명세서 (v1.13 · F1318~F1336 반영)
      ├── ai_utilization_guide.md       # AI 활용 · 3중 폴백 & 프롬프트 엔지니어링 가이드 (v1.4)
      ├── data_pipeline_guide.md        # 데이터 파이프라인 · 정제 히스토리 & 아키텍처 가이드 (v2.5)
      ├── qa_e2e_report.md              # 통합 검증 & E2E 테스트 리포트 (v1.3)
      ├── challenge_design.md           # 학습 습관 챌린지 상세 설계서 (진행 원장 · 등급 · 연속 기록 · §15 피드백)
      ├── design/community_image.md     # 커뮤니티 글 · 댓글 이미지 첨부 설계서
      ├── migrations/                   # 운영 DB 점진 반영 SQL (001_member_social_login ~ 012_site_notice_banned_word)
      ├── demo_seed.sql                 # 최종 발표·라이브 시연용 상태 세팅 SQL (@demo_member_id 변수 지정)
      ├── generate_presentation.py      # 최종 발표 자료(PPTX) 자동 생성 스크립트
      ├── ReSolve_Final_Presentation.pptx # 최종 발표 자료 (PPTX)
      └── schema.sql                    # MySQL 8.4 DDL (001~012 전체 반영 · 총 26개 테이블)
```

---

## 👥 팀원 및 역할 분담

| 팀원       | 담당 영역                                                                                                                                                                                                                                                                                                                                                                                                                                                       |
| :--------- | :-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **최경환** | 데이터 수집·7차 정제(`v2.5`) 파이프라인 & 지식 그래프 구축 · DB 설계 · FastAPI AI 서버(3중 폴백/`gpt-5.4-mini` RAG 튜터/`gemini-3.5-flash` Vision 채점/주간 리포트) · 문제은행/3분 진단/개념 트레일/수학 사고력 아케이드 5종/학습 기록/웹 손글씨 연습장/오답 클리닉(시험지 PDF)/인터랙티브 지식 그래프 & 개념 영상/입체 대시보드(잔디·45종 뱃지)/토스페이먼츠 결제·PRO 멤버십·공식 챌린지 AI 크레딧 보상/카카오톡 상담 연동                                     |
| **김영효** | 회원·JWT 인증(아이디/이메일 인증/비밀번호 찾기/Google OAuth/탈퇴 비밀번호 본인 확인·복구)·마이페이지 3탭 개편(프로필·내 활동·계정)·팔로우(회원 검색·맞팔로우·댓글 팔로우·팔로잉 피드) · 수학 질문방 커뮤니티(게시글/댓글·좋아요/인기순·LaTeX 수식 툴바/분할 미리보기·이미지 업로드/정리 배치·신고/금칙어) · 학습 습관 챌린지(5종 목표·진행 원장·등급·연속 풀기·출석 달력·추천 템플릿·학습 직행·완주 공유·공통 토스트) · 통합 관리자 콘솔(`F1318~F1336`: 회원 정지·신고·문제오류·공지 배너·금칙어·AI 호출 모니터링·활동 로그, `010~012`) · AWS EC2·Docker·GitLab 자동 배포 · 공통 인프라(`http.js`, `MathContent`, `AppPagination`, 레이아웃) |

---

## 🚀 로컬 실행 가이드

### 1. 데이터베이스 구축 (MySQL 8.4)

1. MySQL Workbench에서 `docs/schema.sql` 전체 실행 (`resolve_db` 및 `001 ~ 012` 통합 반영 **총 26개 테이블** 일괄 생성)
2. 마스터 CSV 3종 일괄 적재:
   ```bash
   pip install pandas pymysql cryptography
   cd data_pipeline
   python load_csv_to_mysql.py
   ```
3. SQL 일괄 정제 및 추가 마이그레이션 실행:
   - `data_pipeline/sql/clean_math_problems.sql` 전체 실행 _(최종 검증 `v2.5`: 개념 1,631 / 엣지 3,446 / 문제 1,918 · 회귀 검증 0건)_
   - 기존 DB 업데이트 시 미적용 마이그레이션만 `004_admin.sql` ~ `012_site_notice_banned_word.sql` 순서대로 실행 (`004`·`010`은 1회만 실행, 나머지는 멱등 SQL · 통합 `schema.sql`로 신규 구축 시 생략 가능)

### 2. AI 서버 실행 (FastAPI · `http://localhost:8000`)

예시 파일을 복사해 `ai-server/.env`를 만든 뒤 DB 접속 정보 및 `GMS_API_KEY`(기본 텍스트 모델 `gpt-5.4-mini`, 선택 폴백: `GEMINI_GATEWAY_KEY`, `GEMINI_API_KEY`)를 설정합니다.

```bash
cp ai-server/.env.example ai-server/.env
cd ai-server
pip install -r requirements.txt
python -m uvicorn app.main:app --reload --port 8000
```

### 3. 백엔드 실행 (Spring Boot · `http://localhost:8080`)

예시 파일을 복사해 `backend/src/main/resources/application-secret.yml`(Git 제외)을 만든 뒤 필수(`spring.datasource.username`, `spring.datasource.password`, `jwt.secret` 32바이트 이상), 이메일 가입·비밀번호 찾기용(`spring.mail.*`), 선택(`app.google.client-id`, `app.toss.secret-key`) 값을 입력합니다. _(Gradle Toolchain은 **JDK 21**을 요구합니다.)_

```bash
cp backend/src/main/resources/application-secret.yml.example backend/src/main/resources/application-secret.yml
cd backend
./gradlew bootRun
```

### 4. 프론트엔드 실행 (Vue 3 · `http://localhost:5173`)

_(Node.js 22.18 이상 22.x 또는 24.12 이상 권장 — `frontend/package.json` `engines` 기준)_

```bash
cd frontend
npm install
npm run dev
```

### 5. 최종 발표 · 라이브 시연 시드 세팅 (선택)

1. 웹(`http://localhost:5173`)에서 실제 시연에 사용할 계정을 회원가입(또는 Google 로그인)합니다.
2. MySQL에서 `SELECT member_id, email, nickname FROM member;`로 생성된 계정의 `member_id`를 확인합니다.
3. `docs/demo_seed.sql` 상단의 `SET @demo_member_id = 1;`을 본인 시연 계정의 `member_id`로 변경한 뒤 전체 실행하면 AI 무료 4/5 소진 상태 및 공식 챌린지 3/4 달성 상태가 즉시 세팅됩니다.

---

## 💭 프로젝트 회고 및 느낀점

### 최경환

1. **"데이터 적재·정제의 중요성과 대학 수학 개념 연결에 대한 아쉬움"**  
   4개 이기종 데이터셋(AI Hub·KMMLU·Orca-Math·MMMLU)을 합쳐 2,010문항을 적재한 뒤 실화면과 AI 튜터로 검수하며 수열의 `a22`($a_{22}$ vs $a_2^2$), `<p>`·`x<b$` HTML 태그 오인, 대학수학 평문 ASCII 수식(`sqrt()`, `^`, `_`), 외부 데이터셋 TF-IDF 개념 오매핑 153건과 수식 증발 문항 29건 등 수학 도메인 특유의 예외를 끝까지 파고들어 7차 정제(`v2.5`)를 마쳤습니다. 고등학교 공통수학2·미적분1 교과서 편집자분께 검수 피드백을 받아 해설 퀄리티와 수학적 표현 오류가 크지 않음을 확인한 점은 큰 보람이었지만, **대학 수학 공식 개념 트리 데이터를 찾지 못해 대학 개념이 중·고등 지식 그래프처럼 완전히 이어지지 못한 점**이 가장 아쉬웠고 서비스 신뢰도의 출발점이 결국 탄탄한 데이터 적재·정제임을 깊이 깨달았습니다.
2. **"환각은 프롬프트 몇 줄이 아니라 RAG 파이프라인과 가드레일로 제어해야 한다"**  
   MySQL `WITH RECURSIVE`로 교육과정 선수 개념 트리를 결정론적으로 추출해 RAG 컨텍스트로 주입하고, 텍스트 추론(`gpt-5.4-mini`)과 손글씨 Vision(`gemini-3.5-flash`)의 역할을 분리한 뒤 독립 검산 가드레일·JSON/LaTeX 복구 파서·3중 프로바이더 자동 폴백(`GMS → 공용 Gateway → Gemini API`)과 단계별 타임아웃 예약까지 구축했습니다. 특히 QA 중 `gpt-5-mini` 지원 종료(`404`)와 공용 Gateway `503` 장애가 동시에 발생했을 때 3중 폴백으로 서비스가 무중단 동작하는 것을 직접 확인하며 실서비스 수준 AI 파이프라인의 가치를 체감했습니다.
3. **"다양한 레퍼런스 탐색과 실제 서비스 수준의 UI/프론트엔드 완성도 고민"**  
   웹 손글씨 연습장, 지식 그래프 개념 영상, A4 오답 시험지 PDF, 개념 트레일 연계 수학 아케이드 5종, 16주 잔디·45종 성취 뱃지, 토스페이먼츠 PRO/크레딧 결제까지 구현하면서, 단순히 기능이 동작하는 수준을 넘어 **다양한 실제 서비스들의 UI 구성과 레퍼런스를 폭넓게 참고하고 "어떻게 하면 프론트엔드를 더 직관적이고 완성도 높아 보이게 만들 수 있을까"를 깊게 고민하는 과정**이 사용자 몰입도와 서비스 첫인상을 크게 좌우한다는 점을 절실히 느꼈습니다.
4. **"정량적 피드백 지표의 가치와 명확한 협업 계약"**  
   `api_spec.md`, `db_design_guide.md`, 독립 마이그레이션 SQL(`004~012`)을 변경 시점마다 동기화해 4개 기술 계층을 2인이 충돌 없이 빠르게 통합할 수 있었습니다. 이번 현직 교과서 편집자 피드백에 더해, 앞으로는 **실제 사용자 피드백과 설문조사를 통해 정량적 지표(만족도·오답 극복률 등)를 확보하고 개선 근거로 녹여낸다면** 서비스의 완성도와 설득력이 한층 더 높아질 것이라는 배움을 얻었습니다.

### 김영효

1. **"설계 문서와 예외 케이스 선정의 힘이 구현 속도와 품질을 결정한다"**  
   회원 인증(이메일 인증·Google OAuth·탈퇴 계정 복구·정지 계정 즉시 차단), 학습 습관 챌린지, 커뮤니티 고도화(좋아요·수식 툴바·이미지 첨부), 마이페이지 3탭 개편 및 통합 관리자 콘솔(`010~012`)을 구현하면서, 코드를 먼저 치기보다 상태 전이표·잠금 순서·예외 규칙을 `challenge_design.md`, `community_image.md`, `api_spec.md`에 먼저 정리한 것이 큰 도움이 되었습니다. 덕분에 5종 목표 유형(`STREAK_SOLVE` 포함)과 브론즈~마스터 등급을 확장할 때도 기존 구조를 깨지 않고 `GoalRule` 전략 패턴으로 깔끔하게 리팩터링할 수 있었습니다.
2. **"동시성과 데이터 무결성은 테스트와 DB 제약으로 증명해야 한다"**  
   챌린지 진행도 자동 반영에서 중복 제출·정원 초과·삭제 경합 같은 동시성 문제를 진행 원장(`challenge_progress_log` 유니크 키)과 일관된 행 잠금 순서(`challenge → participant → ledger → tier_log`)로 해결하고, 대규모 백엔드 단위 테스트와 실제 HTTP 동시성 검증까지 통과시키며 견고한 백엔드 설계의 중요성을 체감했습니다.
3. **"확장 가능한 인터페이스 설계로 팀원 도메인과 자연스럽게 연결된 협업 경험"**  
   `ChallengeRewardPolicy` 확장 지점과 공통 토스트(`AppToast`)를 미리 열어둔 덕분에, 경환 님이 구현한 결제/멤버십 도메인의 공식 챌린지 AI 크레딧 보상이 기존 챌린지 코드를 건드리지 않고 `@Primary` 구현체만으로 매끄럽게 결합되는 좋은 아키텍처 협업 경험을 할 수 있었습니다.

---

## 📚 상세 문서

- [요구사항 정의서 (`docs/requirements_spec.md`)](docs/requirements_spec.md)
- [Use-Case Diagram & 명세서 (`docs/usecase_diagram.md`)](docs/usecase_diagram.md)
- [WBS & Gantt Chart (`docs/wbs_gantt.md`)](docs/wbs_gantt.md)
- [화면 설계서 (`docs/screen_design.md`)](docs/screen_design.md)
- [DB 설계 명세서 & 로컬 세팅 가이드 (`docs/db_design_guide.md`)](docs/db_design_guide.md)
- [전체 REST API 명세서 (`docs/api_spec.md`)](docs/api_spec.md)
- [AI 활용 · 3중 폴백 & 프롬프트 가이드 (`docs/ai_utilization_guide.md`)](docs/ai_utilization_guide.md)
- [데이터 파이프라인 · 정제 히스토리 가이드 (`docs/data_pipeline_guide.md`)](docs/data_pipeline_guide.md)
- [통합 검증 & E2E 테스트 리포트 (`docs/qa_e2e_report.md`)](docs/qa_e2e_report.md)
- [학습 습관 챌린지 상세 설계서 (`docs/challenge_design.md`)](docs/challenge_design.md)
- [커뮤니티 글 · 댓글 이미지 첨부 설계서 (`docs/design/community_image.md`)](docs/design/community_image.md)
- [MySQL 8.4 DDL (`docs/schema.sql`)](docs/schema.sql)
- [최종 발표 자료 (`docs/ReSolve_Final_Presentation.pptx`)](docs/ReSolve_Final_Presentation.pptx)
- [발표 자료 생성 스크립트 (`docs/generate_presentation.py`)](docs/generate_presentation.py)
- [최종 발표 · 라이브 시연 시드 SQL (`docs/demo_seed.sql`)](docs/demo_seed.sql)