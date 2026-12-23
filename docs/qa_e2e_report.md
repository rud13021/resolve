# ✅ Re:Solve 통합 검증 & E2E 테스트 리포트 (`v1.4`)

> **문서 목적**: 백엔드(`Spring Boot + MyBatis`), 프론트엔드(`Vue 3`), AI 서버(`FastAPI v0.2.3`), DB(`MySQL 8.4`) 전 구간의 핵심 사용자 흐름·에러 처리·동시성·보상 정책·커뮤니티 고도화·통합 관리자 콘솔(`010~012`)·코드 리뷰 핵심 개선 17건에 대한 통합 검증 결과와 런타임 재현 근거를 기록합니다.  
> **검증 기준일**: `2026-12-23`  
> **관련 테스트 코드**: `backend/src/test/java/com/ssafy/resolve/domain/study/service/StudyAndProblemReviewTest.java`, `domain/auth/service/PasswordResetServiceTest.java`, `domain/payment/service/PaymentServiceTest.java`, `domain/challenge/**`, `domain/board/**`, `domain/admin/**`, `domain/ai/service/AiCallRecorderTest.java`, `ChallengeRewardFlowTest.java`, `ChallengeAiCreditRewardPolicyTest.java` (총 72개 테스트 클래스)

---

## 1. 자동화 빌드 · 단위/통합 테스트 요약

| 영역                                         | 실행 명령                                                            | 검증 범위                                                                                                                                                                                                                                                                                                           |      결과      |
| :------------------------------------------- | :------------------------------------------------------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | :------------: |
| **Backend (Gradle / JUnit 5)**               | `cd backend && ./gradlew test`                                       | 총 **72개 테스트 클래스**: 회원/인증/비밀번호 찾기(`PasswordResetServiceTest`)/정지 필터·탈퇴 본인 확인, 마이페이지 활동 API, 문제 풀이→일지 연결·정답 서버 차단·쌍둥이 인증·일지 날짜 잠금(`StudyAndProblemReviewTest`), AI 쿼터 선차감·환불(`PaymentServiceTest`), 커뮤니티(좋아요·이미지·금칙어), 팔로우, 챌린지(5종·원장·등급·공식 크레딧), 통합 관리자(`010~012`, `AiCallRecorderTest`), MyBatis XML 로딩 |    **PASS**    |
| **Frontend (Vite Production Build)**         | `cd frontend && npm run build`                                       | Vue 3 전 라우트(진단·트레일·문제풀이·오답 클리닉·대시보드·마이페이지 3탭·비밀번호 찾기·챌린지·수학 아케이드 5종·커뮤니티 수식/이미지/좋아요·결제·관리자 콘솔) 번들링 및 코드 리뷰 프론트 개선(비동기 경합 방지·결제 504 재확인·토큰 복구·서버 가격 모달) 검증                                                      |    **PASS**    |
| **Database (SQL 정제 `v2.5` · 현직자 검수)** | `data_pipeline/sql/clean_math_problems.sql` 검증 쿼리                | 보기 파손·미분리(`#465`/`#104`), 본문/보기 `$` 짝 불일치, `sqrt(` 잔여, 수식 밖 `\%`, 미이스케이프 `#`, `cm(cm)`, 원문자 함수(`#609`), `KMMLU` 결손 조건, 소수점 OCR 공백, HTML `<` 태그 오인 전수 검사 + 개념 오매핑 153건 재매핑 · 불량 29건 제거 (최종 **1,918문항**, 현직 고교 공통수학2·미적분1 교과서 편집자 검수 양호) | **0건 (PASS)** |
| **신규 DB 클린 구축 검증 (`001~012`)**       | `docs/schema.sql` → `load_csv_to_mysql.py` → `clean_math_problems.sql` | 총 **26개 테이블** `DROP`/`CREATE` FK 참조 순서 무결성 확인, `math_concepts`(1,631)·`math_concept_edges`(3,446)·`math_problems`(1,976→1,918) 적재 및 마이그레이션(`004`·`010` 1회 적용, `005~009`·`011~012` 멱등 재실행) 확인                                                                                         |    **PASS**    |
| **챌린지 동시성 · HTTP 검증**                | 병렬 `curl` + `MySQL` 원장 확인 (`challenge_design.md` §13 C7 · §15) | 동일 문제 20건 동시 제출(+1 보장), 서로 다른 문제 20건(+20), 정원 1자리 10명 동시 참여(1명 성공/9명 409), 삭제↔제출·취소↔제출 경합(교착 0건), HTTP 58/58 및 §15 화면 시나리오 검증                                                                                                                                  |    **PASS**    |
| **AI Server 문법 · 배포 CI 헬스체크**        | `python -m py_compile ...` · GitLab CI (`deploy` 브랜치)             | `ai-server`(`main.py`, `db.py`, `llm_client.py`) 컴파일 검증, AWS EC2 `deploy` 자동 배포 후 `https://re-solve.duckdns.org/api/site-notice` 및 `/` `HTTP 200` 헬스체크 통과                                                                                                                                          |    **PASS**    |

---

## 2. 챌린지 · 학습 제출 · 등급 승급 · AI 크레딧 보상 E2E 검증

|     ID     | 시나리오 & 연동 구간                                                                                                                                                                              | 기대 결과                                                                                                                                              | 실제 검증 결과 | 근거                                                                                                           |
| :--------: | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | :----------------------------------------------------------------------------------------------------------------------------------------------------- | :------------: | :------------------------------------------------------------------------------------------------------------- |
| **E2E-01** | **문제 제출 → 학습 일지 연결 · 챌린지 반영 · 등급 토스트**<br>`ProblemSolveView` → `POST /api/study-logs/submit` → `StudyLogService` → `ChallengeProgressService`                                 | 오늘 일반 학습 일지에 풀이 저장, 오답 시 오답노트 자동 등록, 진행 중인 대상 챌린지 카운트 +1 및 등급 최초 도달 시 축하 토스트 출력, 상세 달력·랭킹 갱신 |    **PASS**    | 실화면 검증(`#236` 제출) + `StudyAndProblemReviewTest`                                                         |
| **E2E-02** | **동일 문제 중복 제출 방어**<br>`ChallengeProgressMapper.insertProgressIgnore` (`uk_progress_unit`)                                                                                               | 이미 반영된 `P:{problemId}` 재제출 시 영향 행 0 → 진행도·등급·크레딧 증가 없음                                                                         |    **PASS**    | `ChallengeRewardFlowTest` + DB 원장 유니크 제약 검증                                                           |
| **E2E-03** | **오답 클리닉 쌍둥이 극복 → `WRONG_RESOLVE` 반영**<br>`WrongNoteDetailView` → `POST /api/wrong-notes/{detailId}/verify` → `WrongNoteService` → `ChallengeProgressService`                         | 원문제 ID 제출 차단, 오답 시 정답·해설 비공개, 정답 시 원 오답 `is_resolved = 1` 전환(최초 1회만) 및 `WRONG_RESOLVE` 챌린지 +1 / 공식 챌린지 크레딧 적립 |    **PASS**    | `StudyAndProblemReviewTest` + `ChallengeRewardFlowTest`                                                        |
| **E2E-04** | **3분 개념 진단 5문항 일괄 제출 → 합산 반영**<br>`DiagnosticView` → `POST /api/study-logs/diagnostic-submit` → `ChallengeProgressService`                                                         | 5문항 결과를 챌린지별로 합산해 1회 토스트 출력, 공식 챌린지 `GOLD`/완주 달성 시 실제 증가분 축하 토스트 출력                                           |    **PASS**    | `DiagnosticView` + `ChallengeRewardFlowTest`                                                                   |
| **E2E-05** | **공식 챌린지(`is_official=1`) AI 크레딧 자동 적립**<br>`ChallengeProgressService` → `ChallengeAiCreditRewardPolicy(@Primary)` → `PaymentService.grantAiCredits` → `member_membership.ai_credits` | `GOLD`(75%) 도달 시 `+1 크레딧`, 완주(`COMPLETED`, 100%) 시 `+2 크레딧` 적립(총 `+3`), 헤더/요금제 크레딧 실시간 동기화 및 `celebrate` 토스트 출력     |    **PASS**    | `ChallengeRewardFlowTest` · `ChallengeAiCreditRewardPolicyTest`                                                |
| **E2E-06** | **일반 유저 개설 챌린지 어뷰징 차단**<br>`ChallengeAiCreditRewardPolicy` (`!official` 분기)                                                                                                       | 유저가 연 1~4문제 챌린지에서 `GOLD`·`완주` 도달 시 등급·성취 뱃지는 정상 반영하되 AI 크레딧은 **0회(미지급)** 유지                                     |    **PASS**    | `ChallengeRewardFlowTest` · `ChallengeAiCreditRewardPolicyTest`                                                |

---

## 3. 챌린지 · 커뮤니티 · 관리자 UI · API · 에러 처리 통합 검증

|     ID     | 검증 항목                                 | 연동 구간                                                                                       | 기대 결과                                                                                                                                                                                                                                        |   결과   |
| :--------: | :---------------------------------------- | :---------------------------------------------------------------------------------------------- | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | :------: |
| **ERR-01** | 목록 · 상세 · 개설 정상 렌더링            | `ChallengeListView` / `DetailView` / `FormView` ↔ `ChallengeController` ↔ `ChallengeMapper.xml` | 상태 탭(`진행 중`/`시작 전`/`끝난`/`내 챌린지`), 영역·5종 유형 필터, 공식 상단 고정, 추천 템플릿 칩 6종, `ChallengeBanner` 미리보기·기본 배너, 바로 학습하러 가기 CTA, 완주 인증글 공유 정상                                                     | **PASS** |
| **ERR-02** | 비로그인 접근 제어                        | Vue Router 가드(`requiresAuth`) · `SecurityConfig`                                              | `/challenges/new` 진입 시 `/login?redirect=/challenges/new&reason=required` 리다이렉트, 미인증 쓰기 API `401` 반환, 일시 `5xx`/네트워크 오류 시 토큰 유지 및 회원 정보 자동 복구                                                                 | **PASS** |
| **ERR-03** | 개설 입력 400 필드 검증                   | `ChallengeService.toValidChallenge` ↔ `ChallengeFormView`                                       | 제목 2자 미만, 종료일 < 시작일, 목표 범위 초과, 잘못된 `imageUrl`(`http(s)://` 외) 입력 시 `400` + `data.field`별 오류 메시지 표시                                                                                                               | **PASS** |
| **ERR-04** | 기여 이력 챌린지 삭제 제한                | `DELETE /api/challenges/{id}` (`CHALLENGE_HAS_CONTRIBUTIONS`)                                   | 개설자 외 참여자 기여(`current_count > 0`) 존재 시 `409` + `data.code = "CHALLENGE_HAS_CONTRIBUTIONS"` 반환 및 삭제 차단                                                                                                                         | **PASS** |
| **ERR-05** | 참여 취소 → 재참여 · 멱등 재동기화        | `DELETE /leave`, `POST /join`, `PATCH /progress`                                                | 취소 시 `DROPPED` 및 진행도 보존, 재참여 시 `counting_since` 갱신(취소 기간 제외), `PATCH /progress` 본문 무시·멱등 재계산                                                                                                                       | **PASS** |
| **COM-01** | 커뮤니티 좋아요 · 수식 툴바 · 이미지 첨부 | `BoardLikeController`, `CommunityImageController`, `MathToolbar`, `BoardFormView`               | 게시글 좋아요 토글/동시성(`uk_board_like`)·인기순 정렬·좋아요한 글(`/mypage/likes`), 수식 툴바 삽입(IME 조합 포함)·실시간 분할 미리보기, 글(10장)·댓글(2장) 이미지 업로드(`![사진 N]` 토큰·EXIF 보정·리사이즈·숨김 글 `404` 차단·정리 배치) 정상 | **PASS** |
| **ADM-01** | 통합 관리자 콘솔 · 신고 · 금칙어 · 모니터링 | `Admin*Controller` (`F1318~F1336`), `ReportController`, `SiteNoticeController`, `AiCallRecorder` | 비관리자 `/api/admin/**` `403`, 금칙어 포함 글/댓글 `400 BANNED_WORD_INCLUDED`, 신고 5건 자동 숨김·일괄 처리, 문제 비활성 시 출제 제외, 모든 변경 시 `admin_action_log` 동일 트랜잭션 적재, `ai_call_log` 성공/실패·지연시간 집계 정상 | **PASS** |

---

## 4. 수학 아케이드 5종 · 결제 · AI 3중 폴백 회귀 검증

|     ID     | 기능 영역                                         | 검증 시나리오                                                                                                 | 기대 결과                                                                                                                                                          |   결과   |
| :--------: | :------------------------------------------------ | :------------------------------------------------------------------------------------------------------------ | :----------------------------------------------------------------------------------------------------------------------------------------------------------------- | :------: |
| **ARC-01** | **수학 사고력 아케이드 5종**                      | `/arcade` 5종 탭(수식 워들 · 그래프 저격수 · 도형 변환 랩 · 통계 밸런스 · 60초 스프린트) 플레이 및 새로고침   | 회원별 `localStorage` 기록 보존, 스프린트 신기록 축하 토스트, 대시보드 45종 성취 뱃지(`아케이드` 3종) 해금 연동                                                    | **PASS** |
| **ARC-02** | **트레일 ↔ 아케이드 양방향 연결**                 | `TrailDetailView` `🎮 이 영역 워밍업 게임 →` 클릭 ↔ `ArcadeView` 하단 `트레일 가기 →` 클릭                    | `기하→geo`, `확률과 통계→stats`, `함수/미적분/수열→graph`, `대학수학→sprint`, `대수/연산→mathle` 자동 매핑 이동                                                    | **PASS** |
| **ARC-03** | **아케이드 고도화 & 연타 어뷰징 차단**            | 도형 변환 랩 4종 도형·`y=x` 대칭/회전·Par 판정 & 스프린트 대학수학(32 OX+5종 계산)·무작위 연타 테스트         | 스테이지별 도형·난이도 정상 상승, 스프린트 오답 감점(`-8/-15점`) 및 `0.85초` 잠금으로 무작위 연타 시 점수 상승 불가                                                | **PASS** |
| **PAY-01** | **토스페이먼츠 테스트 결제·취소·안전성**          | `PricingView` → 토스 SDK v2 결제창 → `/payments/success` 승인(`approveNo: 00000000`) → 영수증 조회 → 취소     | 금액 불일치 `FAILED` 보존(`noRollbackFor`)·`FOR UPDATE`·`Idempotency-Key` 승인(타임아웃 60/65초, `504` 시 결과 재확인 UI), `✦ PRO` 배지 점등 및 영수증 열람 정상 | **PASS** |
| **AI-01**  | **AI 3중 자동 폴백 & 쿼터 선차감 (`v0.2.3`)**     | 1순위 GMS → 2순위 공용 `gemini-gateway` → 3순위 개인 Gemini API + 단계별 15초 예약(전체 55초) + LaTeX 파서    | GMS 장애/지연 시 2·3순위로 무중단 전환, `FOR UPDATE` 선차감 후 Vision JSON 파싱 실패(`502`) 등 예외 시 선차감 쿼터 자동 환불                                       | **PASS** |
| **AI-02**  | **실전 모델 Deprecated · Gateway 동시 장애 복구** | `gpt-5-mini` `404` + 공용 Gateway `503` 동시 발생 시 주간 리포트 호출 → `gpt-5.4-mini` 교체 후 AI 튜터 재호출 | 동시 장애 상황에서 3순위 개인 Gemini API로 `200 OK` 무중단 응답 확인, `gpt-5.4-mini` 교체 후 1순위 `gms/gpt-5.4-mini` `200 OK` 정상 복구                           | **PASS** |

---

## 5. 핵심 화면 · 흐름별 런타임 실행 로그 & 결과표

정적 코드 점검 외에 실제 실행 환경(`Frontend :5173` / 운영 `https://re-solve.duckdns.org` → `Backend :8080` → `FastAPI :8000` → `MySQL 8.4 :3306`)에서 확인한 핵심 시나리오의 요청·응답·로그 증빙 요약입니다.

### 5-1. 핵심 흐름별 런타임 실행 결과표

| 흐름 | 화면 진입 경로 | 호출 API (순서) | 실제 응답 상태 · 핵심 관측 결과 | DB / 로그 영속화 확인 |
| :--- | :--- | :--- | :--- | :--- |
| **1. 3분 진단 → 트레일 · 아케이드** | `/diagnostic` → `/trails/:category` → `/arcade` | `GET /api/problems/diagnostic` → `POST /api/study-logs/diagnostic-submit` → `GET /api/trails/detail?category=` | `200 OK` · 5문항 일괄 채점, 최취약 영역(`weakestCategory`) 산출 및 대응 트레일·워밍업 아케이드 자동 연결 | `study_log`(진단 세션 분리) · `study_log_detail` 5행 적재 |
| **2. 문제 풀이 → 지식 그래프 · AI RAG 튜터** | `/problems/:id` (탭 1·2) | `POST /api/study-logs/submit` → `GET /api/problems/:id/concepts` → `POST /api/ai/tutor` | `200 OK` · 오답 자동 등록 + `challengeUpdates` 반환, `depth 0~3` 선수 개념 그래프 렌더링, `usedModel: "gms/gpt-5.4-mini"` LaTeX 해설 응답 | `ai_coaching_log` (`RAG_TUTOR`) + `ai_call_log` (`success=1`, `latency_ms`) + `member_membership.daily_free_used +1` |
| **3. 웹 손글씨 연습장 → Vision 과정 채점** | `/problems/:id` (탭 3) | `POST /api/ai/vision-grade` (`multipart/form-data`, 격자 제거 순백 PNG) | `200 OK` · `usedModel: "gms/gemini-3.5-flash"`, `ocrExtractedText` 원문 추출, `partialScore`(0~100)·`errorStep` JSON 파싱 및 LaTeX 복구 정상 | `ai_coaching_log` (`VISION_GRADING`, `partial_score`) + `ai_call_log` 적재 |
| **4. 무료 쿼터 소진(`402`) → 토스 결제 승인** | `/problems/:id` → `UpgradeModal` → `/pricing` → `/payments/success` | `POST /api/ai/tutor` (`402`) → `POST /api/payments/prepare` → `POST /api/payments/confirm` | `402 AI_QUOTA_EXCEEDED` 모달(서버 가격 조회) 팝업 → 토스 SDK v2 결제 후 `200 OK` (`approveNo: 00000000`, `status: "DONE"`), 헤더 `✦ PRO` 즉시 점등 | `payment_order` (`DONE`, `receipt_url`) + `member_membership` (`plan_type='PRO'`, `pro_expires_at`) 갱신 |
| **5. 공식 챌린지 완주 → 크레딧 자동 적립** | `/challenges/:id` → `/problems` → 제출 | `POST /api/study-logs/submit` | `200 OK` · `challengeUpdates[].newlyCompleted = true`, 보라색 축하 토스트 및 영구 크레딧 `+1(GOLD)` / `+2(완주)` 즉시 반영 | `challenge_progress_log` · `challenge_tier_log` + `member_membership.ai_credits` 동일 트랜잭션 적립 |
| **6. AI 3중 폴백 & 실패 시 쿼터 환불** | `/dashboard?tab=report` · `/admin/ai` | `POST /api/ai/reports/weekly` → `GET /api/admin/stats/ai` · `/api/admin/ai/failures` | 1순위 `404` + 2순위 `503` 동시 장애 시 3순위 `gemini/gemini-flash-latest`로 `200 OK` 무중단 응답; 전체 프로바이더 실패(`502`) 시 선차감 쿼터 자동 환불 | `ai_weekly_report` (`UPSERT`) + `ai_call_log` (`used_model`, `success=0/1`, `error_message`) 기록 |

### 5-2. 주요 런타임 실행 로그 발췌

```text
[Case A] AI 3중 자동 폴백 실전 장애 복구 로그 (ai-server v0.2.3 · 2026-12-20 QA 실측)
  1) 1순위 SSAFY GMS (gpt-5-mini)       -> HTTP 404 model_not_found (Deprecated)  [자동 폴백 트리거]
  2) 2순위 공용 Gemini Gateway          -> HTTP 503 Service Unavailable           [자동 폴백 트리거]
  3) 3순위 개인 Gemini API              -> HTTP 200 OK (used_model: "gemini/gemini-flash-latest")
  4) 1순위 모델 gpt-5.4-mini 승격 후    -> HTTP 200 OK (used_model: "gms/gpt-5.4-mini")

[Case B] AI 일일 무료 5회 소진(402) → 토스 결제 승인 → 쿼터 무제한 통과 로그
  POST /api/ai/tutor (daily_free_used=5, ai_credits=0, plan_type=FREE)
  -> HTTP 402 Payment Required
     { "success": false, "data": { "code": "AI_QUOTA_EXCEEDED" }, "message": "오늘의 무료 AI 사용 횟수(5회)와 보유 크레딧을 모두 사용했습니다..." }
  POST /api/payments/confirm { "paymentKey": "...", "orderId": "RS-20261223...", "amount": 5900 }
  -> HTTP 200 OK (FOR UPDATE 행 락 · 서버 금액 검증 · Idempotency-Key 적용, status="DONE", planType="PRO")
  POST /api/ai/tutor (재요청)
  -> HTTP 200 OK (PRO 무제한 통과, ai_coaching_log + ai_call_log 기록)

[Case C] 문제 제출 → 공식 챌린지 등급/완주 → AI 크레딧 보상 로그
  POST /api/study-logs/submit { "problemId": 236, "submittedAnswer": "②", "solvedSeconds": 42 }
  -> HTTP 200 OK
     challengeUpdates: [
       { "challengeId": 2, "title": "12월 공식 100문제 챌린지", "currentCount": 1, "targetCount": 100, "newlyCompleted": false, "newTier": null },
       { "challengeId": 8, "title": "4문제 풀기", "currentCount": 1, "targetCount": 4, "newlyCompleted": false, "newTier": "BRONZE" }
     ]
```

---

## 6. 로컬 DB 증빙 확인용 SQL 및 검증 결과

실제 MySQL 8.4(`resolve_db`)에서 마스터 정제 결과, 챌린지 원장·등급, AI 실사용/실패/쿼터 로그, 관리자 감사 로그를 확인하는 검증 쿼리입니다.

```sql
-- 1) 마스터 데이터 최종 건수 & v2.5 0건 회귀 검증 확인
--    검증 결과 (2026-12-21 클린 DB): math_concepts 1,631 / math_concept_edges 3,446 / math_problems 1,918 (회귀 검증 0 rows)
SELECT 'math_concepts' AS tbl, COUNT(*) AS cnt FROM math_concepts
UNION ALL SELECT 'math_concept_edges', COUNT(*) FROM math_concept_edges
UNION ALL SELECT 'math_problems', COUNT(*) FROM math_problems;

-- 2) 최근 챌린지 진행 원장 & 등급 도달 로그 확인
SELECT cp.participant_id, c.title, c.is_official, cp.current_count, cp.status,
       GROUP_CONCAT(DISTINCT ctl.tier ORDER BY ctl.tier_log_id) AS reached_tiers
FROM challenge_participant cp
JOIN challenge c ON c.challenge_id = cp.challenge_id
LEFT JOIN challenge_tier_log ctl ON ctl.participant_id = cp.participant_id
GROUP BY cp.participant_id, c.title, c.is_official, cp.current_count, cp.status
ORDER BY cp.participant_id DESC
LIMIT 10;

-- 3) 회원 멤버십 · 일일 무료 쿼터 · 영구 AI 크레딧(공식 챌린지 보상 포함) 확인
SELECT member_id, plan_type, pro_expires_at, ai_credits, daily_free_used, daily_usage_date
FROM member_membership
ORDER BY member_id ASC;

-- 4) AI 실사용(ai_coaching_log) & 호출 성공/실패/폴백 모델·지연시간(ai_call_log) 로그 확인
SELECT call_type, used_model, success, COUNT(*) AS calls, ROUND(AVG(latency_ms)) AS avg_ms
FROM ai_call_log
GROUP BY call_type, used_model, success
ORDER BY call_type, success DESC;

-- 5) 관리자 활동 감사 로그(admin_action_log) & 시스템 테이블(26개) 존재 확인
SELECT COUNT(*) AS table_count
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = 'resolve_db';  -- 기대 결과: 26
```