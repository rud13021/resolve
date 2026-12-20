# ✅ Re:Solve 통합 검증 & E2E 테스트 리포트 (`v1.1`)

> **문서 목적**: 백엔드(`Spring Boot + MyBatis`), 프론트엔드(`Vue 3`), AI 서버(`FastAPI v0.2.3`), DB(`MySQL 8.4`) 전 구간의 핵심 사용자 흐름·에러 처리·동시성·보상 정책·커뮤니티 고도화에 대한 통합 검증 결과와 재현 근거를 기록합니다.  
> **검증 기준일**: `2026-12-20`  
> **관련 테스트 코드**: `backend/src/test/java/com/ssafy/resolve/domain/challenge/**`, `domain/board/**`, `domain/payment/service/ChallengeRewardFlowTest.java`, `ChallengeAiCreditRewardPolicyTest.java`

---

## 1. 자동화 빌드 · 단위/통합 테스트 요약

| 영역                                         | 실행 명령                                                            | 검증 범위                                                                                                                                                                                                                                                                                     |      결과      |
| :------------------------------------------- | :------------------------------------------------------------------- | :-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | :------------: |
| **Backend (Gradle / JUnit 5)**               | `cd backend && ./gradlew test`                                       | 회원/인증/정지 필터, 커뮤니티(좋아요·이미지 업로드/동기화/정리 배치·숨김 접근 제어), 팔로우/회원 검색, 챌린지(규칙·진행 원장·등급·연속 풀기·추천 템플릿 개설·훅), 공식 챌린지 AI 크레딧 보상 연쇄 흐름(`ChallengeRewardFlowTest`, `ChallengeAiCreditRewardPolicyTest`), MyBatis XML 전체 로딩 |    **PASS**    |
| **Frontend (Vite Production Build)**         | `cd frontend && npm run build`                                       | Vue 3 전 라우트(진단·트레일·문제풀이·오답 클리닉·대시보드·챌린지·수학 아케이드 5종·커뮤니티 수식/이미지/좋아요·결제·관리자) 번들링 및 수식 템플릿/이미지 토큰 스크립트 검증                                                                                                                   |    **PASS**    |
| **Database (SQL 정제 `v2.4` 0건 회귀 검증)** | `data_pipeline/sql/clean_math_problems.sql` 검증 쿼리                | 보기 파손, 본문/보기 `$` 짝 불일치(`question_odd_dollar`), 평문 `sqrt(` 잔여(`raw_sqrt`), HTML 잔여 태그, 소수점 OCR 공백, HTML `<` 태그 오인 위험 전수 검사                                                                                                                                  | **0건 (PASS)** |
| **챌린지 동시성 · HTTP 검증**                | 병렬 `curl` + `MySQL` 원장 확인 (`challenge_design.md` §13 C7 · §15) | 동일 문제 20건 동시 제출(+1 보장), 서로 다른 문제 20건(+20), 정원 1자리 10명 동시 참여(1명 성공/9명 409), 삭제↔제출·취소↔제출 경합(교착 0건), HTTP 58/58 및 §15 화면 시나리오 검증                                                                                                            |    **PASS**    |

---

## 2. 챌린지 · 학습 제출 · 등급 승급 · AI 크레딧 보상 E2E 검증

|     ID     | 시나리오 & 연동 구간                                                                                                                                                                              | 기대 결과                                                                                                                                              | 실제 검증 결과 | 근거                                                                                                           |
| :--------: | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | :----------------------------------------------------------------------------------------------------------------------------------------------------- | :------------: | :------------------------------------------------------------------------------------------------------------- |
| **E2E-01** | **문제 제출 → 챌린지 반영 · 등급 토스트**<br>`ProblemSolveView` → `POST /api/study-logs/submit` → `StudyLogService` → `ChallengeProgressService` → `ChallengeProgressMapper.xml`                  | 진행 중인 대상 챌린지 카운트 +1, 등급(`BRONZE` 등) 최초 도달 시 보라색 축하 토스트 및 일반 반영 토스트 동시 출력, 상세 달력·등급 사다리·랭킹 즉시 갱신 |    **PASS**    | 실화면 검증(`#236` 제출 → `'4문제 풀기' 브론즈 달성` + `'12월 공식 100문제' 1/100` 토스트 및 달력 파란불 확인) |
| **E2E-02** | **동일 문제 중복 제출 방어**<br>`ChallengeProgressMapper.insertProgressIgnore` (`uk_progress_unit`)                                                                                               | 이미 반영된 `P:{problemId}` 재제출 시 영향 행 0 → 진행도·등급·크레딧 증가 없음                                                                         |    **PASS**    | `ChallengeRewardFlowTest` + DB 원장 유니크 제약 검증                                                           |
| **E2E-03** | **오답 클리닉 쌍둥이 극복 → `WRONG_RESOLVE` 반영**<br>`WrongNoteDetailView` → `POST /api/wrong-notes/{detailId}/verify` → `WrongNoteService` → `ChallengeProgressService`                         | 원 오답 `is_resolved = 1` 전환(최초 1회만), `WRONG_RESOLVE` 챌린지 +1 및 토스트 출력, 공식 챌린지 달성 시 크레딧 적립                                  |    **PASS**    | `ChallengeRewardFlowTest` + `WrongNoteDetailView` 토스트 연동                                                  |
| **E2E-04** | **3분 개념 진단 5문항 일괄 제출 → 합산 반영**<br>`DiagnosticView` → `POST /api/study-logs/diagnostic-submit` → `ChallengeProgressService`                                                         | 5문항 결과를 챌린지별로 합산해 1회 토스트 출력, 공식 챌린지 `GOLD`/완주 달성 시 실제 증가분 축하 토스트 출력                                           |    **PASS**    | `DiagnosticView` + `ChallengeRewardFlowTest`                                                                   |
| **E2E-05** | **공식 챌린지(`is_official=1`) AI 크레딧 자동 적립**<br>`ChallengeProgressService` → `ChallengeAiCreditRewardPolicy(@Primary)` → `PaymentService.grantAiCredits` → `member_membership.ai_credits` | `GOLD`(75%) 도달 시 `+1 크레딧`, 완주(`COMPLETED`, 100%) 시 `+2 크레딧` 적립(총 `+3`), 헤더/요금제 크레딧 실시간 동기화 및 `celebrate` 토스트 출력     |    **PASS**    | `ChallengeRewardFlowTest` · `ChallengeAiCreditRewardPolicyTest`                                                |
| **E2E-06** | **일반 유저 개설 챌린지 어뷰징 차단**<br>`ChallengeAiCreditRewardPolicy` (`!official` 분기)                                                                                                       | 유저가 연 1~4문제 챌린지에서 `GOLD`·`완주` 도달 시 등급·성취 뱃지는 정상 반영하되 AI 크레딧은 **0회(미지급)** 유지                                     |    **PASS**    | `ChallengeRewardFlowTest` · `ChallengeAiCreditRewardPolicyTest`                                                |

---

## 3. 챌린지 · 커뮤니티 UI · API · 에러 처리 통합 검증

|     ID     | 검증 항목                                 | 연동 구간                                                                                       | 기대 결과                                                                                                                                                                                                                                        |   결과   |
| :--------: | :---------------------------------------- | :---------------------------------------------------------------------------------------------- | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | :------: |
| **ERR-01** | 목록 · 상세 · 개설 정상 렌더링            | `ChallengeListView` / `DetailView` / `FormView` ↔ `ChallengeController` ↔ `ChallengeMapper.xml` | 상태 탭(`진행 중`/`시작 전`/`끝난`/`내 챌린지`), 영역·5종 유형 필터, 공식 상단 고정, 추천 템플릿 칩 6종, `ChallengeBanner` 미리보기·기본 배너, 바로 학습하러 가기 CTA, 완주 인증글 공유 정상                                                     | **PASS** |
| **ERR-02** | 비로그인 접근 제어                        | Vue Router 가드(`requiresAuth`) · `SecurityConfig`                                              | `/challenges/new` 진입 시 `/login?redirect=/challenges/new&reason=required` 리다이렉트, 미인증 쓰기 API `401` 반환                                                                                                                               | **PASS** |
| **ERR-03** | 개설 입력 400 필드 검증                   | `ChallengeService.toValidChallenge` ↔ `ChallengeFormView`                                       | 제목 2자 미만, 종료일 < 시작일, 목표 범위 초과, 잘못된 `imageUrl`(`http(s)://` 외) 입력 시 `400` + `data.field`별 오류 메시지 표시                                                                                                               | **PASS** |
| **ERR-04** | 기여 이력 챌린지 삭제 제한                | `DELETE /api/challenges/{id}` (`CHALLENGE_HAS_CONTRIBUTIONS`)                                   | 개설자 외 참여자 기여(`current_count > 0`) 존재 시 `409` + `data.code = "CHALLENGE_HAS_CONTRIBUTIONS"` 반환 및 삭제 차단                                                                                                                         | **PASS** |
| **ERR-05** | 참여 취소 → 재참여 · 멱등 재동기화        | `DELETE /leave`, `POST /join`, `PATCH /progress`                                                | 취소 시 `DROPPED` 및 진행도 보존, 재참여 시 `counting_since` 갱신(취소 기간 제외), `PATCH /progress` 본문 무시·멱등 재계산                                                                                                                       | **PASS** |
| **COM-01** | 커뮤니티 좋아요 · 수식 툴바 · 이미지 첨부 | `BoardLikeController`, `CommunityImageController`, `MathToolbar`, `BoardFormView`               | 게시글 좋아요 토글/동시성(`uk_board_like`)·인기순 정렬·좋아요한 글(`/mypage/likes`), 수식 툴바 삽입(IME 조합 포함)·실시간 분할 미리보기, 글(10장)·댓글(2장) 이미지 업로드(`![사진 N]` 토큰·EXIF 보정·리사이즈·숨김 글 `404` 차단·정리 배치) 정상 | **PASS** |

---

## 4. 수학 아케이드 5종 · 결제 · AI 3중 폴백 회귀 검증

|     ID     | 기능 영역                                         | 검증 시나리오                                                                                                 | 기대 결과                                                                                                                                |   결과   |
| :--------: | :------------------------------------------------ | :------------------------------------------------------------------------------------------------------------ | :--------------------------------------------------------------------------------------------------------------------------------------- | :------: |
| **ARC-01** | **수학 사고력 아케이드 5종**                      | `/arcade` 5종 탭(수식 워들 · 그래프 저격수 · 도형 변환 랩 · 통계 밸런스 · 60초 스프린트) 플레이 및 새로고침   | 회원별 `localStorage` 기록 보존, 스프린트 신기록 축하 토스트, 대시보드 45종 성취 뱃지(`아케이드` 3종) 해금 연동                          | **PASS** |
| **ARC-02** | **트레일 ↔ 아케이드 양방향 연결**                 | `TrailDetailView` `🎮 이 영역 워밍업 게임 →` 클릭 ↔ `ArcadeView` 하단 `트레일 가기 →` 클릭                    | `기하→geo`, `확률과 통계→stats`, `함수/미적분/수열→graph`, `대학수학→sprint`, `대수/연산→mathle` 자동 매핑 이동                          | **PASS** |
| **ARC-03** | **아케이드 고도화 & 연타 어뷰징 차단**            | 도형 변환 랩 4종 도형·`y=x` 대칭/회전·Par 판정 & 스프린트 대학수학(32 OX+5종 계산)·무작위 연타 테스트         | 스테이지별 도형·난이도 정상 상승, 스프린트 오답 감점(`-8/-15점`) 및 `0.85초` 잠금으로 무작위 연타 시 점수 상승 불가                      | **PASS** |
| **PAY-01** | **토스페이먼츠 테스트 결제·취소**                 | `PricingView` → 토스 SDK v2 결제창 → `/payments/success` 승인(`approveNo: 00000000`) → 영수증 조회 → 취소     | 금액 위변조 검증·`FOR UPDATE`·`Idempotency-Key` 승인 후 `✦ PRO` 배지 및 `Re:Solve PRO` 뱃지 즉시 점등, 매출전표 정상 열람                | **PASS** |
| **AI-01**  | **AI 3중 자동 폴백 (`v0.2.3`)**                   | 1순위 GMS → 2순위 공용 `gemini-gateway`(`/v1/generate`, `/v1/generate/vision`) → 3순위 개인 Gemini API        | GMS 키 장애/한도 소진 시 커스텀 `User-Agent` 네이티브 REST 경로 및 3순위 Gemini API로 텍스트·Vision 채점 모두 무중단 폴백                | **PASS** |
| **AI-02**  | **실전 모델 Deprecated · Gateway 동시 장애 복구** | `gpt-5-mini` `404` + 공용 Gateway `503` 동시 발생 시 주간 리포트 호출 → `gpt-5.4-mini` 교체 후 AI 튜터 재호출 | 동시 장애 상황에서 3순위 개인 Gemini API로 `200 OK` 무중단 응답 확인, `gpt-5.4-mini` 교체 후 1순위 `gms/gpt-5.4-mini` `200 OK` 정상 복구 | **PASS** |

---

## 5. 로컬 DB 증빙 확인용 SQL

실제 DB에서 챌린지 원장·등급·공식 챌린지 크레딧 보상 적립 상태를 확인하는 검증 쿼리입니다.

```sql
-- 1) 최근 챌린지 진행 원장 & 등급 도달 로그 확인
SELECT cp.participant_id, c.title, c.is_official, cp.current_count, cp.status,
       GROUP_CONCAT(DISTINCT ctl.tier ORDER BY ctl.tier_log_id) AS reached_tiers
FROM challenge_participant cp
JOIN challenge c ON c.challenge_id = cp.challenge_id
LEFT JOIN challenge_tier_log ctl ON ctl.participant_id = cp.participant_id
GROUP BY cp.participant_id, c.title, c.is_official, cp.current_count, cp.status
ORDER BY cp.participant_id DESC
LIMIT 10;

-- 2) 회원 멤버십 · 영구 AI 크레딧(공식 챌린지 보상 포함) 확인
SELECT member_id, plan_type, pro_expires_at, ai_credits, daily_free_used, daily_usage_date
FROM member_membership
ORDER BY member_id ASC;
```
