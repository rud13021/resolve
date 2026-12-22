# 🏆 학습 습관 챌린지 (F1312 ~ F1313) 설계 문서

> **상태**: 승인됨 (구현 완료, 리뷰 대기). 브랜치 `feat/challenge`에서 §13 순서대로 구현했다 (C12 관리자는 하지 않음). 문서의 "변경 예정" 표기는 설계 당시 기준이다.
> **기준**: 로컬 `main` `f5429cd` (2026-12-14), 로컬 DB `resolve_db` (MySQL 8.4.11) SELECT 조회
> **담당**: 김영효 · 진행도 자동 반영 교체 부분은 최경환 담당 코드(`domain/study`)를 고친다 (수정 합의됨)
> **표기**: ✅ 확인함(근거 표시) · ⚠️ 미확인(추측) · 📝 결정 · ❓ 확인 필요(§12)

---

## 목차

0. [현행 분석](#0-현행-분석)
1. [요구사항](#1-요구사항)
2. [도메인 모델](#2-도메인-모델)
3. [DB 설계](#3-db-설계)
4. [API 설계](#4-api-설계)
5. [진행도 반영](#5-진행도-반영)
6. [참여 · 재참여 · 취소 · 삭제 규칙표](#6-참여--재참여--취소--삭제-규칙표)
7. [뱃지 (완주 보상)](#7-뱃지-완주-보상)
8. [프론트엔드](#8-프론트엔드)
9. [관리자 (F1320)](#9-관리자-f1320)
10. [테스트 계획](#10-테스트-계획)
11. [영향 범위](#11-영향-범위)
12. [확인 필요 사항](#12-확인-필요-사항)
13. [구현 순서 체크리스트](#13-구현-순서-체크리스트)

---

## 0. 현행 분석

### 0-1. 지금 있는 것

| 구분 | 현재 상태 | 근거 |
| :--- | :--- | :--- |
| 명세 | 일반 API 7개 (F1312 4개 + F1313 3개), 관리자 API 3개 (F1320 `선택`) | ✅ `docs/api_spec.md:168-178`, `:301-303` |
| 명세 | F1301 제출 시 "진행 중인 관련 챌린지 달성 수치(`current_count`/`progress_rate`) 자동 증가" | ✅ `docs/api_spec.md:135` |
| 명세 | `challenge.is_official` 추가 예정 (§8-5, "`004_admin.sql`로 추가") | ✅ `docs/api_spec.md:322`. 하지만 `004_admin.sql`에는 없고 로컬 DB에도 없다 (✅ `grep is_official docs/migrations` 0건, `SHOW COLUMNS FROM challenge`) |
| DB | `challenge` (유형 컬럼 없음, `category`가 영역과 "오답격파"를 함께 뜻함), `challenge_participant` (`uk_challenge_member`, `status` 3종, `completed_at` 없음) | ✅ `docs/schema.sql:200-234` |
| DB | 더미: 챌린지 1건(`category='전체'`, `target_count=21`), 참여자 2명(`current_count` 8 · 5, `IN_PROGRESS`) | ✅ `docs/dummy_data.sql:32-42`, DB 조회 결과 같음 |
| 백엔드 | `domain/challenge` 패키지 없음. 진행도 자동 증가 SQL만 `study` 도메인에 있음 | ✅ `ls domain` (admin, ai, auth, board, dashboard, follow, member, payment, problem, study, trail) |
| 백엔드 | `/api/challenges`, `/api/challenges/*` GET은 이미 `permitAll` | ✅ `SecurityConfig.java:39`, `:69` |
| 프론트 | `/challenges` 라우트 + placeholder 화면만 있음 | ✅ `router/index.js:83-88`, `ChallengeListView.vue:1-12` |
| 프론트 | 홈 배너가 "문제를 풀기만 해도 … 자동으로 올라갑니다"라고 안내 | ✅ `HomeView.vue:283-294` |
| 프론트 | `FollowRelationBadge.vue`는 **main에 이미 있다** (`followedByMe`, `followsMe` props) | ✅ `components/member/FollowRelationBadge.vue:10-13`. `feat/follow-social` 전용이 아님 |
| 프론트 | 토스트 컴포넌트 · 스토어 없음 | ✅ `grep -rli toast frontend/src` 0건 |
| 할 일 | Step 5 챌린지 0/7, Step 7 챌린지 화면 미착수, Step 8 챌린지 권한 점검 남음 | ✅ `todoList.md:130-140`, `:157`, `:162` |

### 0-2. 기존 자동 진행 로직의 문제점 (검증)

현재 경로: `POST /api/study-logs/submit` → `StudyLogService.submitProblem` → `insertDetail` 직후 `incrementActiveChallengeProgress(memberId, problem.category())` (✅ `StudyLogService.java:109-110`). 오답 극복은 `WrongNoteService.verifyWithTwin`이 쌍둥이 문제를 `submitProblem`으로 제출(✅ `WrongNoteService.java:100-102`)한 뒤, 정답이면 `incrementActiveChallengeProgress(memberId, "오답격파")`를 한 번 더 부른다(✅ `:106-108`).

| # | 문제 | 근거 (파일:행) | 검증 방법 · 결과 |
| :-: | :--- | :--- | :--- |
| P1 | **같은 문제를 다시 내도 매번 +1** — 중복 방지 단위가 없다 | `StudyLogMapper.xml:96-101` (`current_count + 1` 무조건) | ✅ SQL에 `problem_id` 조건 없음. DB에도 같은 회원 × 같은 문제 중복 제출 6쌍 존재 (`GROUP BY member_id, problem_id HAVING COUNT(*)>1` → 6) |
| P2 | **쌍둥이 극복 1번이 `'전체'` 챌린지에 +2** | `WrongNoteService.java:100-108` + `StudyLogMapper.xml:106-111` | ✅ 1차 호출(쌍둥이 문제 영역)이 `'전체'`에 +1, 2차 호출(`'오답격파'`)도 `c.category = '전체'` 조건에 걸려 +1 |
| P3 | **이미 극복한 오답을 다시 인증해도 매번 `'오답격파'` +1** | `WrongNoteService.java:104-108` (`wrongDetail.isResolved()`를 보지 않고 증가), `WrongNoteMapper.xml:116-120` (`markResolved`가 `is_resolved = 0` 조건 없이 갱신) | ✅ 코드 확인 |
| P4 | `category`가 "수학 영역"과 "목표 유형(오답격파)"을 함께 뜻한다. 유형이 없어 `STUDY_DAYS`(일수)를 표현할 수 없다 | `schema.sql:205-206` 주석 "대상 영역 (전체/기하/함수/오답격파 등)", "목표 문항 수 또는 목표 일수" | ✅ |
| P5 | 다중 테이블 UPDATE에서 `SET` 순서에 기대는 계산 | `StudyLogMapper.xml:94-101` (`UPDATE … JOIN …`, `progress_rate`를 `current_count`보다 먼저 계산) | ✅ MySQL 문서: 단일 테이블 UPDATE는 왼쪽→오른쪽으로 평가하지만 **다중 테이블 UPDATE는 순서를 보장하지 않는다**. ⚠️ 실제로 어긋나는 재현은 미확인 |
| P6 | 완료 시각 없음 → 랭킹 동점 처리 · 완주 뱃지 기준 시각이 없다 | `schema.sql:218-234` (`completed_at` 없음) | ✅ |
| P7 | `CURDATE()`를 SQL에서 직접 써서 날짜 기준이 DB 타임존에 묶인다. 테스트에서 날짜 고정 불가 | `StudyLogMapper.xml:105` | ✅ (지금은 KST라 맞음, §0-3) |
| P8 | 더미 진행도가 실제 기록과 맞지 않는다 → **재계산하면 값이 줄어든다** | `dummy_data.sql:38-42` | ✅ `joined_at`(12-06 15:01) 이후 회원 1 · 2의 제출이 0건이라 재계산 값은 둘 다 **0** (현재 8 · 5) |
| P9 | 제출 응답에 챌린지 반영 결과가 없어 화면이 알려 줄 수 없다 | `ProblemSubmitResponse.java:3-14` | ✅ |
| P10 | 진단(`diagnostic-submit`) 5문항도 같은 경로로 집계된다 | `StudyLogService.java:145-147` | ✅ 📝 실제 풀이이므로 집계 대상으로 유지 (아래 §5에서도 그대로) |

### 0-3. 타임존 (KST) 확인

| 항목 | 값 | 근거 |
| :--- | :--- | :--- |
| DB `@@global.time_zone` / `@@session.time_zone` | `SYSTEM` / `SYSTEM` | ✅ DB 조회 |
| DB `@@system_time_zone` | `KST` → `CURDATE()` = `2026-12-14`, `UTC_TIMESTAMP()` = 전날 16:20 | ✅ DB 조회 |
| JDBC | `serverTimezone=Asia/Seoul` | ✅ `application.yml:13` |
| JVM / `Clock` 빈 | `Clock.systemDefaultZone()` → 로컬 호스트 KST | ✅ `ClockConfig.java:13`, 호스트 `date` = KST |
| `study_log_detail.solved_at` | `DEFAULT CURRENT_TIMESTAMP` → DB 세션 타임존(KST) | ✅ `schema.sql:181` |
| 배포 환경 타임존 | ⚠️ 미확인 (UTC 컨테이너면 `LocalDate.now()`와 `CURDATE()`가 9시간 어긋난다) | — |

📝 **결정**: 챌린지 코드는 `CURDATE()` · `LocalDate.now()`를 쓰지 않는다. `Clock`을 주입받아 `LocalDate.now(clock.withZone(KST))`로 "오늘"을 구하고 SQL에는 `#{today}`, `#{now}`로 넘긴다(결제 코드의 `ZoneId KST = ZoneId.of("Asia/Seoul")` 관례, ✅ `PaymentService.java:42`). `solved_at`은 DB가 KST로 찍으므로 비교 경계도 KST `LocalDateTime`으로 만든다. 배포 시 DB · JVM 타임존을 KST로 맞추는 것은 ❓Q10.

### 0-4. 실제 `math_problems.category` 값 (✅ DB 조회, 11종 · `v2.5` 기준 1,918문항)

| 영역 (`category`) | 문항 수 | 비고 |
| :--- | ---: | :--- |
| 문자와 식 | 540 | |
| 확률과 통계 | 425 | |
| 고등심화(대수/미적분) | 265 | |
| 문자와 식(대수) | 164 | |
| 수와 연산 | 137 | |
| 대학수학(미적분/선형대수) | 101 | |
| 대학수학(현대대수) | 99 | |
| 함수와 수열 | 67 | |
| 기하 | 64 | |
| 함수 | 34 | |
| 미적분 | 22 | |

- 이 11종은 `badges.js`의 `DOMAIN_VISUALS` 키 11개와 같다 (✅ `badges.js:32-44`).
- `'전체'`, `'오답격파'`는 `math_problems.category`에 없는 값이다. 📝 `'전체'`만 "전체 영역" 예약어로 남기고, `'오답격파'`는 유형(`WRONG_RESOLVE`)으로 옮긴다.
- 로컬 DB에는 `math_problems.is_active`가 없다(✅ `Unknown column 'is_active'`). 문제 비활성화(F1320 선택)는 미구현이므로 챌린지 집계는 활성 여부를 보지 않는다.

---

## 1. 요구사항

### 1-1. 확정 요구사항 (R1 ~ R7, 임의로 바꾸지 않음)

| ID | 요구사항 | 이 문서에서 반영한 곳 |
| :-: | :--- | :--- |
| R1 | `goal_type` 4종 (`SOLVE_COUNT` · `CORRECT_COUNT` · `STUDY_DAYS` · `WRONG_RESOLVE`), 중복 방지 단위, `category`는 영역 필터 전용(`NULL`/빈 값/`'전체'` = 전체), `'오답격파'` → `WRONG_RESOLVE`+`'전체'` 이관, 집계 기간 `max(start_date, 참여·재참여 시점)` ~ `end_date`, `current_count` ≤ 목표, 도달 시 `COMPLETED`+`completed_at`, `progress_rate` 공식, 한 제출은 여러 챌린지에 반영 가능하나 한 챌린지에 두 번 반영 불가 | §2, §3, §5 |
| R2 | 명세 Method · 경로 · 인증 · 동작 유지, 새 엔드포인트 없음, 하위 호환 추가만, 저장 상태 3종 + 응답 `displayStatus = FAILED`, `PATCH /progress` = 본문 무시 · 서버 기록 재계산(멱등), 명세 문구 초안 | §4 |
| R3 | `leave` → `DROPPED`(진행도 보존), 재참여 시 같은 행 복구, `DROPPED` 기간 활동 제외, 종료 챌린지 재참여 불가, 정원 재확인, `COMPLETED`의 `leave` 불가 | §3-2, §6 |
| R4 | 개설자만 삭제(403), 다른 참여자 기여(`current_count > 0`, `DROPPED` 포함) 있으면 409 전용 코드, 없으면 CASCADE, `FOR UPDATE` · 잠금 순서, 관리자 강제 삭제는 예외 | §5-5, §6, §9 |
| R5 | 로그인 회원 누구나 개설 + 자동 참여, `SUSPENDED` 차단 확인, 남용 방지 상한 · 입력 검증표 | §4-3, §6 |
| R6 | `domain/challenge`의 `ChallengeProgressService`로 교체, 이벤트 vs 직접 호출 비교, DB 유니크 키 + `INSERT IGNORE` 삽입 시에만 증가, `STUDY_DAYS` 계산 · 인덱스, 트랜잭션 분리 여부, `ProblemSubmitResponse` 선택 필드, 레거시 더미 처리 | §5 |
| R7 | 완주 보상은 뱃지만, `badges.js` 방식, 새 엔드포인트 없이 데이터 확보, "38종" 갱신 대상, 확장 훅 | §7 |

### 1-2. 목표 유형 (R1)

| 유형 (`goal_type`) | 화면 이름 | 인정 조건 | 중복 방지 단위 (원장 `unit_key`) | `target_count` 뜻 |
| :--- | :--- | :--- | :--- | :--- |
| `SOLVE_COUNT` | 문제 풀기 | 대상 영역 문제를 **제출** (정답 · 오답 무관) | 참여자 × 문제 (`P:{problemId}`) | 서로 다른 문제 수 |
| `CORRECT_COUNT` | 정답 맞히기 | 대상 영역 문제를 **정답 제출** | 참여자 × 문제 (`P:{problemId}`) | 서로 다른 정답 문제 수 |
| `STUDY_DAYS` | 출석 학습 | 그날(KST) 대상 영역의 **서로 다른 문제 `daily_min`개 이상** 제출 | 참여자 × 날짜 (`D:{yyyy-MM-dd}`) | 인정 일수 |
| `WRONG_RESOLVE` | 오답 격파 | 대상 영역 오답의 **쌍둥이 극복 성공** (`is_resolved` 0 → 1) | 참여자 × `detail_id` (`W:{detailId}`) | 극복한 오답 수 |

- "대상 영역" 판정: 챌린지 `category`가 `'전체'`면 모든 문제, 아니면 `math_problems.category = challenge.category`. `WRONG_RESOLVE`는 **원래 오답 문제**의 영역으로 판정한다.
- `CORRECT_COUNT`: 처음엔 틀리고 나중에 맞힌 문제도 맞힌 시점에 1회 인정한다 (원장 키가 문제 단위이므로 두 번 인정되지 않음).
- 📝 "같은 유형에 두 번 반영되면 안 된다"의 해석: **한 챌린지(=한 유형) 안에서 같은 단위가 두 번 세지지 않는다.** 쌍둥이 극복 1번은 `SOLVE_COUNT`/`CORRECT_COUNT`/`STUDY_DAYS`(쌍둥이 문제 제출로서)와 `WRONG_RESOLVE`(극복으로서)에 각각 한 번씩 반영될 수 있다. 같은 회원이 같은 유형 챌린지 두 개에 참여 중이면 둘 다 +1 된다 ("여러 챌린지에 반영"). 이 해석은 ❓Q1.

### 1-3. 비기능 요구사항

| 항목 | 기준 |
| :--- | :--- |
| 정확성 | 같은 단위 중복 집계 0건 (DB 유니크 키로 보장), `current_count ≤ target_count`, `COMPLETED ⇔ completed_at IS NOT NULL` |
| 동시성 | 같은 회원 동시 제출 · 참여/취소/삭제 동시 요청에서 교착 없이 직렬화 (§5-5) |
| 성능 | 제출 1건당 추가 쿼리 = 잠금 조회 2 + 대상 챌린지 수 × (INSERT 1 + UPDATE 1, `STUDY_DAYS`는 COUNT 1 추가). 동시 참여 상한 10개로 묶음 |
| 시간 기준 | 모든 날짜 판정은 KST, `Clock` 주입 |
| 하위 호환 | 명세에 있는 요청 · 응답 필드 이름 · 뜻 유지, 필드 추가만 |

---

## 2. 도메인 모델

### 2-1. 개념

| 개념 | 설명 | 저장 위치 |
| :--- | :--- | :--- |
| 챌린지 | 기간 · 목표 유형 · 영역 · 목표 수치 | `challenge` |
| 챌린지 단계 (`phase`) | `UPCOMING`(오늘 < 시작일) · `ONGOING` · `ENDED`(오늘 > 종료일). **저장하지 않고 계산** | 응답 `status` (`ongoing`/`upcoming`/`ended`, 명세 쿼리 값과 같은 소문자) |
| 참여 | 회원 × 챌린지 1행 (`uk_challenge_member`) | `challenge_participant` |
| 참여 저장 상태 | `IN_PROGRESS` · `COMPLETED` · `DROPPED` (R2) | `challenge_participant.status` |
| 참여 표시 상태 (`displayStatus`) | 저장 상태 + 단계로 계산. `IN_PROGRESS`인데 챌린지가 끝났으면 `FAILED` | 응답 전용 |
| 진행 원장 | 인정된 단위 1건 = 1행. 유니크 키가 중복을 막는다 | `challenge_progress_log` (신규) |
| 집계 시작 시각 | 마지막 참여 · 재참여 시각. 실제 집계 구간은 `max(start_date 00:00, counting_since)` ~ `end_date 23:59:59` | `challenge_participant.counting_since` (신규) |

### 2-2. 참여 상태 다이어그램 (저장 상태 + 표시 상태)

```mermaid
stateDiagram-v2
    direction LR
    [*] --> IN_PROGRESS : join (최초 참여 / 개설 시 자동 참여)
    IN_PROGRESS --> IN_PROGRESS : 단위 인정 (current_count + 1)
    IN_PROGRESS --> COMPLETED : current_count = target_count<br/>completed_at 기록
    IN_PROGRESS --> DROPPED : leave (진행도 보존, dropped_at 기록)
    DROPPED --> IN_PROGRESS : join (재참여, 같은 행 복구)<br/>counting_since = 지금<br/>조건: 종료 전 · 정원 여유
    COMPLETED --> COMPLETED : leave 불가 (409)
    IN_PROGRESS --> FAILED : 오늘 > end_date (표시만, 저장 안 함)
    FAILED --> [*]
    COMPLETED --> [*]
    DROPPED --> [*] : 종료 후 재참여 불가

    note right of FAILED
      displayStatus 전용
      저장 status는 IN_PROGRESS 그대로
    end note
```

### 2-3. 챌린지 단계 다이어그램

```mermaid
stateDiagram-v2
    direction LR
    [*] --> UPCOMING : 개설 (startDate > 오늘)
    [*] --> ONGOING : 개설 (startDate = 오늘)
    UPCOMING --> ONGOING : 오늘 = start_date
    ONGOING --> ENDED : 오늘 > end_date
    UPCOMING --> [*] : 삭제 (개설자, 기여 없음) / 관리자 강제 삭제
    ONGOING --> [*] : 삭제 (개설자, 기여 없음) / 관리자 강제 삭제
    ENDED --> [*] : 삭제 (개설자, 기여 없음) / 관리자 강제 삭제
```

### 2-4. `displayStatus` 계산표

| 저장 `status` | 챌린지 단계 | `displayStatus` | 화면 문구 |
| :--- | :--- | :--- | :--- |
| `IN_PROGRESS` | `UPCOMING` | `IN_PROGRESS` | "시작을 기다리고 있어요" |
| `IN_PROGRESS` | `ONGOING` | `IN_PROGRESS` | "도전 중이에요" |
| `IN_PROGRESS` | `ENDED` | **`FAILED`** | "아쉽게 목표에 닿지 못했어요" |
| `COMPLETED` | 모두 | `COMPLETED` | "완주했어요! 🎉" |
| `DROPPED` | 모두 | `DROPPED` | "참여를 취소했어요" |

---

## 3. DB 설계

### 3-1. 변경 요약

| 테이블 | 변경 | 이유 |
| :--- | :--- | :--- |
| `challenge` | `goal_type VARCHAR(20) NOT NULL DEFAULT 'SOLVE_COUNT'` 추가 | R1 유형 분리 (P4). 기본값은 기존 동작(모든 제출 집계)과 가장 가까운 값 |
| `challenge` | `daily_min INT NULL` 추가 | `STUDY_DAYS` 하루 인정 기준 (다른 유형은 `NULL`) |
| `challenge` | `max_participants INT NULL` 추가 | R3 "정원 재확인". `NULL` = 제한 없음. ❓Q6 |
| `challenge` | `is_official TINYINT(1) NOT NULL DEFAULT 0` 추가 | 명세 §8-5 (아직 미적용), 목록 상단 고정 |
| `challenge` | `category` 정규화: `NULL`/빈 값 → `'전체'`, `'오답격파'` → `goal_type='WRONG_RESOLVE'`, `category='전체'` | R1 |
| `challenge` | 인덱스 `idx_challenge_list (is_official, end_date, start_date)` 추가 | 목록 정렬(공식 먼저) · 단계 필터 |
| `challenge` | CHECK 3개 (`goal_type` 값, `target_count > 0`, `end_date >= start_date`) | MySQL 8.4는 CHECK를 강제한다. 서비스 검증의 마지막 방어선 |
| `challenge_participant` | `counting_since DATETIME NOT NULL` 추가 (기존 행은 `joined_at`으로 채움) | R3 `DROPPED` 기간 제외 + 재동기화 범위 (§3-2) |
| `challenge_participant` | `completed_at DATETIME NULL`, `dropped_at DATETIME NULL` 추가 | R1 완료 시각, 취소 시각 |
| `challenge_participant` | `idx_cp_member (member_id)` → `idx_cp_member_status (member_id, status)`로 교체 | 제출마다 "내 진행 중 참여" 조회 (FK `fk_cp_member`는 왼쪽 컬럼 `member_id`로 계속 인덱스를 가진다) |
| `challenge_progress_log` | **신규** 진행 원장 | R6 유니크 키 기반 중복 방지 |

### 3-2. `counting_since`가 필요한가? → 📝 **필요하다**

| 대안 | `DROPPED` 기간 제외 | 재동기화(백필) | 판정 |
| :--- | :--- | :--- | :--- |
| `joined_at`만 사용 | 실시간 경로는 `status='IN_PROGRESS'`만 갱신하므로 제외됨 | 재참여 후 백필 범위를 `joined_at`부터 잡으면 **`DROPPED` 기간 제출까지 들어온다** ✗ | 불가 |
| 재참여 때 `joined_at` 덮어쓰기 | 가능 | 가능 | "최초 참여일" 표시 · 랭킹 동점 기준을 잃는다 ✗ |
| `counting_since` 추가 (재참여 때 갱신, `joined_at`은 최초 참여 시각 유지) | 가능 | 현재 활동 구간 `[counting_since, …]`만 백필하고, 이전 활동 구간 기여는 원장에 이미 남아 있다 ✓ | **채택** |

### 3-3. 진행 원장 `challenge_progress_log`

```sql
CREATE TABLE challenge_progress_log (
    progress_id      BIGINT      NOT NULL AUTO_INCREMENT,
    participant_id   BIGINT      NOT NULL COMMENT '참여 ID',
    unit_key         VARCHAR(40) NOT NULL COMMENT '중복 방지 단위 (P:문제ID / D:yyyy-MM-dd / W:detailID / L:n 레거시)',
    activity_date    DATE        NULL     COMMENT '인정된 활동 날짜(KST). 출석 캘린더용. 레거시 행은 NULL',
    source_detail_id BIGINT      NULL     COMMENT '인정 근거 풀이 ID (이력용, FK 없음)',
    counted_at       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '반영 시각',
    PRIMARY KEY (progress_id),
    UNIQUE KEY uk_progress_unit (participant_id, unit_key),
    INDEX idx_progress_activity (participant_id, activity_date),
    CONSTRAINT fk_progress_participant FOREIGN KEY (participant_id)
        REFERENCES challenge_participant (participant_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='챌린지 진행 원장 (인정 단위 1건 = 1행, 중복 방지)';
```

| 설계 선택 | 이유 |
| :--- | :--- |
| `participant_id` 기준 (챌린지 · 회원 2컬럼이 아님) | 참여 행이 곧 (챌린지 × 회원). 참여 행 CASCADE 삭제 시 원장도 함께 지워진다 (R4) |
| `unit_key` 문자열 하나 | 유형마다 단위 타입이 달라도(문제 ID · 날짜 · detail ID) 유니크 키 하나로 막는다. 접두어(`P:`/`D:`/`W:`)는 사람이 읽기 위한 것 |
| `source_detail_id`에 FK 없음 | ① 학습 기록 삭제(`DELETE /api/study-logs/{logId}` → detail CASCADE)와 원장 사이의 교차 잠금 · 교착 여지를 없앤다 ② 기록을 지워도 이미 인정된 진행도는 유지한다(📝 진행도는 줄지 않음). `suspended_by`도 "이력용이라 FK를 두지 않는다"는 관례 (✅ `004_admin.sql:8`) |
| 원장을 지우는 경로는 CASCADE뿐 | `current_count`가 줄어들지 않는다 → `PATCH /progress` 재계산이 단조 증가 (§4-5 논증) |

**불변식**: 저장 상태와 무관하게 `current_count = LEAST(COUNT(원장 행), target_count)`, `progress_rate = ROUND(LEAST(current_count, target_count) * 100 / target_count, 2)`.

### 3-4. `docs/migrations/006_challenge.sql` (변경 예정, 멱등)

MySQL 8.4는 `ADD COLUMN IF NOT EXISTS`를 지원하지 않는다. 그래서 `information_schema`를 보고 없을 때만 `PREPARE`로 실행한다. 여러 번 실행해도 결과가 같다.

```sql
-- ============================================================================
-- 006. 학습 습관 챌린지 (F1312 ~ F1313): 목표 유형 · 공식 챌린지 · 진행 원장
-- 이미 만들어진 DB 에 적용하는 변경입니다. (새로 만드는 DB 는 docs/schema.sql 에 반영)
--   mysql --default-character-set=utf8mb4 -uroot -p resolve_db < docs/migrations/006_challenge.sql
-- 여러 번 실행해도 안전합니다. (없는 컬럼 · 인덱스 · 제약만 추가, 데이터 이관은 조건부)
-- ============================================================================
USE resolve_db;

-- 공통: 조건이 참이면 @ddl 을 실행한다
DROP PROCEDURE IF EXISTS resolve_006_exec;
DELIMITER //
CREATE PROCEDURE resolve_006_exec(IN need TINYINT, IN ddl TEXT)
BEGIN
    IF need = 1 THEN
        SET @ddl = ddl;
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END //
DELIMITER ;

-- 1) challenge 컬럼
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge' AND COLUMN_NAME = 'goal_type'),
    'ALTER TABLE challenge ADD COLUMN goal_type VARCHAR(20) NOT NULL DEFAULT ''SOLVE_COUNT''
       COMMENT ''목표 유형 (SOLVE_COUNT/CORRECT_COUNT/STUDY_DAYS/WRONG_RESOLVE)'' AFTER category');
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge' AND COLUMN_NAME = 'daily_min'),
    'ALTER TABLE challenge ADD COLUMN daily_min INT NULL
       COMMENT ''STUDY_DAYS 하루 인정 기준 (서로 다른 문제 수, 다른 유형은 NULL)'' AFTER target_count');
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge' AND COLUMN_NAME = 'max_participants'),
    'ALTER TABLE challenge ADD COLUMN max_participants INT NULL
       COMMENT ''정원 (NULL: 제한 없음)'' AFTER daily_min');
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge' AND COLUMN_NAME = 'is_official'),
    'ALTER TABLE challenge ADD COLUMN is_official TINYINT(1) NOT NULL DEFAULT 0
       COMMENT ''공식 챌린지 여부 (1: 목록 상단 고정)'' AFTER end_date');

-- 2) challenge 데이터 이관 (조건부라 재실행해도 결과가 같다)
UPDATE challenge SET goal_type = 'WRONG_RESOLVE', category = '전체' WHERE category = '오답격파';
UPDATE challenge SET category = '전체' WHERE category IS NULL OR TRIM(category) = '';
UPDATE challenge SET daily_min = 1 WHERE goal_type = 'STUDY_DAYS' AND daily_min IS NULL;
ALTER TABLE challenge
    MODIFY COLUMN category VARCHAR(50) NOT NULL DEFAULT '전체'
        COMMENT '대상 영역 (전체 또는 math_problems.category 값, 영역 필터 전용)';

-- 3) challenge 인덱스 · CHECK
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.STATISTICS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge' AND INDEX_NAME = 'idx_challenge_list'),
    'ALTER TABLE challenge ADD INDEX idx_challenge_list (is_official, end_date, start_date)');
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.TABLE_CONSTRAINTS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge' AND CONSTRAINT_NAME = 'chk_challenge_goal_type'),
    'ALTER TABLE challenge ADD CONSTRAINT chk_challenge_goal_type
       CHECK (goal_type IN (''SOLVE_COUNT'',''CORRECT_COUNT'',''STUDY_DAYS'',''WRONG_RESOLVE''))');
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.TABLE_CONSTRAINTS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge' AND CONSTRAINT_NAME = 'chk_challenge_target'),
    'ALTER TABLE challenge ADD CONSTRAINT chk_challenge_target CHECK (target_count > 0)');
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.TABLE_CONSTRAINTS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge' AND CONSTRAINT_NAME = 'chk_challenge_period'),
    'ALTER TABLE challenge ADD CONSTRAINT chk_challenge_period CHECK (end_date >= start_date)');

-- 4) challenge_participant 컬럼 (counting_since 는 NULL 로 추가 → 채움 → NOT NULL)
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge_participant' AND COLUMN_NAME = 'counting_since'),
    'ALTER TABLE challenge_participant ADD COLUMN counting_since DATETIME NULL
       COMMENT ''집계 시작 시각 (참여 · 재참여 시각)'' AFTER joined_at');
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge_participant' AND COLUMN_NAME = 'completed_at'),
    'ALTER TABLE challenge_participant ADD COLUMN completed_at DATETIME NULL
       COMMENT ''목표 도달 시각 (COMPLETED 일 때만)'' AFTER counting_since');
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.COLUMNS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge_participant' AND COLUMN_NAME = 'dropped_at'),
    'ALTER TABLE challenge_participant ADD COLUMN dropped_at DATETIME NULL
       COMMENT ''참여 취소 시각 (DROPPED 일 때만)'' AFTER completed_at');
UPDATE challenge_participant SET counting_since = joined_at WHERE counting_since IS NULL;
ALTER TABLE challenge_participant
    MODIFY COLUMN counting_since DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
        COMMENT '집계 시작 시각 (참여 · 재참여 시각)';
-- 기존 COMPLETED 행은 완료 시각을 알 수 없으므로 참여 시각으로 근사한다
UPDATE challenge_participant SET completed_at = joined_at WHERE status = 'COMPLETED' AND completed_at IS NULL;
UPDATE challenge_participant SET dropped_at  = joined_at WHERE status = 'DROPPED'   AND dropped_at  IS NULL;

-- 5) challenge_participant 인덱스 교체 (member_id 로 시작하는 인덱스를 먼저 만든 뒤 옛 인덱스를 지운다: FK 가 인덱스를 요구)
CALL resolve_006_exec(
    (SELECT COUNT(*) = 0 FROM information_schema.STATISTICS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge_participant' AND INDEX_NAME = 'idx_cp_member_status'),
    'ALTER TABLE challenge_participant ADD INDEX idx_cp_member_status (member_id, status)');
CALL resolve_006_exec(
    (SELECT COUNT(*) > 0 FROM information_schema.STATISTICS
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'challenge_participant' AND INDEX_NAME = 'idx_cp_member'),
    'ALTER TABLE challenge_participant DROP INDEX idx_cp_member');

-- 6) 진행 원장
CREATE TABLE IF NOT EXISTS challenge_progress_log (
    progress_id      BIGINT      NOT NULL AUTO_INCREMENT,
    participant_id   BIGINT      NOT NULL COMMENT '참여 ID',
    unit_key         VARCHAR(40) NOT NULL COMMENT '중복 방지 단위 (P:문제ID / D:yyyy-MM-dd / W:detailID / L:n 레거시)',
    activity_date    DATE        NULL     COMMENT '인정된 활동 날짜(KST). 레거시 행은 NULL',
    source_detail_id BIGINT      NULL     COMMENT '인정 근거 풀이 ID (이력용, FK 없음)',
    counted_at       DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '반영 시각',
    PRIMARY KEY (progress_id),
    UNIQUE KEY uk_progress_unit (participant_id, unit_key),
    INDEX idx_progress_activity (participant_id, activity_date),
    CONSTRAINT fk_progress_participant FOREIGN KEY (participant_id)
        REFERENCES challenge_participant (participant_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='챌린지 진행 원장 (인정 단위 1건 = 1행, 중복 방지)';

-- 7) 레거시 진행도 보존: 원장이 없는 기존 current_count 만큼 'L:n' 기준 행을 넣는다 (§5-7)
--    INSERT IGNORE + 유니크 키라 재실행해도 늘지 않는다.
INSERT IGNORE INTO challenge_progress_log (participant_id, unit_key, activity_date, source_detail_id, counted_at)
WITH RECURSIVE seq (n) AS (
    SELECT 1 UNION ALL SELECT n + 1 FROM seq WHERE n < 1000   -- cte_max_recursion_depth 기본값(1000) 안
)
SELECT cp.participant_id, CONCAT('L:', seq.n), NULL, NULL, cp.joined_at
FROM challenge_participant cp
JOIN seq ON seq.n <= cp.current_count
WHERE NOT EXISTS (SELECT 1 FROM challenge_progress_log l
                  WHERE l.participant_id = cp.participant_id AND l.unit_key NOT LIKE 'L:%');

-- 8) 저장 값 정규화 (목표 초과 · 달성률 · 완료 상태 맞추기)
UPDATE challenge_participant cp
JOIN challenge c ON c.challenge_id = cp.challenge_id
SET cp.current_count = LEAST(cp.current_count, c.target_count);
UPDATE challenge_participant cp
JOIN challenge c ON c.challenge_id = cp.challenge_id
SET cp.progress_rate = ROUND(LEAST(cp.current_count, c.target_count) * 100 / c.target_count, 2);
-- (다중 테이블 UPDATE 는 SET 순서를 보장하지 않으므로 문장을 나눴다: P5)

DROP PROCEDURE IF EXISTS resolve_006_exec;
```

> ⚠️ 위 스크립트는 아직 실행해 보지 않았다(이번 작업은 DB 수정 금지). 구현 단계에서 로컬 DB에 **두 번 연속** 실행해 결과가 같은지 확인한다(§10 T-M1). `INSERT … WITH RECURSIVE … SELECT`는 MySQL 8.0+ 문법이다. 재귀 깊이를 기본 상한(`cte_max_recursion_depth` = 1000) 안인 1000까지로 잡았다. 현재 최대 `current_count`는 8이고, 목표 상한(§4-3)도 500이라 충분하다.

### 3-5. `docs/schema.sql` 변경 예정 diff

```diff
 DROP TABLE IF EXISTS board;
+DROP TABLE IF EXISTS challenge_progress_log;
 DROP TABLE IF EXISTS challenge_participant;
 DROP TABLE IF EXISTS challenge;
@@
 CREATE TABLE challenge (
     challenge_id BIGINT       NOT NULL AUTO_INCREMENT COMMENT '챌린지 ID',
     creator_id   BIGINT       NOT NULL COMMENT '개설자 회원 ID',
     title        VARCHAR(150) NOT NULL COMMENT '챌린지명',
     description  TEXT         NULL     COMMENT '챌린지 설명 및 규칙',
-    category     VARCHAR(50)  NULL     COMMENT '대상 영역 (전체/기하/함수/오답격파 등)',
-    target_count INT          NOT NULL COMMENT '목표 문항 수 또는 목표 일수',
+    category     VARCHAR(50)  NOT NULL DEFAULT '전체' COMMENT '대상 영역 (전체 또는 math_problems.category 값, 영역 필터 전용)',
+    goal_type    VARCHAR(20)  NOT NULL DEFAULT 'SOLVE_COUNT' COMMENT '목표 유형 (SOLVE_COUNT/CORRECT_COUNT/STUDY_DAYS/WRONG_RESOLVE)',
+    target_count INT          NOT NULL COMMENT '목표 수치 (서로 다른 문제 수 / 정답 문제 수 / 인정 일수 / 극복 오답 수)',
+    daily_min    INT          NULL     COMMENT 'STUDY_DAYS 하루 인정 기준 (서로 다른 문제 수, 다른 유형은 NULL)',
+    max_participants INT      NULL     COMMENT '정원 (NULL: 제한 없음)',
     image_url    VARCHAR(500) NULL     COMMENT '챌린지 배너 이미지 URL',
     start_date   DATE         NOT NULL COMMENT '시작일',
     end_date     DATE         NOT NULL COMMENT '종료일',
+    is_official  TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '공식 챌린지 여부 (1: 목록 상단 고정)',
     created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
     PRIMARY KEY (challenge_id),
     INDEX idx_challenge_dates (start_date, end_date),
+    INDEX idx_challenge_list (is_official, end_date, start_date),
+    CONSTRAINT chk_challenge_goal_type CHECK (goal_type IN ('SOLVE_COUNT','CORRECT_COUNT','STUDY_DAYS','WRONG_RESOLVE')),
+    CONSTRAINT chk_challenge_target CHECK (target_count > 0),
+    CONSTRAINT chk_challenge_period CHECK (end_date >= start_date),
     CONSTRAINT fk_challenge_creator FOREIGN KEY (creator_id)
         REFERENCES member (member_id) ON DELETE CASCADE
@@
 CREATE TABLE challenge_participant (
     ...
     status         VARCHAR(20)  NOT NULL DEFAULT 'IN_PROGRESS' COMMENT '상태 (IN_PROGRESS/COMPLETED/DROPPED)',
-    joined_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
+    joined_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '최초 참여 시각',
+    counting_since DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '집계 시작 시각 (참여 · 재참여 시각)',
+    completed_at   DATETIME     NULL     COMMENT '목표 도달 시각 (COMPLETED 일 때만)',
+    dropped_at     DATETIME     NULL     COMMENT '참여 취소 시각 (DROPPED 일 때만)',
     PRIMARY KEY (participant_id),
     UNIQUE KEY uk_challenge_member (challenge_id, member_id),
-    INDEX idx_cp_member (member_id),
+    INDEX idx_cp_member_status (member_id, status),
     ...
 );
+
+CREATE TABLE challenge_progress_log ( ... §3-3 과 같음 ... );
```

`docs/db_design_guide.md`: ER 다이어그램에 `challenge_participant ||--o{ challenge_progress_log : "counts"` 추가, §4 표에 `challenge_progress_log` 1행 추가, `challenge` 핵심 컬럼에 `goal_type`, `is_official` 추가.

### 3-6. 더미 데이터 갱신 (`docs/dummy_data.sql`, 변경 예정)

📝 레거시 챌린지 1은 이름("7일 연속 오답 3문제 격파")에 맞춰 `WRONG_RESOLVE`로 바꾸고(❓Q7), 유형별 예시를 추가한다. 진행도는 **원장과 맞는 값**으로만 넣는다.

| ID | 제목 (예시) | 유형 | 영역 | 목표 | 기간 (CURDATE 기준) | 공식 | 목적 |
| :-: | :--- | :--- | :--- | :-: | :--- | :-: | :--- |
| 1 | 7일 연속 오답 3문제 격파 챌린지 | `WRONG_RESOLVE` | 전체 | 21 | -3 ~ +10 | 0 | 기존 행 유지 (유형만 명시) |
| 2 | 12월 공식 100문제 챌린지 | `SOLVE_COUNT` | 전체 | 100 | -5 ~ +25 | **1** | 공식 상단 고정 |
| 3 | 기하 정답 20개 모으기 | `CORRECT_COUNT` | 기하 | 20 | 0 ~ +14 | 0 | 영역 필터 |
| 4 | 매일 3문제 출석 14일 | `STUDY_DAYS` (`daily_min=3`) | 전체 | 14 | -2 ~ +12 | 0 | 출석 캘린더 |
| 5 | 다음 주 확률과 통계 30문제 | `SOLVE_COUNT` | 확률과 통계 | 30 | +7 ~ +21 | 0 | `upcoming` 탭 |
| 6 | 지난달 함수 정답 10개 | `CORRECT_COUNT` | 함수 | 10 | -40 ~ -10 | 0 | `ended` 탭 · `FAILED` · `COMPLETED` 표시 |

```sql
-- 변경 예정 스니펫 (일부)
INSERT INTO challenge (challenge_id, creator_id, title, description, category, goal_type, target_count,
                       daily_min, max_participants, start_date, end_date, is_official)
VALUES
  (1, 1, '7일 연속 오답 3문제 격파 챌린지', '매일 틀린 문제 3개씩 선수 개념까지 완벽 복습하기!', '전체',
   'WRONG_RESOLVE', 21, NULL, NULL, DATE_SUB(CURDATE(), INTERVAL 3 DAY), DATE_ADD(CURDATE(), INTERVAL 10 DAY), 0),
  (2, 1, '12월 공식 100문제 챌린지', '서로 다른 문제 100개를 풀어 봐요.', '전체',
   'SOLVE_COUNT', 100, NULL, NULL, DATE_SUB(CURDATE(), INTERVAL 5 DAY), DATE_ADD(CURDATE(), INTERVAL 25 DAY), 1)
  -- ... 3 ~ 6
ON DUPLICATE KEY UPDATE title = VALUES(title), goal_type = VALUES(goal_type), category = VALUES(category),
                        target_count = VALUES(target_count), daily_min = VALUES(daily_min),
                        is_official = VALUES(is_official);

-- 참여자: current_count 는 원장 행 수와 같게 넣는다 (원장 행을 함께 INSERT IGNORE)
INSERT INTO challenge_participant (participant_id, challenge_id, member_id, current_count, progress_rate, status,
                                   joined_at, counting_since)
VALUES
  (1, 1, 1, 2, 9.52, 'IN_PROGRESS', DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY)),
  (2, 1, 2, 1, 4.76, 'IN_PROGRESS', DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY))
ON DUPLICATE KEY UPDATE current_count = VALUES(current_count), progress_rate = VALUES(progress_rate);

INSERT IGNORE INTO challenge_progress_log (participant_id, unit_key, activity_date, source_detail_id)
VALUES (1, 'W:1', DATE_SUB(CURDATE(), INTERVAL 2 DAY), 1), (1, 'W:2', DATE_SUB(CURDATE(), INTERVAL 1 DAY), 2),
       (2, 'W:5', DATE_SUB(CURDATE(), INTERVAL 1 DAY), 5);
```

> 더미 `W:detailId` 값은 실제 `study_log_detail`에 있는 해당 회원의 오답 ID로 맞춰야 한다. ⚠️ 구현 단계에서 `dummy_data.sql` 3절의 detail ID를 보고 정한다(지금은 미확인 예시 값).
> 이미 적재된 로컬 DB는 `006`의 레거시 보존(§5-7)으로 8 · 5가 유지되고, `dummy_data.sql`을 다시 실행하면 위 값으로 덮인다. 둘 중 무엇이 "정답"인지는 ❓Q7.

---

## 4. API 설계

### 4-1. 패키지 · 파일 (기존 관례: `domain/{도메인}/{controller,dto,mapper,service}`, XML은 `resources/mapper/{도메인}/`)

```text
backend/src/main/java/com/ssafy/resolve/domain/challenge/
├── controller/ChallengeController.java          # /api/challenges (7개)
├── dto/
│   ├── Challenge.java, ChallengeParticipant.java  # 엔티티 (@Builder, Board 관례)
│   ├── GoalType.java                              # enum 4종 (+ unitKey(...) 헬퍼)
│   ├── ChallengePhase.java                        # UPCOMING/ONGOING/ENDED (+ from(start,end,today))
│   ├── ParticipantStatus.java, DisplayStatus.java
│   ├── ChallengeCreateRequest.java                # record + Bean Validation
│   ├── ChallengeSearchCondition.java
│   ├── ChallengeSummaryResponse.java, ChallengeDetailResponse.java
│   ├── MyParticipationResponse.java, RankingItemResponse.java
│   ├── ChallengeJoinResponse.java, ChallengeProgressResponse.java
│   └── ChallengeUpdateResponse.java               # 제출 응답에 붙는 반영 결과 (§5-6)
├── mapper/ChallengeMapper.java, ChallengeProgressMapper.java
├── service/
│   ├── ChallengeService.java                      # 개설 · 목록 · 상세 · 삭제 · 참여 · 취소
│   ├── ChallengeProgressService.java              # 자동 반영 · 재동기화 (R6)
│   └── reward/ChallengeRewardPolicy.java, NoRewardPolicy.java   # 확장 훅 (R7)
resources/mapper/challenge/ChallengeMapper.xml, ChallengeProgressMapper.xml
```

### 4-2. 엔드포인트 (명세 그대로 + 하위 호환 추가)

| 기능 | Method · 경로 | 인증 | 성공 | 요청 (명세 필드 + **추가 필드**) | 응답 `data` |
| :-- | :-- | :-: | :-: | :-- | :-- |
| F1312 개설 | `POST /api/challenges` | O | `201` | `title`, `description`, `category`, `targetCount`, `imageUrl`, `startDate`, `endDate` + **`goalType`**(생략 시 `SOLVE_COUNT`), **`dailyMin`**, **`maxParticipants`** | `{ challengeId }` (게시글 작성 관례 `Map.of("boardId", …)`, ✅ `BoardController.java:62-69`) |
| F1312 목록 | `GET /api/challenges` | X | `200` | `?status=ongoing\|upcoming\|ended&category=` + **`goalType`**, **`joined=true`**(로그인 필요), **`myStatus=COMPLETED`**, **`page`**, **`size`** | `PageResponse<ChallengeSummary>` |
| F1312 상세 | `GET /api/challenges/{challengeId}` | X | `200` | — | `ChallengeDetail` (참여자 랭킹 · 달성률 포함) |
| F1312 삭제 | `DELETE /api/challenges/{challengeId}` | O | `200` | — | `null` |
| F1313 참여 | `POST /api/challenges/{challengeId}/join` | O | `200` | — | `{ participantId, status, currentCount, progressRate, rejoined }` |
| F1313 진행도 | `PATCH /api/challenges/{challengeId}/progress` | O | `200` | **본문 무시** (보내도 읽지 않음) | `{ challengeId, currentCount, targetCount, progressRate, status, displayStatus, completedAt, addedCount, newlyCompleted }` |
| F1313 취소 | `DELETE /api/challenges/{challengeId}/leave` | O | `200` | — | `{ status: "DROPPED", currentCount, progressRate }` |

- 경로 · Method · 인증 여부는 명세와 같다. `SecurityConfig`는 바꿀 필요가 없다: GET 두 개는 이미 `permitAll`(✅ `:39`), 나머지는 `anyRequest().authenticated()`(✅ `:71`).
- 일반 회원용 **수정 API는 만들지 않는다** (명세에 없음, R2). 수정은 관리자 `PUT /api/admin/challenges/{id}`(F1320 선택)만.
- `join` 성공 코드: 명세에 코드가 없다. 새 자원이 생기기도(최초) 하고 복구되기도(재참여) 하므로 `200`으로 통일한다. 📝 (`201` 여부는 ❓Q8에 함께)

### 4-3. 개설 입력 검증 · 남용 방지 (R5)

| 필드 | 규칙 | 오류 (`data.field`) |
| :-- | :-- | :-- |
| `title` | 필수, 앞뒤 공백 제거 후 2 ~ 60자 (DB 150자보다 좁게: 카드 2줄) | `400` `title` |
| `description` | 선택, 2,000자 이하 | `400` `description` |
| `goalType` | 생략 시 `SOLVE_COUNT`, 4종 외 값 `400` | `400` `goalType` |
| `category` | 생략 · 빈 값 · `'전체'` → `'전체'`로 저장. 그 밖에는 `math_problems`의 실제 영역 11종 중 하나 (`SELECT DISTINCT category FROM math_problems`, 앱 시작 시 캐시) | `400` `INVALID_CHALLENGE_CATEGORY` `category` |
| `targetCount` | 필수. `SOLVE_COUNT` · `CORRECT_COUNT` 1 ~ 500, `WRONG_RESOLVE` 1 ~ 200, `STUDY_DAYS` 1 ~ 기간 일수 | `400` `INVALID_CHALLENGE_TARGET` `targetCount` |
| `dailyMin` | `STUDY_DAYS`만: 생략 시 1, 1 ~ 20. 다른 유형은 값이 와도 무시하고 `NULL` 저장 | `400` `dailyMin` |
| `maxParticipants` | 선택(`NULL` = 제한 없음), 2 ~ 500 | `400` `maxParticipants` |
| `imageUrl` | 선택, 500자 이하, `https?://`로 시작 (`javascript:` 등 차단) | `400` `imageUrl` |
| `startDate` | 필수, 오늘(KST) ~ 오늘 + 30일 | `400` `INVALID_CHALLENGE_PERIOD` `startDate` |
| `endDate` | 필수, `startDate` 이상, 기간 1 ~ 90일 | `400` `INVALID_CHALLENGE_PERIOD` `endDate` |
| **개설 상한** | 내가 연 챌린지 중 종료 전(`end_date >= 오늘`) 것이 **3개** 이상이면 거절 | `409` `CHALLENGE_CREATE_LIMIT_EXCEEDED` |
| **참여 상한** | 종료 전 챌린지의 `IN_PROGRESS` 참여가 **10개** 이상이면 개설 · 참여 거절 (제출당 집계 비용 상한도 됨) | `409` `CHALLENGE_JOIN_LIMIT_EXCEEDED` |
| 회원 상태 | `SUSPENDED`: JWT 필터가 인증 요청 전체를 `403 SUSPENDED_ACCOUNT`로 막는다 (✅ `JwtAuthenticationFilter.java:50-55`, 테스트 `JwtAuthenticationFilterSuspendedTest`). 탈퇴(`INACTIVE`) 토큰은 무효 처리(✅ `:56-59`). 서비스는 게시글과 같이 `memberService.getActiveMember(memberId)`를 한 번 더 부른다 (✅ `BoardService.java:100`) | `403` / `401` |

- 관리자 공식 챌린지(F1320)는 개설 · 참여 상한을 받지 않는다.
- 상한 수치(3 · 10 · 90일 · 500)는 📝 제안값이다. ❓Q6.

### 4-4. 응답 모델

```jsonc
// ChallengeSummary (목록)
{
  "challengeId": 2, "title": "12월 공식 100문제 챌린지", "category": "전체",
  "goalType": "SOLVE_COUNT", "targetCount": 100, "dailyMin": null,
  "imageUrl": null, "startDate": "2026-12-09", "endDate": "2026-12-30",
  "status": "ongoing",            // 단계 (명세 쿼리 값과 같은 소문자)
  "daysLeft": 16,                 // ongoing: 종료까지, upcoming: 시작까지, ended: 0
  "official": true,
  "creator": { "memberId": 1, "nickname": "수학러버", "withdrawn": false },   // WriterResponse 관례
  "participantCount": 12, "maxParticipants": null,
  "myParticipation": null         // 비로그인 · 미참여는 null
  // 참여 중이면 { "status": "IN_PROGRESS", "displayStatus": "IN_PROGRESS", "currentCount": 8, "progressRate": 8.00 }
}

// ChallengeDetail (상세) = Summary 필드 +
{
  "description": "...", "createdAt": "...",
  "createdByMe": false,
  "myParticipation": {
    "participantId": 7, "status": "IN_PROGRESS", "displayStatus": "IN_PROGRESS",
    "currentCount": 8, "targetCount": 100, "progressRate": 8.00,
    "joinedAt": "...", "countingSince": "...", "completedAt": null,
    "rank": 3,
    "activityDates": ["2026-12-10", "2026-12-12"],   // 원장 activity_date (출석 캘린더)
    "countedToday": 2,                                // 오늘 인정된 단위 수
    "legacyCount": 0                                  // 날짜 없는 레거시 원장(L:n) 수 → "이전 기록 n개" (12-2 ②)
  },
  "ranking": [   // DROPPED 제외, 탈퇴 회원 제외, 상위 50명
    { "rank": 1, "member": { "memberId": 31, "nickname": "...", "withdrawn": false },
      "currentCount": 43, "progressRate": 43.00, "status": "IN_PROGRESS", "displayStatus": "IN_PROGRESS",
      "completedAt": null, "followedByMe": false, "followsMe": false }
  ]
}
```

- 랭킹 정렬: `current_count DESC`, `completed_at ASC`(먼저 완주한 사람이 위, `NULL`은 뒤), `joined_at ASC`. 순위는 `RANK() OVER (ORDER BY current_count DESC, COALESCE(completed_at, '9999-12-31'))`.
- `participantCount` = `IN_PROGRESS` + `COMPLETED` (탈퇴 회원 제외). 정원 판정도 같은 수로 한다.
- `followedByMe` · `followsMe`는 회원 검색 · 팔로우 목록과 같은 의미 → 프론트 `FollowRelationBadge` 재사용.

### 4-5. `PATCH /progress` 해석 논증 (R2)

**해석**: 요청 본문을 읽지 않는다. 서버가 자기 기록(`study_log_detail`, 원장)으로 내 진행도를 **재동기화**하고 결과를 돌려준다. 같은 요청을 여러 번 보내도 결과가 같다(멱등).

| 명세 문구 (`api_spec.md:177`) | 이 해석에서 지켜지는가 | 근거 |
| :-- | :-- | :-- |
| "챌린지 달성 수치 갱신" | ✅ `current_count` · `progress_rate` · `status`를 서버 기록 기준으로 다시 맞춘다 | §5-4 |
| "`currentCount` 증가" | ✅ 값은 **늘거나 그대로**이고 절대 줄지 않는다. 원장은 CASCADE 외에는 지워지지 않고(§3-3), 재동기화는 빠진 단위를 `INSERT IGNORE`로 **추가만** 한다. 누락분이 있으면 증가한다 | 원장 불변식 |
| "`progressRate` 자동 계산" | ✅ 서버가 R1 공식으로 계산. 클라이언트가 값을 보낼 수 없다 | §5-3 |
| "목표 도달 시 `COMPLETED`" | ✅ 재동기화 결과가 목표 이상이면 `COMPLETED` + `completed_at` | §5-4 |
| Method `PATCH` · 인증 O | ✅ 그대로 | — |

**본문을 받지 않는 이유**

1. 명세에 요청 본문이 정의되어 있지 않다. 다른 API는 본문이 있으면 적어 두었다(예: F1301 `Body: {...}`, ✅ `api_spec.md:135`).
2. F1301이 "자동 증가"를 약속한다(✅ `:135`). 수동 증가를 따로 허용하면 같은 활동이 두 번 세지거나(자동 + 수동), 활동 없이 수치를 올릴 수 있어 랭킹 · 완주 뱃지가 무의미해진다.
3. 멱등이라 네트워크 재시도 · 중복 클릭이 안전하다.
4. 자동 반영이 실패했거나(예외로 롤백된 제출은 제외), 참여 전에 만든 기록을 참여 기간 안에서 다시 맞출 쓸모가 있다(예: 같은 날 오전에 참여 → 오전 기록은 `counting_since` 이후만 반영되므로 실제로는 거의 없음). 즉 이 API는 "자동 반영의 안전망"이다.

**위험**: 평가자가 "호출할 때마다 +1"을 기대할 수 있다. ❓Q2. 그 해석을 택해도 원장 유니크 키 때문에 "무엇을 +1 하는지" 단위가 없어 R1과 충돌한다.

**`api_spec.md` §5 변경 예정 문구 (초안)**

```diff
-| F1313   | `PATCH`  | `/api/challenges/{challengeId}/progress` |  O   | 챌린지 달성 수치 갱신 (`currentCount` 증가, `progressRate` 자동 계산, 목표 도달 시 `COMPLETED`)     |
+| F1313   | `PATCH`  | `/api/challenges/{challengeId}/progress` |  O   | 챌린지 달성 수치 갱신 (`currentCount` 증가, `progressRate` 자동 계산, 목표 도달 시 `COMPLETED`). **요청 본문 없음 — 서버가 내 풀이 기록으로 다시 계산(멱등, 값은 줄지 않음)** → `{ challengeId, currentCount, targetCount, progressRate, status, displayStatus, completedAt, addedCount, newlyCompleted }`. 참여하지 않았으면 `404`, 취소(`DROPPED`)했으면 `409` |
```

**§5 표 아래에 추가할 설명 (초안)**

```markdown
> **목표 유형 (`goalType`)**: 생략하면 `SOLVE_COUNT`.
>
> | goalType | 인정 조건 | 같은 것을 두 번 세지 않는 단위 |
> | --- | --- | --- |
> | `SOLVE_COUNT` | 대상 영역 문제 제출 | 문제 |
> | `CORRECT_COUNT` | 대상 영역 문제 정답 제출 | 문제 |
> | `STUDY_DAYS` | 그날(KST) 서로 다른 문제 `dailyMin`개 이상 제출 | 날짜 |
> | `WRONG_RESOLVE` | 오답노트 쌍둥이 극복 성공 | 오답 |
>
> - `category`는 대상 영역 필터입니다. 생략 · 빈 값 · `"전체"`는 전체 영역입니다.
> - 집계 기간은 `max(startDate, 참여 · 재참여 시점)` ~ `endDate`이며, 참여를 취소한 동안의 풀이는 세지 않습니다.
> - `currentCount`는 `targetCount`를 넘지 않고, 도달하면 `COMPLETED`가 됩니다. 저장 상태는 `IN_PROGRESS` / `COMPLETED` / `DROPPED`이며, 기간이 끝났는데 `IN_PROGRESS`이면 응답의 `displayStatus`가 `FAILED`입니다.
> - 목록 추가 파라미터: `goalType`, `joined=true`(내가 참여한 챌린지, 로그인 필요), `myStatus=COMPLETED`, `page`, `size`. 공식 챌린지가 먼저 나옵니다.
> - 참여 취소(`leave`)는 진행도를 남기며, 종료 전이면 다시 참여할 수 있습니다(정원 재확인). 완주한 챌린지는 취소할 수 없습니다.
> - 삭제(`DELETE`)는 개설자만 할 수 있고, 다른 참여자의 기록이 있으면 `409`입니다.
> - F1301 제출 응답에 `challengeUpdates`(이번 제출로 반영된 챌린지 목록)가 추가됩니다.
```

### 4-6. ErrorCode 추가 (변경 예정, 기존 enum 관례)

```java
    // 챌린지
    CHALLENGE_NOT_FOUND(HttpStatus.NOT_FOUND, "챌린지를 찾을 수 없어요."),
    NOT_CHALLENGE_CREATOR(HttpStatus.FORBIDDEN, "본인이 연 챌린지만 삭제할 수 있어요."),
    CHALLENGE_HAS_CONTRIBUTIONS(HttpStatus.CONFLICT,
            "다른 참여자의 기록이 있는 챌린지는 삭제할 수 없어요.", null, true),
    CHALLENGE_PARTICIPANT_NOT_FOUND(HttpStatus.NOT_FOUND, "참여하지 않은 챌린지예요."),
    ALREADY_JOINED_CHALLENGE(HttpStatus.CONFLICT, "이미 참여 중인 챌린지예요."),
    CHALLENGE_ENDED(HttpStatus.CONFLICT, "이미 끝난 챌린지예요."),
    CHALLENGE_FULL(HttpStatus.CONFLICT, "정원이 다 찼어요."),
    CHALLENGE_ALREADY_COMPLETED(HttpStatus.CONFLICT, "이미 완주한 챌린지는 참여를 취소할 수 없어요."),
    CHALLENGE_NOT_IN_PROGRESS(HttpStatus.CONFLICT, "참여를 취소한 챌린지예요. 다시 참여해 주세요."),
    CHALLENGE_CREATE_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "진행 중이거나 시작 전인 챌린지는 3개까지 열 수 있어요."),
    CHALLENGE_JOIN_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "챌린지는 동시에 10개까지 참여할 수 있어요."),
    INVALID_CHALLENGE_CATEGORY(HttpStatus.BAD_REQUEST, "대상 영역을 목록에서 골라 주세요.", "category"),
    INVALID_CHALLENGE_PERIOD(HttpStatus.BAD_REQUEST, "기간을 다시 확인해 주세요.", "endDate"),
    INVALID_CHALLENGE_TARGET(HttpStatus.BAD_REQUEST, "목표 수치를 다시 확인해 주세요.", "targetCount"),
    CHALLENGE_UPDATE_NOT_ALLOWED(HttpStatus.CONFLICT, "시작된 챌린지는 목표를 바꿀 수 없어요."),  // 관리자 수정
```

- `CHALLENGE_HAS_CONTRIBUTIONS`만 `codeExposed = true`: 프론트가 같은 409인 다른 오류와 구분해 "관리자에게 삭제를 요청해 주세요" 안내를 보여 준다. `api_spec.md` 공통 규칙의 `data.code` 목록(✅ `:44`)에 추가.
- 기간 오류는 `new BusinessException(INVALID_CHALLENGE_PERIOD, message, "startDate")`처럼 필드를 바꿔 던진다 (✅ 공통 규칙 `api_spec.md:47`).
- 메시지 말투: 기존 코드는 "~합니다/~해 주세요"가 섞여 있다. 화면에 그대로 나오므로 사용자 선호(해요체)를 따랐다. ❓Q9.

---

## 5. 진행도 반영

### 5-1. 이벤트 방식 vs 직접 호출 (R6)

| 기준 | A. 직접 호출 (같은 트랜잭션) | B. `@EventListener` (동기, 같은 트랜잭션) | C. `@TransactionalEventListener(AFTER_COMMIT)` + `REQUIRES_NEW` / `@Async` |
| :-- | :-- | :-- | :-- |
| 의존 방향 | `study` → `challenge` (서비스 주입) | `study`는 이벤트만 발행, `challenge`가 구독 | B와 같음 |
| 제출 응답에 반영 결과 싣기 (토스트) | ✅ 반환값으로 바로 | △ 리스너 반환값을 못 받음 → 요청 범위 보관함 필요 | ✗ 커밋 후라 응답에 못 실음 |
| 원자성 (제출 ↔ 진행도) | ✅ 함께 커밋 · 롤백 | ✅ | ✗ 제출만 커밋되고 진행도 반영 실패 가능 → 재동기화 필요 |
| 오늘 제출 수(`STUDY_DAYS`) 정확성 | ✅ 방금 넣은 detail이 보인다 | ✅ | ✗ 새 트랜잭션에서는 커밋 전 detail이 안 보인다(커밋 후라 보이긴 하지만 비동기면 순서가 꼬일 수 있다) |
| 장애 격리 | ✗ 챌린지 쪽 예외가 제출까지 롤백 | ✗ 같음 | ✅ |
| 테스트 | Mockito로 호출 검증 쉬움 | 이벤트 발행 검증 | 비동기 대기 필요 |
| 기존 코드 관례 | 서비스 직접 주입 (✅ `WrongNoteService.java:37` `StudyLogService` 주입) | 이벤트 사용처 없음 (✅ `ApplicationEvent`·`EventListener`·`publishEvent` 0건) | 없음 |

📝 **결정: A. 직접 호출, 같은 트랜잭션(`REQUIRED`)**. 제출 응답에 결과를 실어야 하고(토스트), 제출과 진행도가 따로 놀면 "풀었는데 안 올랐어요"가 생긴다. 장애 격리 약점은 쿼리를 단순하게 유지하고(§5-3), `PATCH /progress` 재동기화로 보완한다. 나중에 의존 방향이 문제되면 `study`에 `SubmissionListener` 인터페이스를 두고 `challenge`가 구현하는 방식(B와 비슷한 역전)으로 바꿀 수 있다.

**트랜잭션을 나누지 않는 근거 (요약)**

1. `REQUIRES_NEW`로 나누면 바깥 트랜잭션의 방금 넣은 `study_log_detail`이 안쪽에서 보이지 않아 `STUDY_DAYS` 오늘 제출 수가 1 적게 나온다.
2. 안쪽이 커밋되고 바깥이 롤백되면(예: 이후 단계 예외) "없는 제출"이 진행도에 남는다.
3. 같은 트랜잭션에서 챌린지 예외를 `try/catch`로 삼키는 것도 하지 않는다: `ChallengeProgressService`가 별도 빈의 `@Transactional` 메서드면 예외가 프록시를 지나며 트랜잭션을 rollback-only로 표시해 `UnexpectedRollbackException`이 난다. 예외는 그대로 올려 보낸다.

### 5-2. 호출 지점 (최경환 담당 코드 수정, 합의됨)

| 파일:행 | 지금 | 바꾼 뒤 |
| :-- | :-- | :-- |
| `StudyLogService.java:110` | `studyLogMapper.incrementActiveChallengeProgress(memberId, problem.category());` | `List<ChallengeUpdateResponse> updates = challengeProgressService.onProblemSubmitted(memberId, detail.getDetailId(), problem.problemId(), problem.category(), correct);` → 응답에 `updates` 추가 |
| `WrongNoteService.java:104-109` | 정답이면 `markResolved` + `incrementActiveChallengeProgress(memberId, "오답격파")` (이미 극복했어도) | `int changed = wrongNoteMapper.markResolved(detailId);` (`AND is_resolved = 0` 추가) → `changed == 1`일 때만 `challengeProgressService.onWrongNoteResolved(memberId, detailId, originalProblem.category())` |
| `WrongNoteMapper.xml:116-120` | `UPDATE … SET is_resolved = 1 WHERE detail_id = #{detailId}` | `… WHERE detail_id = #{detailId} AND is_resolved = 0` |
| `StudyLogMapper.xml:92-112`, `StudyLogMapper.java:36-38` | `incrementActiveChallengeProgress` | **삭제** |

```diff
// StudyLogService.submitProblem (변경 예정)
         studyLogMapper.insertDetail(detail);
-        studyLogMapper.incrementActiveChallengeProgress(memberId, problem.category());
+        List<ChallengeUpdateResponse> challengeUpdates = challengeProgressService.onProblemSubmitted(
+                memberId, detail.getDetailId(), problem.problemId(), problem.category(), correct);

         return new ProblemSubmitResponse(
                 detail.getDetailId(), targetLogId, problem.problemId(), detail.getSubmittedAnswer(),
                 problem.answer(), correct, wrongNote, problem.solution(),
-                problem.conceptId(), problem.conceptName()
+                problem.conceptId(), problem.conceptName(), challengeUpdates
         );
```

```diff
// WrongNoteService.verifyWithTwin (변경 예정)
         if (submitResult.correct()) {
-            wrongNoteMapper.markResolved(wrongDetail.getDetailId());
-            studyLogMapper.incrementActiveChallengeProgress(memberId, "오답격파");
+            boolean newlyResolved = wrongNoteMapper.markResolved(wrongDetail.getDetailId()) == 1;
+            if (newlyResolved) {
+                challengeUpdates.addAll(challengeProgressService.onWrongNoteResolved(
+                        memberId, wrongDetail.getDetailId(), originalProblem.category()));
+            }
             resolved = true;
```

(`challengeUpdates`는 `submitResult.challengeUpdates()`로 시작해 극복 반영분을 합친다. 같은 챌린지가 두 번 나오지 않도록 `challengeId` 기준으로 마지막 값만 남긴다.)

### 5-3. 실시간 반영 흐름

```mermaid
sequenceDiagram
    autonumber
    participant FE as 프론트 (ProblemSolveView)
    participant SC as StudyLogController
    participant SS as StudyLogService
    participant CP as ChallengeProgressService
    participant DB as MySQL (한 트랜잭션)

    FE->>SC: POST /api/study-logs/submit
    SC->>SS: submitProblem(memberId, req)
    SS->>DB: INSERT study_log_detail
    SS->>CP: onProblemSubmitted(memberId, detailId, problemId, category, correct)
    CP->>DB: ① 후보 챌린지 잠금 (challenge … FOR SHARE, challenge_id 순)
    CP->>DB: ② 내 참여 행 잠금 (challenge_participant … FOR UPDATE, challenge_id 순)
    loop 대상 챌린지마다
        alt STUDY_DAYS
            CP->>DB: 오늘 [max(00:00, counting_since), 내일 00:00) 서로 다른 문제 수 COUNT
            Note over CP: daily_min 미만이면 건너뜀
        else CORRECT_COUNT && 오답
            Note over CP: 건너뜀
        end
        CP->>DB: ③ INSERT IGNORE challenge_progress_log (participant_id, unit_key, …)
        alt 영향 행 = 1 (새 단위)
            CP->>DB: ④ UPDATE challenge_participant (current_count, progress_rate, status, completed_at)
            opt 이번에 COMPLETED
                CP->>CP: rewardPolicy.onChallengeCompleted(…) (기본: 아무것도 안 함)
            end
        else 영향 행 = 0 (이미 센 단위)
            Note over CP: 증가 없음
        end
    end
    CP-->>SS: List<ChallengeUpdateResponse>
    SS-->>SC: ProblemSubmitResponse(+ challengeUpdates)
    SC-->>FE: 200 → 토스트 "‘12월 공식 100문제’에 1개 반영됐어요 (9/100)"
```

**SQL (변경 예정, `ChallengeProgressMapper.xml`)**

```xml
<!-- ① 대상 챌린지 잠금: 내가 IN_PROGRESS 로 참여 중이고, 오늘이 기간 안이고, 영역이 맞는 챌린지 -->
<!--    하위 쿼리는 잠그지 않는다(MySQL: 바깥 잠금 절은 하위 쿼리 테이블에 적용되지 않음). 잠금 순서: challenge → participant -->
<select id="lockActiveChallenges" resultType="Challenge">
    SELECT c.challenge_id, c.goal_type, c.category, c.target_count, c.daily_min, c.title, c.start_date, c.end_date
    FROM challenge c
    WHERE c.challenge_id IN (SELECT cp.challenge_id FROM challenge_participant cp
                             WHERE cp.member_id = #{memberId} AND cp.status = 'IN_PROGRESS')
      AND #{today} BETWEEN c.start_date AND c.end_date
      AND c.goal_type IN
      <foreach collection="goalTypes" item="t" open="(" separator="," close=")">#{t}</foreach>
      AND (c.category = '전체' OR c.category = #{category})
    ORDER BY c.challenge_id
    FOR SHARE
</select>

<!-- ② 내 참여 행 잠금 (상태를 잠근 뒤 다시 확인) -->
<select id="lockMyParticipations" resultType="ChallengeParticipant">
    SELECT participant_id, challenge_id, current_count, status, counting_since
    FROM challenge_participant
    WHERE member_id = #{memberId} AND status = 'IN_PROGRESS'
      AND challenge_id IN <foreach collection="challengeIds" item="id" open="(" separator="," close=")">#{id}</foreach>
    ORDER BY challenge_id
    FOR UPDATE
</select>

<!-- STUDY_DAYS: 그날 서로 다른 문제 수 (집계 시작 이후만) -->
<select id="countDistinctProblemsOn" resultType="int">
    SELECT COUNT(DISTINCT d.problem_id)
    FROM study_log_detail d
    <if test="category != null">JOIN math_problems p ON p.problem_id = d.problem_id</if>
    WHERE d.member_id = #{memberId}
      AND d.solved_at &gt;= #{from}       <!-- max(오늘 00:00, counting_since) -->
      AND d.solved_at &lt;  #{to}         <!-- 내일 00:00 -->
      <if test="category != null">AND p.category = #{category}</if>
</select>

<!-- ③ 원장: 새 단위면 1, 이미 있으면 0 -->
<insert id="insertProgressIgnore">
    INSERT IGNORE INTO challenge_progress_log (participant_id, unit_key, activity_date, source_detail_id)
    VALUES (#{participantId}, #{unitKey}, #{activityDate}, #{sourceDetailId})
</insert>

<!-- ④ 진행도 반영: 값은 잠근 행을 보고 Java 에서 계산해 넘긴다 (단일 테이블 UPDATE, P5 회피) -->
<update id="updateProgress">
    UPDATE challenge_participant
    SET current_count = #{currentCount},
        progress_rate = #{progressRate},
        status        = #{status},
        completed_at  = #{completedAt}
    WHERE participant_id = #{participantId} AND status = 'IN_PROGRESS'
</update>
```

```java
// ChallengeProgressService 핵심 계산 (변경 예정)
int next = Math.min(p.getCurrentCount() + 1, c.getTargetCount());
BigDecimal rate = BigDecimal.valueOf(next).multiply(HUNDRED)
        .divide(BigDecimal.valueOf(c.getTargetCount()), 2, RoundingMode.HALF_UP);   // = ROUND(LEAST(cnt,target)*100/target, 2)
boolean completed = next >= c.getTargetCount();
mapper.updateProgress(p.getParticipantId(), next, rate,
        completed ? "COMPLETED" : "IN_PROGRESS", completed ? LocalDateTime.now(clock) : null);
```

- `INSERT IGNORE`는 유니크 키 충돌만이 아니라 다른 오류(예: 컬럼 길이 초과)도 경고로 바꾼다. `unit_key`는 서버가 만들고 40자를 넘지 않으므로(최장 `D:yyyy-MM-dd` 12자, `P:`/`W:` + BIGINT 21자) 문제없다. 대안 `INSERT … ON DUPLICATE KEY UPDATE progress_id = progress_id`는 영향 행 수가 0/1/2로 달라 판정이 헷갈려 쓰지 않는다.
- MyBatis `<insert>`는 영향 행 수를 `int`로 돌려준다. MySQL Connector/J 기본값(`useAffectedRows=false`)에서도 `INSERT IGNORE` 충돌은 0을 돌려준다 (⚠️ 구현 시 `ChallengeProgressMapperTest`로 실제 DB에서 확인).
- 대상 유형 필터: 문제 제출은 `SOLVE_COUNT`, `CORRECT_COUNT`(정답일 때만 넣음), `STUDY_DAYS`. 극복은 `WRONG_RESOLVE`만.
- 대상 영역: 제출은 문제의 영역, 극복은 원래 오답 문제의 영역.

### 5-4. 재동기화 (`PATCH /progress`)

```mermaid
sequenceDiagram
    autonumber
    participant FE as 프론트 (ChallengeDetailView)
    participant CS as ChallengeService
    participant CP as ChallengeProgressService
    participant DB as MySQL

    FE->>CS: PATCH /api/challenges/{id}/progress (본문 무시)
    CS->>DB: SELECT challenge … FOR SHARE (없으면 404)
    CS->>DB: SELECT 내 participant … FOR UPDATE (없으면 404)
    alt DROPPED
        CS-->>FE: 409 CHALLENGE_NOT_IN_PROGRESS
    else COMPLETED
        CS-->>FE: 200 현재 값 그대로 (addedCount 0)
    else IN_PROGRESS
        CS->>CP: resync(challenge, participant)
        CP->>DB: INSERT IGNORE … SELECT (현재 활동 구간 백필)
        CP->>DB: SELECT COUNT(*) FROM challenge_progress_log WHERE participant_id = ?
        CP->>DB: UPDATE challenge_participant (LEAST(count, target), rate, status, completed_at)
        CP-->>FE: 200 { currentCount, …, addedCount, newlyCompleted }
    end
```

백필 구간: `from = max(start_date 00:00, counting_since)`, `to = min(end_date + 1일 00:00, 지금)`.

```xml
<!-- SOLVE_COUNT / CORRECT_COUNT 백필 (변경 예정) -->
<insert id="backfillProblemUnits">
    INSERT IGNORE INTO challenge_progress_log (participant_id, unit_key, activity_date, source_detail_id)
    SELECT #{participantId}, CONCAT('P:', d.problem_id), DATE(MIN(d.solved_at)), MIN(d.detail_id)
    FROM study_log_detail d
    <if test="category != null">JOIN math_problems p ON p.problem_id = d.problem_id</if>
    WHERE d.member_id = #{memberId}
      AND d.solved_at &gt;= #{from} AND d.solved_at &lt; #{to}
      <if test="correctOnly">AND d.is_correct = 1</if>
      <if test="category != null">AND p.category = #{category}</if>
    GROUP BY d.problem_id
</insert>

<!-- STUDY_DAYS 백필 -->
<insert id="backfillDayUnits">
    INSERT IGNORE INTO challenge_progress_log (participant_id, unit_key, activity_date, source_detail_id)
    SELECT #{participantId}, CONCAT('D:', DATE(d.solved_at)), DATE(d.solved_at), MIN(d.detail_id)
    FROM study_log_detail d
    <if test="category != null">JOIN math_problems p ON p.problem_id = d.problem_id</if>
    WHERE d.member_id = #{memberId}
      AND d.solved_at &gt;= #{from} AND d.solved_at &lt; #{to}
      <if test="category != null">AND p.category = #{category}</if>
    GROUP BY DATE(d.solved_at)
    HAVING COUNT(DISTINCT d.problem_id) &gt;= #{dailyMin}
</insert>
```

- `WRONG_RESOLVE`는 **백필하지 않는다**: `study_log_detail`에 "언제 극복했는지"가 없다(✅ `schema.sql:169-197`, `is_resolved`만 있음). 극복 시각 없이 백필하면 참여 전 · 취소 중 극복까지 셀 수 있어 R1 · R3을 어긴다. 원장 재집계만 한다. `resolved_at` 컬럼 추가 여부는 ❓Q5.
- 첫날 경계: 구간이 `counting_since`부터라서, 참여 전 같은 날 제출은 `STUDY_DAYS`의 그날 수에 들어가지 않는다(📝 "참여 시점부터"를 엄격히 적용).
- `BigDecimal` 계산 · 단일 테이블 UPDATE는 §5-3과 같다.

### 5-5. 동시성 · 잠금 순서 (R4)

**모든 쓰기 경로의 잠금 순서: `challenge` → `challenge_participant` → `challenge_progress_log`** (각 단계 안에서는 `challenge_id` 오름차순).

| 경로 | `challenge` | `challenge_participant` | 원장 | 비고 |
| :-- | :-- | :-- | :-- | :-- |
| 실시간 반영 (제출 · 극복) | `FOR SHARE` (대상들) | 내 행 `FOR UPDATE` | `INSERT IGNORE` | 공유 잠금이라 같은 챌린지의 다른 회원 제출끼리는 막지 않는다 |
| 재동기화 (`PATCH`) | `FOR SHARE` | 내 행 `FOR UPDATE` | `INSERT IGNORE … SELECT` | |
| 참여 · 재참여 | `FOR UPDATE` | 내 행 `INSERT` / `UPDATE` | — | 정원 확인을 직렬화 |
| 참여 취소 | `FOR SHARE` | 내 행 `FOR UPDATE` | — | |
| 삭제 (개설자) | `FOR UPDATE` | 전체 행 `FOR UPDATE` (기여 확인) | CASCADE | |
| 관리자 강제 삭제 · 수정 | `FOR UPDATE` | (CASCADE) | CASCADE | |

**경합 시나리오**

| 시나리오 | 결과 |
| :-- | :-- |
| 같은 회원이 두 탭에서 같은 문제를 동시에 제출 | 둘 다 내 참여 행 `FOR UPDATE`에서 줄 선다. 먼저 끝난 쪽이 `P:문제` 원장을 넣고 +1, 뒤쪽은 `INSERT IGNORE` 0행 → 증가 없음. **+1만** |
| 같은 회원이 다른 문제를 동시에 제출 | 직렬화되어 둘 다 +1. `current_count`는 잠근 값 기준이라 잃어버리는 갱신 없음 |
| 다른 회원들이 같은 챌린지에 동시에 제출 | `challenge` 공유 잠금끼리 호환 → 병렬 |
| 개설자 삭제 ↔ 참여자 제출 | 삭제가 먼저 `X` 잠금을 잡으면 제출은 ①에서 기다렸다가, 삭제 커밋 뒤 행이 사라져 대상 0개. 제출이 먼저 `S` 잠금을 잡으면 삭제가 기다렸다가 기여(`current_count > 0`)를 보고 `409`. **교착 없음**(같은 순서) |
| 참여 ↔ 참여 (정원 1자리 남음) | `challenge FOR UPDATE`로 직렬화 → 뒤쪽은 `409 CHALLENGE_FULL` |
| 취소 ↔ 제출 (같은 회원) | 내 행 `FOR UPDATE`로 직렬화. 취소가 먼저면 제출은 ②에서 `status='IN_PROGRESS'` 조건에 걸려 빠진다 |

> ① 단계를 `challenge`와 `challenge_participant`를 JOIN한 **한 문장**으로 잠그면 MySQL이 어느 테이블을 먼저 읽을지(=먼저 잠글지) 실행 계획에 달려 순서를 보장할 수 없다. 그래서 두 문장으로 나눴다.

### 5-6. `ProblemSubmitResponse` 선택 필드 (R6)

📝 **추가한다**: `List<ChallengeUpdateResponse> challengeUpdates` (반영된 것이 없으면 빈 배열, `null` 아님).

```java
public record ChallengeUpdateResponse(
        Long challengeId, String title, String goalType,
        int currentCount, int targetCount, BigDecimal progressRate,
        boolean newlyCompleted) { }
```

| 응답 | 변경 | 영향 |
| :-- | :-- | :-- |
| `ProblemSubmitResponse` (F1301) | 마지막에 `challengeUpdates` 추가 | JSON 필드 추가 → 하위 호환. 생성자 호출처 1곳(✅ `StudyLogService.java:112`, 테스트 없음) |
| `DiagnosticSubmitResponse.results[]` | 위 레코드를 그대로 담으므로 자동 포함 | 진단 화면은 무시해도 됨 (또는 마지막에 한 번 토스트) |
| `WrongNoteVerifyResponse` | `challengeUpdates` 추가 (쌍둥이 제출 반영 + 극복 반영 합침) | 생성자 호출처 1곳(`WrongNoteService.java:115`) |

### 5-7. 레거시 더미 행 처리 (R6)

| 대안 | 재동기화 후 값 | 장단점 |
| :-- | :-- | :-- |
| ① 그대로 두고 재동기화 = 원장 수 | 8 → **0**, 5 → **0** (✅ §0-2 P8 조회) | 값이 줄어 R2 "증가" 위반 ✗ |
| ② 재동기화 = `GREATEST(current_count, 원장 수)` | 유지 | 불변식(`current_count = 원장 수`)이 깨지고, 과다 집계 버그를 영원히 가린다 ✗ |
| ③ `legacy_count` 컬럼 추가 | 유지 | 컬럼 하나가 이관만을 위해 남는다 △ |
| ④ **원장에 `L:1 … L:n` 기준 행 삽입** (`006` 7단계) | 유지 | 불변식 유지, 추가 컬럼 없음, 삭제 판정(기여 > 0)도 그대로. 출석 캘린더에는 날짜가 없어 표시 안 됨 ✓ |

📝 **④ 채택**. 이후 `dummy_data.sql`은 원장과 맞는 값만 넣는다(§3-6). 이관 대상은 "원장에 실제 단위 행이 하나도 없는 참여"로 한정해 재실행해도 늘지 않는다.

### 5-8. `STUDY_DAYS` 계산 · 인덱스 점검

| 쿼리 | 사용 인덱스 | 판단 |
| :-- | :-- | :-- |
| 그날 서로 다른 문제 수 (`member_id = ? AND solved_at` 범위) | `idx_detail_member_solved (member_id, solved_at)` ✅ `schema.sql:185` | 충분. 하루치 행만 읽는다. 로컬 `EXPLAIN`은 데이터가 68행이라 `idx_detail_member_wrong`을 골랐다(✅) — 데이터가 적을 때의 비용 판단이며 문제 아님 |
| 영역 필터 JOIN `math_problems` | PK | 충분 |
| 백필 `GROUP BY DATE(solved_at)` | 같은 인덱스 범위 + 정렬(filesort) | 최대 90일 × 1명이라 문제없음 |
| 대상 챌린지 찾기 (`member_id`, `status`) | `idx_cp_member_status` (신규) | 제출마다 실행되므로 추가 |
| 출석 캘린더 (`participant_id`, `activity_date`) | `idx_progress_activity` (신규) | |
| 목록 (`is_official DESC`, 단계별 날짜 정렬) | `idx_challenge_list` (신규) | 챌린지 수가 적어 체감 차이는 작다 ⚠️ |

📝 `study_log_detail`(최경환 담당 테이블)에는 인덱스를 추가하지 않는다. 데이터가 커지면 `(member_id, solved_at, problem_id)` 커버링 인덱스를 검토한다.

### 5-9. 완료 훅

`newlyCompleted`가 참이면 같은 트랜잭션에서 `ChallengeRewardPolicy.onChallengeCompleted(ChallengeCompletion)`를 부른다. 기본 구현 `NoRewardPolicy`는 아무것도 하지 않는다(§7-4).

---

## 6. 참여 · 재참여 · 취소 · 삭제 규칙표

### 6-1. 참여 (`POST /join`)

| 현재 내 참여 | 챌린지 단계 | 정원 | 결과 |
| :-- | :-- | :-- | :-- |
| 없음 | `UPCOMING` · `ONGOING` | 여유 | `INSERT` (`IN_PROGRESS`, `joined_at = counting_since = 지금`) → `200 { rejoined: false }` |
| 없음 | `ENDED` | — | `409 CHALLENGE_ENDED` |
| 없음 / `DROPPED` | 진행 · 예정 | 꽉 참 | `409 CHALLENGE_FULL` |
| `IN_PROGRESS` · `COMPLETED` | 모두 | — | `409 ALREADY_JOINED_CHALLENGE` |
| `DROPPED` | `UPCOMING` · `ONGOING` | 여유 | **같은 행 복구**: `status = IN_PROGRESS`, `counting_since = 지금`, `dropped_at = NULL`, `current_count` 유지 → `200 { rejoined: true }` |
| `DROPPED` | `ENDED` | — | `409 CHALLENGE_ENDED` |
| (아무 상태) | — | — | 동시 참여 10개 초과 → `409 CHALLENGE_JOIN_LIMIT_EXCEEDED` |
| 챌린지 없음 | — | — | `404 CHALLENGE_NOT_FOUND` |

- 판정 순서: 존재(404) → 종료(409) → 내 상태(409) → 참여 상한(409) → 정원(409).
- 정원 계산 = `IN_PROGRESS` + `COMPLETED` (탈퇴 회원 제외). 재참여하는 나 자신은 아직 `DROPPED`라 계산에 없다.
- 예정 챌린지에 참여하면 집계는 `start_date`부터(`max(start_date, counting_since)`).

### 6-2. 참여 취소 (`DELETE /leave`)

| 현재 내 참여 | 챌린지 단계 | 결과 |
| :-- | :-- | :-- |
| 없음 | — | `404 CHALLENGE_PARTICIPANT_NOT_FOUND` |
| `IN_PROGRESS` | `UPCOMING` · `ONGOING` | `DROPPED`, `dropped_at = 지금`, 진행도 · 원장 보존 → `200` |
| `IN_PROGRESS` | `ENDED` | `409 CHALLENGE_ENDED` (끝난 기록은 `FAILED`로 남긴다) |
| `COMPLETED` | 모두 | `409 CHALLENGE_ALREADY_COMPLETED` |
| `DROPPED` | 모두 | `409 CHALLENGE_NOT_IN_PROGRESS` |
| 개설자 본인 | — | 일반 참여자와 같다 (❓Q3). 개설자 권한(삭제)은 그대로 |

### 6-3. 진행도 재동기화 (`PATCH /progress`)

| 현재 내 참여 | 결과 |
| :-- | :-- |
| 없음 | `404 CHALLENGE_PARTICIPANT_NOT_FOUND` |
| `IN_PROGRESS` | 재동기화 → `200` (종료 후에도 기간 안 기록만 반영되므로 허용) |
| `COMPLETED` | `200` 현재 값 (`addedCount = 0`) |
| `DROPPED` | `409 CHALLENGE_NOT_IN_PROGRESS` |

### 6-4. 삭제 (`DELETE /{challengeId}`)

| 요청자 | 다른 참여자 기여 (`current_count > 0`, `DROPPED` 포함, 개설자 본인 제외) | 결과 |
| :-- | :-- | :-- |
| 개설자 | 없음 | `DELETE challenge` → 참여 행 · 원장 CASCADE → `200` |
| 개설자 | 있음 | `409 CHALLENGE_HAS_CONTRIBUTIONS` (`data.code` 노출) |
| 다른 회원 | — | `403 NOT_CHALLENGE_CREATOR` |
| 비로그인 | — | `401` (보안 설정) |
| — | 챌린지 없음 | `404` |
| 관리자 (`DELETE /api/admin/challenges/{id}`) | 무관 | 강제 삭제 (§9) |

```sql
-- 삭제 순서 (변경 예정): 잠금 순서 challenge → participant
SELECT challenge_id, creator_id FROM challenge WHERE challenge_id = #{id} FOR UPDATE;
SELECT COUNT(*) FROM challenge_participant
 WHERE challenge_id = #{id} AND member_id <> #{creatorId} AND current_count > 0
 FOR UPDATE;   -- 참여 행을 잠가 판정 후 새 기여가 끼어들지 못하게 한다
DELETE FROM challenge WHERE challenge_id = #{id};   -- participant · progress_log CASCADE
```

- 판정 순서: 존재(404) → 개설자(403) → 기여(409).
- `COUNT(*) … FOR UPDATE`는 조건에 맞는 행뿐 아니라 훑은 인덱스 범위(`uk_challenge_member`의 `challenge_id = ?`)를 잠근다 → 그 사이 새 참여 `INSERT`도 막힌다(갭 잠금, REPEATABLE READ 기준). 참여 경로가 `challenge FOR UPDATE`를 먼저 잡으므로 이것 없이도 막히지만 이중 방어다.

### 6-5. 회원 탈퇴 · 정지와의 관계

| 상황 | 현재 동작 | 챌린지 영향 | 근거 |
| :-- | :-- | :-- | :-- |
| 회원 탈퇴 | **소프트 삭제** (`status = INACTIVE`), 행이 지워지지 않음 | FK CASCADE는 **일어나지 않는다**. 참여 행은 남고, 개설한 챌린지도 남는다 | ✅ `MemberService.java:157-159` |
| 탈퇴 회원 표시 | — | 랭킹 · 참여 수에서 제외, 개설자는 "탈퇴한 회원"(`withdrawn: true`) | 📝 게시글 작성자 관례 (✅ `WriterResponse.java`) |
| 탈퇴 회원이 연 챌린지 삭제 | 개설자가 로그인할 수 없으므로 관리자만 가능 | ❓Q4 | |
| 계정 복구 | `ACTIVE`로 돌아옴 | 참여 행이 그대로 다시 보인다 (집계는 `IN_PROGRESS`였다면 계속, 탈퇴 기간 활동은 어차피 없음) | |
| 회원 하드 삭제 | API 없음 ("회원 영구 삭제 API는 두지 않습니다") | DB에서 직접 지우면 개설 챌린지 · 참여 · 원장이 CASCADE로 사라진다 | ✅ `api_spec.md` 8-1 관리자 보호 규칙 |
| 정지(`SUSPENDED`) | 인증 요청 전부 `403` | 제출을 못 하므로 진행도도 안 오름. 랭킹에는 남긴다(해제되면 이어서) 📝 | ✅ `JwtAuthenticationFilter.java:50-55` |

---

## 7. 뱃지 (완주 보상)

### 7-1. 현재 뱃지 구조 (✅ `utils/badges.js`)

- `computeBadgeSystem({ overview, studyLogs, trails, reports, ragTutorCount, isPro })` (✅ `:187-194`)이 프론트에서 모두 계산한다. 서버 저장 없음.
- 일반 뱃지 **27개** (`generalBadges`, ✅ `:217-637`, `id:` 27건) + 영역 마스터 뱃지 = 보유 영역 수(최대 11, ✅ `:639`, DB 영역 11종) → **최대 38종**. 파일 머리 주석 "일반 성취 뱃지 24종"(✅ `:3`)은 이미 실제와 다르다.
- 그룹: `HABIT` · `CLINIC` · `AI_TRAIL` · `DOMAIN` (✅ `:14-20`). 티어 점수 → 학습자 칭호.

### 7-2. 추가할 챌린지 뱃지 (변경 예정)

| id | 그룹 | 티어 | 이름 | 조건 | 진행 표시 |
| :-- | :-- | :-- | :-- | :-- | :-- |
| `challenge-1` | `CHALLENGE` | BRONZE | 첫 완주 | 챌린지 1개 완주 | `n / 1개` |
| `challenge-3` | `CHALLENGE` | SILVER | 꾸준함의 증명 | 3개 완주 | `n / 3개` |
| `challenge-10` | `CHALLENGE` | GOLD | 챌린지 마스터 | 10개 완주 | `n / 10개` |
| `challenge-official` | `CHALLENGE` | GOLD | 공식 챌린지 완주자 | 공식 챌린지 1개 완주 | `n / 1개` |

```js
// badges.js (변경 예정 스니펫)
export const BADGE_CATEGORIES = [
  { key: 'ALL', label: '전체' },
  { key: 'HABIT', label: '풀이·습관' },
  { key: 'CLINIC', label: '오답·Vision' },
  { key: 'AI_TRAIL', label: 'AI·트레일' },
  { key: 'CHALLENGE', label: '챌린지' },
  { key: 'DOMAIN', label: '영역·개념 마스터' },
]

export function computeBadgeSystem({
  overview, studyLogs = [], trails = [], reports = [], ragTutorCount = 0, isPro = false,
  challengeStats = { completedCount: 0, officialCompletedCount: 0 },   // 추가 (생략해도 동작)
}) {
  // ...
  const done = Number(challengeStats.completedCount || 0)
  const officialDone = Number(challengeStats.officialCompletedCount || 0)
  const generalBadges = [
    // ... 기존 27개
    {
      id: 'challenge-1', group: 'CHALLENGE', icon: '🏁', tone: 'emerald', tier: 'BRONZE',
      title: '첫 완주', shortTitle: '첫 완주', desc: '학습 챌린지 1개 완주하기',
      unlocked: done >= 1, progressPct: pct(done, 1), progressText: `${Math.min(done, 1)} / 1개`,
      to: { name: 'challenges' }, cta: '챌린지 둘러보기',
    },
    // challenge-3, challenge-10, challenge-official 같은 모양
  ]
```

### 7-3. 데이터 얻기 (새 엔드포인트 없음)

| 값 | 호출 | 비고 |
| :-- | :-- | :-- |
| `completedCount` | `GET /api/challenges?joined=true&myStatus=COMPLETED&size=100` → `totalElements` | 기존 목록 API의 추가 파라미터 (R2 하위 호환 추가) |
| `officialCompletedCount` | 같은 응답의 `content.filter(c => c.official).length` | 완주 100개를 넘으면 공식 수가 덜 세질 수 있다 (실제로는 거의 없음 ⚠️) |
| 호출 위치 | `DashboardView.vue`가 기존 `Promise.all`에 추가, `computeBadgeSystem({ …, challengeStats })` (✅ `:59-68`) | 실패해도 대시보드는 뜨도록 `catch` → 0 |

- **챌린지가 삭제되면 그 완주 뱃지도 사라진다**(계산형이라서). 개설자 삭제는 다른 참여자 기여가 있으면 막히고(§6-4), 완주자는 기여가 있으므로 개설자 단독 삭제로 남의 뱃지를 지울 수 없다. 관리자 강제 삭제는 지운다 → ❓Q11.

### 7-4. "38종" 표기 갱신 대상

새 뱃지 4개 → 일반 31 + 영역 최대 11 = **최대 42종**.

| 파일:행 | 지금 | 바꿀 값 |
| :-- | :-- | :-- |
| `docs/api_spec.md:164` | "38종 성취 뱃지 집계", 데이터 출처 목록 | "42종", 출처에 `GET /api/challenges?joined=true&myStatus=COMPLETED` 추가 |
| `README.md:10` | "38종 성취 뱃지" | "42종" |
| `README.md:30` | "38종 성취·영역 마스터 뱃지" | "42종", 탭 설명에 챌린지 뱃지 |
| `README.md:85` | "(학습 잔디·38종 뱃지)" | ❓ 최경환 담당 행이라 문구 합의 필요 (Q12) |
| `README.md:151` | 회고 문장 "38종 성취 뱃지" | 회고 원문이므로 바꾸지 않는 것을 권장 (Q12) |
| `frontend/src/utils/badges.js:3` | "일반 성취 뱃지 24종" (이미 틀림) | "일반 성취 뱃지 31종 (… · 챌린지)" |
| 화면 | `AchievementBadgesCard.vue:55`는 `totalCount`를 계산해서 보여 준다 | 수정 불필요 ✅ |

### 7-5. 확장 훅과 나중에 보상을 붙일 때

```java
/** 챌린지 완주 시 부르는 확장 지점. 지금은 뱃지(프론트 계산)만 주므로 기본 구현은 아무것도 하지 않는다. */
public interface ChallengeRewardPolicy {
    void onChallengeCompleted(ChallengeCompletion completion);   // participantId, challengeId, memberId, official, completedAt
}

@Component
class NoRewardPolicy implements ChallengeRewardPolicy {
    @Override public void onChallengeCompleted(ChallengeCompletion completion) { }
}
```

| 나중에 크레딧 · PRO 일수 등을 줄 때 고려사항 | 설계상 대비 |
| :-- | :-- |
| 한 번만 지급 (멱등) | 완료 전이는 `status = 'IN_PROGRESS'` 조건의 UPDATE가 1행일 때만 일어나고, `COMPLETED`는 취소 · 재참여가 안 되므로 두 번 완주할 수 없다. 지급 원장(`challenge_reward`, `UNIQUE(participant_id)`)을 따로 두는 것을 권장 |
| 남용 (쉬운 챌린지를 직접 열고 완주) | 보상은 `is_official = 1`에만. 일반 챌린지는 뱃지만 |
| 결제와 섞임 | 보상 크레딧은 환불 회수 계산(`PAYMENT_CANCEL_NOT_ALLOWED`)과 분리해야 한다 (✅ `ErrorCode.java:127` 크레딧 사용 시 취소 불가 규칙) |
| 트랜잭션 | 내부 지급은 같은 트랜잭션, 외부 연동(알림 등)은 `AFTER_COMMIT` |
| 챌린지 삭제 · 데이터 수정 | 지급 후 삭제 시 회수 여부 정책 필요. 관리자 수정으로 목표를 낮추면 일괄 완주 → 수정 API가 목표 변경을 막는 이유(§9) |

---

## 8. 프론트엔드

### 8-1. 파일 구성 (변경 예정)

| 파일 | 내용 |
| :-- | :-- |
| `api/challenge.js` | `getChallenges(params)`, `getChallenge(id)`, `createChallenge(body)`, `deleteChallenge(id)`, `joinChallenge(id)`, `syncChallengeProgress(id)`, `leaveChallenge(id)` (JSDoc, `api/follow.js` 관례) |
| `views/challenge/ChallengeListView.vue` | placeholder 교체 |
| `views/challenge/ChallengeDetailView.vue` | 신규 |
| `views/challenge/ChallengeFormView.vue` | 신규 (개설만, 수정 화면 없음) |
| `components/challenge/ChallengeCard.vue` | 목록 카드 |
| `components/challenge/ChallengeProgressBar.vue` | 진행 막대 + `n / 목표` |
| `components/challenge/ChallengeAttendanceCalendar.vue` | 기간 달력 |
| `components/challenge/ChallengeRanking.vue` | 랭킹 (`FollowRelationBadge` 재사용) |
| `components/challenge/GoalTypeBadge.vue` | 유형 배지 (아이콘 · 색) |
| `utils/challenge.js` | 유형 · 상태 라벨, 목표 문장 만들기, D-day |
| `stores/toast.js` + `components/common/AppToast.vue` | **신규 공통 토스트** (지금 없음 ✅). `App.vue`에 한 번 마운트 |

### 8-2. 라우트 · 가드

```diff
     // 챌린지 (김영효)
     {
       path: '/challenges',
       name: 'challenges',
       component: () => import('@/views/challenge/ChallengeListView.vue'),
     },
+    {
+      path: '/challenges/new',
+      name: 'challenge-new',
+      component: () => import('@/views/challenge/ChallengeFormView.vue'),
+      meta: { requiresAuth: true },
+    },
+    {
+      path: '/challenges/:challengeId(\\d+)',
+      name: 'challenge-detail',
+      component: () => import('@/views/challenge/ChallengeDetailView.vue'),
+    },
```

- 가드는 기존 `requiresAuth` 처리(✅ `router/index.js:177-191`)를 그대로 쓴다. `/challenges/new`를 비로그인으로 열면 로그인 후 돌아온다(`redirect`).
- 목록 · 상세는 공개. "내 챌린지" 탭 · 참여 버튼은 비로그인이면 로그인 화면으로 보낸다(게시판 "팔로잉" 탭 관례, ✅ `BoardListView.vue:26`).
- 수정 라우트는 만들지 않는다.

### 8-3. 목록 `/challenges`

```text
┌───────────────────────────────────────────────────────────┐
│ 학습 습관 챌린지                         [+ 챌린지 열기]   │
│ 함께 정한 목표를 꾸준히 채워 봐요.                         │
├───────────────────────────────────────────────────────────┤
│ [진행 중] [시작 전] [끝난 챌린지] [내 챌린지]   ← 탭       │
│ 영역 [모든 영역 ▾]   유형 (전체)(문제 풀기)(정답)(출석)(오답) │
├───────────────────────────────────────────────────────────┤
│ ★ 공식  12월 공식 100문제 챌린지          D-16 · 12명     │
│        📝 문제 풀기 · 전체 영역 · 서로 다른 문제 100개     │
│        ███████░░░░░░░ 내 진행 8 / 100 (8%)               │
├───────────────────────────────────────────────────────────┤
│ 기하 정답 20개 모으기                      D-14 · 3/10명  │
│        ✅ 정답 맞히기 · 기하 · 20개                         │
├───────────────────────────────────────────────────────────┤
│                    ‹ 1 2 3 ›   (AppPagination)            │
└───────────────────────────────────────────────────────────┘
```

| 요소 | 동작 |
| :-- | :-- |
| 탭 | `status=ongoing`(기본) · `upcoming` · `ended` · 내 챌린지(`joined=true`, 상태 무관). URL 쿼리와 동기화(게시판 관례, ✅ `BoardListView.vue:20-27`, `:67-71`) |
| 필터 | 영역 셀렉트(전체 + 11종, 하드코딩하지 않고 상수 파일 1곳), 유형 칩 |
| 정렬 | 서버: 공식 먼저 → 진행 중은 종료 임박순, 시작 전은 시작 임박순, 끝난 것은 최근 종료순 |
| 카드 | 공식 배지, 유형 배지, 목표 문장, D-day(`D-16`/`3일 뒤 시작`/`끝났어요`), 참여 수(정원 있으면 `n/max`), 내 진행 막대(참여 시), `displayStatus` 배지 |
| 빈 상태 | 진행 중: "지금 진행 중인 챌린지가 없어요. 첫 챌린지를 열어 볼까요?" / 내 챌린지: "아직 참여한 챌린지가 없어요." |
| 오류 | `getErrorMessage` (✅ `utils/error.js`) |

### 8-4. 상세 `/challenges/:id`

| 영역 | 내용 |
| :-- | :-- |
| 헤더 | 이미지(없으면 유형별 그라데이션), 제목, 공식 배지, 단계 배지, 기간, 개설자(`WriterLink`), 참여 수 |
| 목표 설명 | 유형별 문장: "기하 영역에서 **서로 다른 문제** 20개를 맞혀요. 같은 문제를 다시 맞혀도 한 번만 세요." / 출석: "하루에 서로 다른 문제 3개 이상 풀면 출석으로 인정돼요." / 오답: "오답노트에서 쌍둥이 문제로 극복하면 1개씩 올라가요." + "참여한 뒤의 기록만 세요." |
| 내 진행 | 진행 막대, `n / 목표`, 순위, `displayStatus` 문구(§2-4), "오늘 n개 반영됐어요" |
| 출석 캘린더 | `startDate ~ endDate` 격자. `activityDates`에 있는 날 칠함, 오늘 테두리, 집계 시작 전 날은 흐리게. `STUDY_DAYS`는 "출석", 다른 유형은 "활동한 날"로 표기. 레거시 진행분(날짜 없음)은 "이전 기록 n개"로 따로 표시 |
| 랭킹 | 상위 50명: 순위, 닉네임(프로필 링크), `FollowRelationBadge`, 진행 막대, 완주 표시. 내 행 강조 |
| 버튼 | 비로그인: [로그인하고 참여하기] / 미참여: [참여하기] / `DROPPED`: [다시 참여하기] / `IN_PROGRESS`: [진행도 새로고침](PATCH) · [참여 취소](확인 모달) / 개설자: [챌린지 삭제](확인 모달). 종료되면 참여 · 취소 버튼 숨김. 정원 꽉 차면 [정원이 다 찼어요] 비활성 |
| 확인 모달 (`AppModal`) | 취소: "참여를 취소해도 지금까지 기록은 남아요. 끝나기 전이라면 다시 참여할 수 있어요." / 삭제: "삭제하면 되돌릴 수 없어요." |
| 409 처리 | `CHALLENGE_HAS_CONTRIBUTIONS`: "다른 참여자의 기록이 있어 삭제할 수 없어요. 꼭 지워야 한다면 관리자에게 문의해 주세요." 그 밖의 409는 서버 메시지 |
| 404 | `NotFoundView`와 같은 안내 + 목록으로 |

### 8-5. 개설 폼 `/challenges/new`

| 필드 | UI | 검증 (서버와 같게, §4-3) |
| :-- | :-- | :-- |
| 목표 유형 | 카드형 라디오 4개 + 한 줄 설명 | 필수 |
| 대상 영역 | 셀렉트 (전체 + 11종) | |
| 목표 수치 | 숫자 + 단위(문제 / 개 / 일) | 유형별 범위, `STUDY_DAYS`는 기간 일수 이하 |
| 하루 기준 | `STUDY_DAYS`일 때만 표시 (1 ~ 20) | |
| 기간 | 시작 · 종료 날짜 (`min` = 오늘 KST, 최대 90일) | |
| 정원 | "제한 없음" 체크 또는 2 ~ 500 | |
| 제목 · 설명 · 이미지 URL | 글자 수 카운터 | |
| 미리보기 | 오른쪽(모바일은 아래)에 `ChallengeCard` 미리보기 | |

- 제출 성공 → 상세로 이동 + 토스트 "챌린지를 열었어요. 나도 자동으로 참여했어요!"
- 작성 중 이탈 경고: `BoardFormView`의 `onBeforeRouteLeave` 관례(✅ `BoardFormView.vue:128`).
- 서버 `data.field` 오류는 해당 입력란 아래에 표시(✅ `FormField` 관례).

### 8-6. 토스트 · 홈 · 대시보드 연동

| 위치 | 변경 |
| :-- | :-- |
| `ProblemSolveView.vue` (✅ `:228` `submitProblem`) | 응답 `challengeUpdates`마다 토스트: "‘{title}’에 1개 반영됐어요 ({n}/{목표})", `newlyCompleted`면 "🎉 ‘{title}’ 챌린지를 완주했어요!" (완주는 하나로 묶어 강조) |
| `WrongNoteDetailView.vue` (쌍둥이 극복) | 같은 토스트 (`verifyWrongNote` 응답) |
| `DiagnosticView.vue` | 결과 화면 진입 시 합쳐서 한 번 ("챌린지 2개에 반영됐어요") |
| `HomeView.vue:283-294` 배너 | 로그인 시 "참여 중인 챌린지 n개 · 가장 가까운 목표 8/100" (`joined=true&status=ongoing&size=3`), 비로그인은 지금 문구를 "서로 다른 문제를 풀 때마다 … 올라가요"로 다듬기 |
| `DashboardView.vue` | 챌린지 통계 호출 추가(§7-3), 요약 탭에 "참여 중인 챌린지" 미니 카드(선택) |
| `AppHeader` · `AppFooter` | 이미 `challenges` 링크 있음 (✅ `AppHeader.vue:22`, `:38`) — 변경 없음 |

---

## 9. 관리자 (F1320, 우선순위 `선택`)

| API | 동작 | 규칙 |
| :-- | :-- | :-- |
| `POST /api/admin/challenges` | 공식 챌린지 개설 (`is_official = 1`) → `201` | 본문은 일반 개설과 같다(명세). 개설 · 참여 상한 없음. **관리자는 자동 참여하지 않는다** 📝 (학습자가 아니므로, ❓Q13) |
| `PUT /api/admin/challenges/{id}` | 수정 (개설자와 무관) | 시작 전: 모든 필드. 시작 후: `title`, `description`, `imageUrl`, `endDate`(연장만), `maxParticipants`(현재 인원 이상) → 그 밖(`goalType`, `category`, `targetCount`, `dailyMin`, `startDate`)을 바꾸면 `409 CHALLENGE_UPDATE_NOT_ALLOWED`. 목표가 바뀌면 이미 쌓인 원장의 뜻이 달라지기 때문 |
| `DELETE /api/admin/challenges/{id}` | 강제 삭제 (참여 · 원장 CASCADE) | 기여 제한 없음 (R4). `challenge FOR UPDATE` 후 삭제 |

- 패키지: 기존 관례대로 `domain/admin/{controller,service,mapper}`에 `AdminChallengeController` 등을 둔다 (✅ `AdminBoardController` 관례). `/api/admin/**`는 이미 `hasRole("ADMIN")` (✅ `SecurityConfig.java:70`).
- 화면: 관리자 화면은 `AdminBoardListView`만 있다(✅). 챌린지 관리 화면은 이번 범위 밖으로 두고, 공식 챌린지는 우선 API · `dummy_data.sql`로 만든다(❓Q13).
- 감사 기록(누가 강제 삭제했는지)은 현재 관리자 기능에도 없다 → 범위 밖.

---

## 10. 테스트 계획

> 기존 테스트 관례(✅ `backend/src/test`): DB 없이 Mapper XML을 파싱해 SQL을 검사하는 테스트(`BoardMapperFollowingFeedTest`), Mockito 서비스 단위 테스트(`FollowServiceTest`, `AdminMemberServiceTest`). 동시성 · `INSERT IGNORE` 영향 행 수처럼 **실제 DB가 필요한 것**은 로컬 `resolve_db`에 대해 API 호출 검증 스크립트(curl + `mysql` SELECT)로 확인한다(todoList의 "API 호출 검증 n건" 방식).
>
> 📝 지시서 원문의 "필수 테스트 케이스"와 대조해 빠진 항목(T-P23 ~ T-P25, T-S9, T-D8, T-L6)을 추가했다 (Q14 확정).

### 10-1. 진행도 반영 (R1 · R6)

| ID | 시나리오 | 기대 결과 | 종류 |
| :-- | :-- | :-- | :-- |
| T-P1 | `SOLVE_COUNT` 참여 중 문제 A 제출 | +1, 원장 `P:A`, 응답 `challengeUpdates` 1건 | 서비스 단위 + API |
| T-P2 | 같은 문제 A 다시 제출 (정답/오답 무관) | 증가 없음, `challengeUpdates` 빈 배열 | 서비스 + API |
| T-P3 | `CORRECT_COUNT`: A 오답 → A 정답 | 오답 때 0, 정답 때 +1 | 서비스 |
| T-P4 | `CORRECT_COUNT`: A 정답 두 번 | +1만 | 서비스 |
| T-P5 | `STUDY_DAYS(daily_min=3)`: 같은 날 서로 다른 문제 2개 | 증가 없음 | 서비스 + API |
| T-P6 | 이어서 3번째 서로 다른 문제 | +1 (`D:오늘`) | 서비스 + API |
| T-P7 | 4번째 문제 / 같은 문제 반복으로 3개 채우기 | 4번째 증가 없음, 같은 문제 반복은 1개로 셈 | 서비스 |
| T-P8 | `STUDY_DAYS` 자정 경계 (23:59:59 → 00:00:00 KST, `Clock` 고정) | 다른 날로 집계 | 서비스 (`Clock` 주입) |
| T-P9 | `WRONG_RESOLVE`: 쌍둥이 극복 성공 | `W:detailId` +1 | 서비스 + API |
| T-P10 | 이미 극복한 오답 다시 인증 | `markResolved` 0행 → 극복 반영 없음 (P3 수정 확인) | 서비스 + API |
| T-P11 | 쌍둥이 극복 1번 + `'전체'` `SOLVE_COUNT` + `'전체'` `WRONG_RESOLVE` 동시 참여 | 각 +1 (P2의 +2 재발 없음) | 서비스 + API |
| T-P12 | 영역 필터: `'기하'` 챌린지에 함수 문제 제출 | 증가 없음 / 기하 문제는 +1 | 서비스 + Mapper SQL |
| T-P13 | `category` `NULL`·`''`·`'전체'` 이관 후 전체 영역 동작 | 모든 영역 +1 | 마이그레이션 + API |
| T-P14 | 같은 유형 챌린지 2개 동시 참여 | 둘 다 +1 | 서비스 |
| T-P15 | 목표 도달 (n-1 → n) | `COMPLETED`, `completed_at` 기록, `progress_rate 100.00`, `newlyCompleted=true`, 보상 훅 1회 | 서비스 |
| T-P16 | `COMPLETED` 뒤 제출 | 대상 아님, 값 그대로 (목표 초과 없음) | 서비스 |
| T-P17 | `progress_rate` 반올림 (예: 8/21 = 38.10, 1/3 = 33.33, 2/3 = 66.67) | R1 공식과 일치 | 단위 |
| T-P18 | 예정 챌린지 참여 후 시작 전 제출 | 증가 없음 (기간 밖) | 서비스 |
| T-P19 | 종료 다음 날 제출 | 증가 없음, `displayStatus = FAILED` | 서비스 + API |
| T-P20 | 진단 5문항 제출 | 각 문항 규칙대로 반영 | API |
| T-P21 | 챌린지 쪽 예외 발생 시 | 제출까지 롤백 (같은 트랜잭션) | 서비스 |
| T-P22 | 학습 기록 삭제 후 | 진행도 유지, 같은 문제 재제출 시 증가 없음 | API |
| T-P23 | 오답 1건 제출, `SOLVE_COUNT` · `CORRECT_COUNT` 동시 참여 | `SOLVE_COUNT`만 +1, `CORRECT_COUNT` 그대로 | 서비스 |
| T-P24 | 참여 전에 푼 기록이 있는 상태에서 참여 → `PATCH` | 참여 전 기록은 백필에서도 제외 (`counting_since`) | 서비스 + Mapper SQL |
| T-P25 | `DROPPED` 상태에서 제출 (실시간) | 대상 아님, 값 그대로 | 서비스 + API |

### 10-2. 재동기화 `PATCH /progress` (R2)

| ID | 시나리오 | 기대 결과 |
| :-- | :-- | :-- |
| T-S1 | 본문 `{ "currentCount": 999 }`를 보냄 | 무시, 서버 계산 값 |
| T-S2 | 연속 두 번 호출 | 두 번째 `addedCount = 0`, 값 같음 (멱등) |
| T-S3 | 원장 누락분 존재 (DB에서 원장 1행 지운 상태를 만들고) | 백필로 복구, 값 증가 |
| T-S4 | `DROPPED` 기간 제출 → 재참여 → `PATCH` | 취소 기간 제출은 반영 안 됨 (`counting_since`) |
| T-S5 | 레거시 행 (원장 `L:n` 8개) | 값 8 유지 (줄지 않음) |
| T-S6 | `WRONG_RESOLVE` | 백필 없음, 원장 수 재집계만 |
| T-S7 | 미참여 / `DROPPED` / `COMPLETED` | 404 / 409 / 200(그대로) |
| T-S8 | 비로그인 | 401 |
| T-S9 | 재동기화로 목표 도달 → 다시 호출 | 첫 호출에서 `COMPLETED` · 보상 훅 1회, 두 번째는 훅 호출 없음 |

### 10-3. 참여 · 취소 · 삭제 (R3 · R4 · R5)

| ID | 시나리오 | 기대 결과 |
| :-- | :-- | :-- |
| T-J1 | 개설 | `201`, 개설자 `IN_PROGRESS` 자동 참여 |
| T-J2 | 중복 참여 | `409 ALREADY_JOINED_CHALLENGE` |
| T-J3 | 종료 챌린지 참여 · 재참여 | `409 CHALLENGE_ENDED` |
| T-J4 | 정원 꽉 참 / 재참여 때 정원 꽉 참 | `409 CHALLENGE_FULL` |
| T-J5 | 취소 → 재참여 | 같은 `participant_id`, `current_count` 유지, `counting_since` 갱신, `uk_challenge_member` 위반 없음 |
| T-J6 | `COMPLETED` 취소 | `409 CHALLENGE_ALREADY_COMPLETED` |
| T-J7 | `DROPPED` 다시 취소 / 미참여 취소 | `409` / `404` |
| T-J8 | 참여 상한 11번째 · 개설 상한 4번째 | `409` 각 전용 코드 |
| T-J9 | 정지 회원 토큰으로 개설 · 참여 | `403 SUSPENDED_ACCOUNT` |
| T-D1 | 타인이 삭제 | `403 NOT_CHALLENGE_CREATOR` |
| T-D2 | 개설자 삭제, 다른 참여자 기여 0 (참여만 함) | `200`, 참여 · 원장 CASCADE 삭제 확인 (SELECT) |
| T-D3 | 다른 참여자 기여 > 0 (`IN_PROGRESS`) | `409 CHALLENGE_HAS_CONTRIBUTIONS`, `data.code` 노출 |
| T-D4 | 다른 참여자가 `DROPPED`인데 기여 > 0 | `409` (`DROPPED` 포함) |
| T-D5 | 개설자 본인 기여만 있음 | `200` |
| T-D6 | 관리자 강제 삭제 (기여 있음) | `200` |
| T-D7 | 없는 챌린지 삭제 | `404` |
| T-D8 | 비로그인 삭제 | `401` |

### 10-4. 동시성 (실제 DB, 스크립트)

| ID | 시나리오 | 기대 결과 |
| :-- | :-- | :-- |
| T-C1 | 같은 회원 · 같은 문제 동시 제출 20개 (`xargs -P 20 curl`) | 원장 1행, +1 |
| T-C2 | 같은 회원 · 서로 다른 문제 동시 20개 | +20 (목표 넘으면 목표에서 멈춤), 교착 0 |
| T-C3 | 정원 1자리에 동시 참여 10명 | 1명 성공, 9명 409 |
| T-C4 | 삭제 ↔ 다른 참여자 첫 제출 동시 | (삭제 성공 & 제출 반영 0) 또는 (409 & 제출 반영 1) 중 하나. 교착 로그(`SHOW ENGINE INNODB STATUS`) 없음 |
| T-C5 | 취소 ↔ 제출 동시 (같은 회원) | 취소가 먼저면 반영 0, 아니면 반영 후 `DROPPED`. 값 보존 |

### 10-5. 목록 · 상세 · 마이그레이션 · 화면

| ID | 시나리오 | 기대 결과 |
| :-- | :-- | :-- |
| T-L1 | `status` 3종 / 잘못된 값 | 단계별 결과 / `400` (`data.field = status`) |
| T-L2 | 공식 챌린지 상단 고정 | 모든 탭에서 공식 먼저 |
| T-L3 | `joined=true` 비로그인 | `401` |
| T-L4 | 상세 랭킹 순서 · 동점 (먼저 완주한 사람 위) · `DROPPED` · 탈퇴 회원 제외 | 정렬 · 제외 확인 |
| T-L5 | 비로그인 상세 | `myParticipation = null`, `followedByMe/followsMe = false` |
| T-L6 | 레거시 행(원장 `L:n`)이 있는 참여의 상세 | `currentCount` 유지, `activityDates`에 날짜 없음, 화면 "이전 기록 n개" |
| T-M1 | `006_challenge.sql` 두 번 연속 실행 | 오류 없음, 두 번째 실행 후 `SHOW CREATE TABLE` · 행 수 · 원장 수 동일 |
| T-M2 | `'오답격파'` 행 이관 (테스트용 행을 넣고 실행) | `WRONG_RESOLVE` + `'전체'` |
| T-M3 | 레거시 8 · 5 | 원장 `L:` 8 · 5행, `current_count` 유지 |
| T-M4 | `MapperXmlLoadTest` | 새 XML 포함 전부 파싱 (✅ 기존 테스트가 `mapper/**/*.xml` 전체를 읽는다) |
| T-F1 | 프론트 검사 | `npx vite build && npx oxlint . && npx eslint .` 통과 (`npm run lint`는 자동 수정하므로 쓰지 않음) |
| T-F2 | 브라우저 확인 | 목록 탭 · 필터 · 쿼리 동기화, 개설 → 상세 이동 + 토스트, 참여/취소/재참여 버튼 전환, 삭제 409 안내, 문제 제출 토스트, 대시보드 챌린지 뱃지, 모바일 폭 |
| T-F3 | 라우트 가드 | 비로그인 `/challenges/new` → 로그인 → 돌아옴 |

---

## 11. 영향 범위

| 영역 | 파일 | 변경 | 담당 |
| :-- | :-- | :-- | :-- |
| DB | `docs/migrations/006_challenge.sql` | 신규 | 김영효 |
| DB | `docs/schema.sql`, `docs/db_design_guide.md`, `docs/dummy_data.sql` | 수정 | 김영효 |
| 문서 | `docs/api_spec.md` §1 `data.code` 목록, §4 뱃지 문구(`:164`), §5 표 · 설명, F1301 응답 필드, §8-3 관리자 수정 규칙 | 수정 | 김영효 |
| 문서 | `README.md` "38종" (§7-4), `todoList.md` Step 5 · 7 · 8 | 수정 | 김영효 (README 85행은 합의) |
| 백엔드 | `domain/challenge/**`, `resources/mapper/challenge/*.xml` | 신규 | 김영효 |
| 백엔드 | `global/exception/ErrorCode.java` | 챌린지 코드 추가 | 김영효 |
| 백엔드 | `domain/study/service/StudyLogService.java`, `WrongNoteService.java` | 호출 교체 | **최경환 코드** (합의됨) |
| 백엔드 | `domain/study/dto/ProblemSubmitResponse.java`, `WrongNoteVerifyResponse.java` | 필드 추가 | **최경환 코드** |
| 백엔드 | `resources/mapper/study/StudyLogMapper.xml`, `StudyLogMapper.java` | `incrementActiveChallengeProgress` 삭제 | **최경환 코드** |
| 백엔드 | `resources/mapper/study/WrongNoteMapper.xml` `markResolved` | `AND is_resolved = 0` | **최경환 코드** |
| 백엔드 | `domain/admin/**` (선택) | 관리자 챌린지 API | 김영효 |
| 백엔드 | `SecurityConfig` | **변경 없음** | — |
| 프론트 | `api/challenge.js`, `views/challenge/*`, `components/challenge/*`, `utils/challenge.js`, `stores/toast.js`, `components/common/AppToast.vue`, `App.vue`, `router/index.js` | 신규 · 수정 | 김영효 |
| 프론트 | `utils/badges.js`, `views/dashboard/DashboardView.vue` | 챌린지 뱃지 | **최경환 화면** (합의 필요 ❓Q12) |
| 프론트 | `views/problem/ProblemSolveView.vue`, `views/wrongnote/WrongNoteDetailView.vue`, `views/diagnostic/DiagnosticView.vue` | 토스트 | **최경환 화면** |
| 프론트 | `views/HomeView.vue` 배너 | 문구 · 데이터 | 공통 |
| 운영 | 로컬 DB에 `006` 실행 | 사용자 실행 (이번 작업에서는 안 함) | — |
| 참고 | 로컬 DB에는 `005_payment.sql` 테이블(`member_membership`, `payment_order`)도 아직 없다 (✅ `SHOW TABLES`) | 챌린지와 무관하나 통합 테스트 전 적용 필요 | — |

---

## 12. 확인 필요 사항

| ID | 질문 | 권장안 | 근거 |
| :-- | :-- | :-- | :-- |
| Q1 | "같은 유형에 두 번 반영되면 안 된다"의 범위 | **한 챌린지 안에서 같은 단위 1회.** 같은 유형 챌린지 여러 개에는 각각 반영 | R1 "한 제출이 여러 챌린지에 반영될 수 있다"와 함께 읽으면 이 해석만 두 문장이 모두 성립 |
| Q2 | `PATCH /progress`를 "본문 무시 재계산"으로 확정하고 명세에 적어도 되는가 | **예** (§4-5 문구 초안) | 클라이언트 증가 허용 시 R1 중복 방지 · 랭킹 공정성과 충돌 |
| Q3 | 개설자가 `leave` 할 수 있는가 | **허용** (일반 참여자와 같은 규칙, 소유권 유지) | 개설자도 학습자. 막으면 "참여 안 하는 개설자"를 만들 방법이 삭제뿐 |
| Q4 | 탈퇴 회원이 연 챌린지 · 탈퇴 회원 참여 처리 | 챌린지는 남기고 개설자 "탈퇴한 회원" 표시, 랭킹 · 참여 수에서 제외. 삭제는 관리자만 | 탈퇴가 소프트 삭제라 CASCADE가 안 일어남 (✅ `MemberService.java:157-159`) |
| Q5 | `WRONG_RESOLVE` 재동기화 백필을 위해 `study_log_detail.resolved_at` 추가 | **이번엔 추가 안 함** (원장 재집계만). 필요 시 최경환과 합의 후 별도 MR | 최경환 담당 테이블 · 데이터 파이프라인 영향 |
| Q6 | 정원(`max_participants`) 도입과 상한 수치 (개설 3, 참여 10, 기간 90일, 목표 500/200) | 도입, 제안값 사용 | R3 "정원 재확인"은 정원 개념이 있어야 의미가 있음. 명세 요청 필드 추가는 하위 호환 |
| Q7 | 더미 챌린지 1의 유형과 레거시 값 | 유형 `WRONG_RESOLVE`(제목과 일치), 기존 DB는 `L:n`으로 8 · 5 보존, `dummy_data.sql` 재실행 시 원장과 맞는 값으로 교체 | 지금 8 · 5는 실제 기록 0건과 맞지 않음 (✅ P8) |
| Q8 | `join` 성공 코드 `200` vs `201` | `200` (재참여는 생성이 아님) | 명세에 코드 없음 |
| Q9 | 새 오류 메시지 말투 | 해요체 | 사용자 선호. 기존 메시지는 합니다체 · 해 주세요 혼용 |
| Q10 | 배포 환경 타임존 | DB `time_zone='+09:00'`, JVM `-Duser.timezone=Asia/Seoul` 고정 + 코드는 `Clock` KST | 로컬은 KST 확인, 배포 미확인 |
| Q11 | 관리자 강제 삭제 시 완주 뱃지가 사라지는 문제 | 지금은 허용 (뱃지만 있고 지급물 없음). 보상을 붙일 때 "완주 기록 보존 테이블" 검토 | 뱃지가 계산형 |
| Q12 | 최경환 담당 화면 · 문서 수정 범위 (`badges.js`, 대시보드, 풀이 · 오답 · 진단 화면 토스트, README 85행) | 챌린지 MR에 포함하되 리뷰어로 최경환 지정 | R6은 백엔드 교체만 합의됨 |
| Q13 | 공식 챌린지: 관리자 자동 참여 여부, 관리자 화면 범위 | 자동 참여 안 함, 화면은 이번 범위 밖 (API · 더미로 생성) | F1320이 `선택` |
| Q14 | 지시서 원문의 "필수 테스트 케이스"와 §10 대조 | 원문 목록을 받아 빠진 항목 추가 | 이 세션에는 요약만 전달됨 |
| Q15 | `ProblemSubmitResponse` 등 응답 필드 추가가 다른 소비자에 영향 없는지 | 영향 없음 (프론트만 소비) | ✅ `ai-server`에 `ProblemSubmitResponse` · `study-logs/submit` 참조 0건. 프론트 화면 쪽 영향만 최경환과 공유 |

---

### 12-1. 확정 (2026-12-14)

Q1 ~ Q15 모두 위 권장안으로 확정했다. 덧붙인 결정: Q2 → §4-5 문구를 `api_spec.md`에 반영, Q4 → 탈퇴 회원은 랭킹 · 참여 수에서 제외, Q7 → 더미 챌린지 1은 `WRONG_RESOLVE`, 기존 DB는 `L:n`으로 8 · 5 보존, Q12 → 최경환 담당 화면 · 문서 수정을 이번 MR에 포함하고 리뷰 요청, Q14 → §10에 빠진 테스트 항목 추가.

### 12-2. 구현 중 보완 (2026-12-14, 사용자 승인)

| # | 설계 원문 | 보완 | 이유 |
| :-: | :-- | :-- | :-- |
| ① | §5-4 백필 `INSERT IGNORE … SELECT` | 일반 `SELECT`(잠금 없음)로 단위를 고른 뒤 `INSERT IGNORE … VALUES`. 원장 수 재집계 `COUNT(*)`는 `FOR SHARE` | REPEATABLE READ의 `INSERT … SELECT`는 `study_log_detail`에 공유 next-key 잠금을 건다. 같은 회원의 제출(디테일 INSERT → 참여 행 대기)과 재동기화(참여 행 잠금 → 그 디테일 S 잠금 대기)가 겹치면 교착. 재집계를 일반 읽기로 하면 스냅샷 때문에 값이 줄 수 있다 |
| ② | §8-4 "이전 기록 n개" (§4-4 응답에 개수 없음) | 상세 `myParticipation.legacyCount` 선택 필드(기본 0) | 화면이 레거시 원장 수를 계산할 방법이 없음 |
| ③ | §3-6 더미 `W:1`, `W:2`, `W:5` | 챌린지 1(`WRONG_RESOLVE`) 참여자 진행도 0, 예시 진행도는 실제 풀이 기록이 있는 챌린지 2 ~ 4에 `P:` / `D:` 원장으로 | 회원 2는 오답이 없고 회원 1의 오답은 모두 미극복이라 `W:` 원장과 맞는 값을 만들 수 없음 |

---

## 13. 구현 순서 체크리스트

브랜치: `feat/challenge` (main `f5429cd`에서). 커밋 단위는 아래 순서이며, 각 단계 끝에 테스트를 돌린다. push · MR은 사용자 확인 후.

- [x] **C1 `docs`: 챌린지 DB 마이그레이션 006 추가** — `006_challenge.sql`, `schema.sql`, `db_design_guide.md`. 로컬 DB에 두 번 실행해 멱등 확인 (T-M1 ~ T-M3)
- [x] **C2 `feat(challenge)`: 도메인 DTO · Mapper · ErrorCode** — enum(`GoalType`, `ChallengePhase`, 상태), Mapper XML. `MapperXmlLoadTest` 통과 (T-M4), SQL 문자열 테스트
- [x] **C3 `feat(challenge)`: 개설 · 목록 · 상세 API** — 검증 · 상한 · 자동 참여 · 공식 정렬 · 랭킹 (T-J1, T-J8, T-J9, T-L1 ~ T-L5)
- [x] **C4 `feat(challenge)`: 참여 · 재참여 · 취소 · 삭제 API** — 잠금 순서 포함 (T-J2 ~ T-J7, T-D1 ~ T-D7)
- [x] **C5 `feat(challenge)`: ChallengeProgressService 와 진행 원장** — 실시간 반영 · 재동기화 · 보상 훅 (T-P*, T-S*)
- [x] **C6 `refactor(study)`: 챌린지 자동 반영을 ChallengeProgressService 로 교체** — `StudyLogService`, `WrongNoteService`, `markResolved` 조건, 응답 `challengeUpdates`, `incrementActiveChallengeProgress` 삭제 (최경환 리뷰)
- [x] **C7 `test`: 챌린지 동시성 · API 호출 검증** — 스크립트 결과를 `todoList.md`에 기록 (T-C1 ~ T-C5)
  - 결과 (2026-12-14, 로컬 DB · 실제 HTTP 동시 호출): T-C1 원장 1행 · +1, T-C2 +20, T-C3 1명 성공 · 9명 409, T-C4 · T-C5 순서를 바꿔 6회씩 모두 허용 결과 중 하나, 새 교착 없음. API 호출 점검 58/58 통과. 자세한 기록은 `todoList.md` Step 5 (`.gitignore` 대상이라 저장소에는 없음)
- [x] **C8 `docs`: 챌린지 명세 · 더미 데이터 갱신** — `api_spec.md`(§4-5 초안), `dummy_data.sql`(§3-6)
- [x] **C9 `feat(frontend)`: 공통 토스트와 챌린지 API 모듈** — `stores/toast.js`, `AppToast.vue`, `api/challenge.js`, `utils/challenge.js`
- [x] **C10 `feat(frontend)`: 챌린지 목록 · 상세 · 개설 화면** — 라우트 · 가드, 컴포넌트 5개 (T-F2, T-F3)
- [x] **C11 `feat(frontend)`: 제출 토스트 · 홈 배너 · 대시보드 챌린지 뱃지** — `badges.js`, "38종" → "42종" (§7-4) (최경환 리뷰)
- [ ] **C12 `feat(admin)` (선택): 공식 챌린지 개설 · 수정 · 강제 삭제 API** — 이번 작업에서 하지 않음 (선택 항목, T-D6 미확인)
- [x] **C13 `docs`: todoList Step 5 · 7 · 8 갱신**
- [x] 마무리 검사: 백엔드 `./gradlew test`, 프론트 `npx vite build && npx oxlint . && npx eslint .` (T-F1) — 2026-12-14 통과 (백엔드 338건)

---

## 14. 확장: 등급 · 연속 기록 챌린지

> **상태**: 승인됨 (구현 중, 2026-12-14). 범위는 **등급 + `STREAK_SOLVE`** 이다. 강의 시청 기록 · `STREAK_LECTURE` · 새 엔드포인트(`video-views`)는 **보류**(나중에). 브랜치 `feat/challenge-tier-streak` (`feat/challenge` `cc0316b`에서). §1 ~ §13 승인 내용은 바꾸지 않는다.
> 요청 원문: "챌린지할때 문제푼개수에 따라 브론즈 실버 이런식으로 챌린지에 추가기능을 해줘. 몇일연속 문제풀기, 몇일연속 강의듣기 등 기록을 쌓아나가는 챌린지도 만들어줘. 챌린지를 다양하게 만들어서 여러가지를 추가할거야"

### 14-1. 요구 정리

| # | 요구 | 이 절의 답 |
| :-- | :-- | :-- |
| E1 | 진행 수에 따라 브론즈 · 실버 … 등급 | §14-3 등급 (모든 유형 공통) |
| E2 | "N일 연속 문제 풀기" | §14-4 새 유형 `STREAK_SOLVE` |
| E3 | "N일 연속 강의 듣기" | §14-4 새 유형 `STREAK_LECTURE` + §14-2 강의 기록 (지금 기록이 없음) |
| E4 | 앞으로 여러 유형을 계속 추가 | §14-5 유형별 규칙(전략) 구조 |

지키는 것 (§1 ~ §13 그대로): 명세 7개 챌린지 엔드포인트의 경로 · Method · 인증, 원장 유니크 키 + `INSERT IGNORE` + "영향 행 1일 때만 반영", `LEAST(…, target)` 상한, `Clock` 주입 KST, 잠금 순서 challenge → participant → ledger, 저장 상태 3종, 값은 줄지 않음(R2).

### 14-2. 현황 조사: 강의 시청 기록

| 확인 | 결과 |
| :-- | :-- |
| DB | 시청 기록 테이블 **없음** (`schema.sql` 테이블 15개 중 영상 · 강의 관련 0) |
| 백엔드 | 영상 · 강의 관련 코드 **없음** (`video` · `lecture` · `watch` · `youtube` 검색 0건) |
| 프론트 | `ConceptVideoPanel.vue`(공통 컴포넌트, 최경환 작성)가 개념 영상을 찾아 보여 준다. `TrailNodeView` · `ConceptTreePanel`에서 쓴다. 영상 ID는 프론트가 큐레이션 목록 또는 YouTube Data API 검색(`utils/conceptVideo.js`, 결과 `localStorage` 캐시)으로 정하고, [영상 보기] 버튼을 누르면 `youtube-nocookie` iframe을 연다. 칸아카데미 · YouTube 검색은 새 창 링크 |
| 결론 | "강의를 들었다"는 사실이 **어디에도 남지 않는다**. `STREAK_LECTURE`에는 기록 수단이 먼저 필요하다 |

**강의 기록 선택지** (❓Q23)

| 안 | 방식 | 신뢰도 | 변경량 |
| :-- | :-- | :-- | :-- |
| L1 | [영상 보기] 버튼을 누르면 기록 | 낮음 (열기만 해도 인정) | 작음: 버튼에서 API 1회 호출 |
| **L2** | iframe을 YouTube IFrame Player API(`enablejsapi=1`)로 열어 **실제 재생 시간이 60초(또는 영상 길이의 절반 중 짧은 쪽)를 넘으면** 기록 | 중간 (클라이언트 보고지만 재생은 해야 함) | 중간: 플레이어 스크립트 로드 · 재생 시간 누적 · API 1회 |
| L3 | 강의 유형은 보류하고 문제 기반 유형만 | — | 없음 |

- 어느 안이든 서버는 "회원 · 개념 · KST 날짜" 단위로 한 번만 저장한다(유니크 키). 칸아카데미 · YouTube 검색 링크(새 창)는 재생을 알 수 없으므로 **세지 않는다** (❓Q25).
- 영상 ID는 서버가 개념과의 관계를 검증할 수 없다(프론트가 검색). 기록 단위를 "개념"으로 두어 같은 개념의 영상을 여러 번 봐도 하루 1회로 본다.
- 기록 API는 챌린지 엔드포인트가 아니라 새 엔드포인트다: `POST /api/concepts/{conceptId}/video-views` (인증 O, 본문 `{ videoId, watchedSeconds }`, `201`/`200` 중복). **명세 추가**이므로 ❓Q24.

### 14-3. 등급 (E1)

**기준 선택지** (❓Q16)

| 안 | 기준 | 장점 | 단점 |
| :-- | :-- | :-- | :-- |
| **G1** | 챌린지 목표의 **고정 비율**: 브론즈 25% · 실버 50% · 골드 75% · 마스터 100%(= 완주) | 목표가 21이든 500이든 같은 의미, 개설 폼 변경 없음, 랭킹 비교 쉬움 | 목표가 작으면 단계가 겹침 (아래 규칙으로 처리) |
| G2 | 전역 절대 개수: 10 · 30 · 100 · 300 | "몇 문제 풀었나"가 바로 보임 | 목표 21 챌린지는 골드 불가, 출석 · 연속 유형에는 맞지 않음 |
| G3 | 개설자가 단계별 개수를 직접 입력 | 자유로움 | 폼 · 검증 · 컬럼 증가, 챌린지마다 의미가 달라짐 |

📝 **G1 권장**. 단계 이름은 기존 뱃지 등급(`badges.js` `TIER_META`: BRONZE · SILVER · GOLD · MASTER)과 맞춘다.

- 기준값 = `CEIL(target × 비율)`, 최소 1. 앞 단계와 기준값이 같으면 **높은 단계만 남긴다** (예: 목표 2 → 브론즈 1, 실버 1 → 실버만, 골드 2 = 마스터 2 → 마스터만. 결과: 실버 1 · 마스터 2).
- **마스터 = 완주**: 마스터 도달 시점이 `COMPLETED` · `completed_at`과 같다. `COMPLETED` 규칙(§5-4)은 그대로이고, 등급은 그 위에 얹는 표시 · 기록이다.
- 등급은 내려가지 않는다 (`current_count`가 줄지 않으므로). 기간이 끝나 `FAILED`가 돼도 도달한 등급은 남는다 ("실버까지 갔어요").
- 계산은 서버 한 곳(`ChallengeTier.of(current, target)`)에서 하고 응답에 싣는다. 프론트는 표시만.

**도달 기록** (❓Q18): 새 테이블 `challenge_tier_log (participant_id, tier, reached_at)` + `UNIQUE (participant_id, tier)`.

- 진행도가 오를 때(`advance`) 새로 지난 단계마다 `INSERT IGNORE` → **영향 행 1인 단계만** "새 등급"으로 본다. 원장과 같은 방식이라 동시 제출 · 재동기화에서도 단계당 한 번만 기록 · 알림 · 훅.
- 잠금 순서는 challenge → participant → ledger → **tier_log** (마지막에 추가). 기존 경로의 순서를 바꾸지 않는다.
- 한 번에 여러 단계를 건너뛰면(재동기화로 +30 등) 지난 단계를 모두 같은 시각으로 기록한다.

**알림 · 보상 연결**

| 대상 | 변경 |
| :-- | :-- |
| 보상 훅 | `ChallengeRewardPolicy`에 `default void onTierReached(ChallengeTierReached e) {}` 추가 (기본 no-op, 기존 구현 수정 불필요). 같은 트랜잭션, 단계당 1회 |
| 제출 응답 `challengeUpdates[]` | 필드 추가 `tier`(현재 등급, 없으면 null), `newTier`(이번에 도달한 가장 높은 등급, 없으면 null) — Q15 원칙(필드 추가는 안전) |
| 토스트 | `newTier`가 있으면 "‘제목’ 실버 달성!" (마스터는 기존 완주 토스트 하나로) |
| 목록 · 상세 | `myParticipation.tier`, `tierThresholds: [{ tier, count }]`, 랭킹 행 `tier`. 상세에 단계 사다리(브론즈 ─ 실버 ─ 골드 ─ 마스터)와 다음 단계까지 남은 수 |
| 대시보드 뱃지 | 이번 단계에서는 **추가하지 않음** 권장 (❓Q19). 추가한다면 "골드 이상 3회" 같은 집계가 필요해 목록 API에 `myTier` 필터가 또 필요하다 |

**기존 데이터**: 007에서 기존 참여의 현재 `current_count`로 도달 등급을 `reached_at = NULL`(시각 모름)로 채운다. 훅 · 토스트는 부르지 않는다. 로컬 레거시 8/21(38%) → 브론즈, 5/21(24%) → 없음.

### 14-4. 연속 기록형 (E2 · E3)

**새 유형**

| goalType | 하루 인정 조건 (KST) | 원장 단위 | 진행 값 |
| :-- | :-- | :-- | :-- |
| `STREAK_SOLVE` | 그날 대상 영역의 서로 다른 문제 `dailyMin`개 이상 제출 | `D:yyyy-MM-dd` | **최장 연속 일수** |
| `STREAK_LECTURE` | 그날 서로 다른 개념 영상 `dailyMin`개 이상 시청 기록 (§14-2) | `D:yyyy-MM-dd` | **최장 연속 일수** |

**`STUDY_DAYS`와의 차이**: `STUDY_DAYS`는 인정된 날의 **총 수**(중간에 빠져도 누적), 연속형은 인정된 날이 **끊기지 않고 이어진 최대 길이**.

**끊기면?** (❓Q20)

| 안 | `current_count` 의미 | 판단 |
| :-- | :-- | :-- |
| K1 | 현재 연속 일수 (끊기면 0) | 값이 줄어 R2 "증가" · 원장 불변식 · 랭킹 · 완주 판정과 충돌 ✗ |
| **K2** | 기간 안 **최장** 연속 일수, 현재 연속은 따로 표시 | 줄지 않음 ✓, 완주 = 최장 ≥ 목표 ✓, "다시 0일부터 이어 가요"는 현재 연속으로 보여 줌 |

📝 **K2 권장**. 응답 `myParticipation`에 `currentStreak`, `bestStreak`(= `currentCount`), `streakAlive`(오늘 또는 어제까지 이어짐) 추가.

- **현재 연속 계산** (스케줄러 없음, 읽을 때 계산): 오늘(KST) 인정됐으면 오늘부터, 아니면 어제부터 거꾸로 이어진 날 수. 오늘 아직 안 했다고 끊긴 것으로 보지 않는다. 어제도 없으면 0.
- **참여 취소 기간**: 집계하지 않으므로(§5-5) 그 사이 날은 비어 연속이 끊긴다 (❓Q21 권장: 끊김).
- `dailyMin` 재사용 (❓Q22): 생략 시 1, 1 ~ 20 (`STUDY_DAYS`와 같은 검증). 목표 상한 = 기간 일수.
- 집계 기간 = `max(startDate, counting_since)` ~ `endDate` (§5-2 그대로).

**원장 불변식 일반화** (중요)

지금 불변식은 "`current_count` = 원장 행 수(상한 `target`)"다. 연속형은 원장에 날짜 단위를 쌓되 진행 값이 "행 수"가 아니라 "최장 연속 길이"이므로, 불변식을 다음처럼 일반화한다.

> `current_count = LEAST(measure(원장 행), target_count)` — 수량형(`SOLVE_COUNT` · `CORRECT_COUNT` · `STUDY_DAYS` · `WRONG_RESOLVE`)의 `measure`는 행 수, 연속형의 `measure`는 `activity_date`의 최장 연속 길이.

- 원장에 행이 추가만 되므로 두 `measure` 모두 줄지 않는다 → R2 유지.
- 반영 경로: 오늘 `D:` 단위가 새로 들어갔을 때(영향 행 1)만 원장 날짜(최대 90행)를 읽어 최장 연속을 다시 계산하고, 값이 커졌을 때만 `UPDATE … SET current_count = LEAST(?, target)`. 수량형 경로는 지금처럼 +1.
- 재동기화(`PATCH /progress`)도 같은 `measure`를 쓴다. 레거시 `L:n` 행은 날짜가 없어 연속 계산에서 빠진다(연속형에는 레거시가 없다).

### 14-5. 유형을 쉽게 늘리는 구조 (E4)

지금은 `ChallengeProgressService`가 `switch (goalType)`으로 유형마다 단위를 정한다. 유형이 6개 이상이 되면 규칙을 한 곳에 모은다.

```java
/** 목표 유형 하나의 규칙. 새 유형 = 구현 1개 + enum 값 + 마이그레이션의 CHECK 갱신 + 프론트 GOAL_TYPES 1줄 */
interface GoalRule {
    GoalType type();
    Set<ProgressEvent.Kind> listensTo();                // PROBLEM_SUBMITTED, WRONG_NOTE_RESOLVED, LECTURE_WATCHED
    Optional<String> unitOf(ProgressEvent e, Challenge c, ChallengeParticipant p);   // 인정 단위 (없으면 무시)
    int measure(List<ProgressUnitRow> ledger);          // 수량형: size(), 연속형: 최장 연속
    int maxTarget(Challenge c);                         // 500 / 200 / 기간 일수
    List<ProgressUnit> resyncUnits(ResyncQuery q);      // PATCH /progress 백필
}
```

| 유형 | 듣는 사건 | 단위 | measure | 목표 상한 |
| :-- | :-- | :-- | :-- | :-- |
| `SOLVE_COUNT` | 문제 제출 | `P:문제` | 행 수 | 500 |
| `CORRECT_COUNT` | 문제 정답 제출 | `P:문제` | 행 수 | 500 |
| `STUDY_DAYS` | 문제 제출 | `D:날짜` (dailyMin) | 행 수 | 기간 일수 |
| `WRONG_RESOLVE` | 쌍둥이 극복 | `W:오답` | 행 수 | 200 |
| `STREAK_SOLVE` (신규) | 문제 제출 | `D:날짜` (dailyMin) | 최장 연속 | 기간 일수 |
| `STREAK_LECTURE` (신규) | 강의 시청 | `D:날짜` (dailyMin) | 최장 연속 | 기간 일수 |

- 사건 발생 지점은 지금처럼 같은 트랜잭션의 직접 호출(§5-1 A안)을 유지한다: `onProblemSubmitted`, `onWrongNoteResolved`, (신규) `onLectureWatched`. 각 메서드는 사건을 `ProgressEvent`로 만들어 그 사건을 듣는 규칙의 챌린지만 잠근다.
- 잠금 · `INSERT IGNORE` · 영향 행 판정 · `advance`(상한 · 완주 · 등급 · 훅)는 규칙 밖 공통 코드에 둔다. 규칙은 "무엇을 셀지"만 정한다 → 불변식이 유형마다 흩어지지 않는다.
- 나중에 넣을 만한 유형 예 (이번 범위 아님, 참고): 개념 트레일 노드 마스터 수, AI 튜터 질문 수, 영역 정답률 달성. 각각 사건 1종 + 규칙 1개로 추가.
- 리팩터링은 동작을 바꾸지 않는 커밋으로 먼저 하고(기존 338건 테스트로 확인), 새 유형은 그 뒤 커밋으로 넣는다.

### 14-6. DB 계획 `docs/migrations/007_challenge_tier_streak.sql` (계획만, 실행 안 함)

1. `challenge` CHECK `chk_challenge_goal_type` 교체: 6종 허용 (`information_schema.CHECK_CONSTRAINTS` 확인 후 DROP · ADD, 006과 같은 멱등 방식). 컬럼 길이 `VARCHAR(20)`은 `STREAK_LECTURE`(14자)에 충분.
2. `CREATE TABLE IF NOT EXISTS challenge_tier_log` — `tier_log_id` PK, `participant_id` FK(CASCADE), `tier VARCHAR(10)` + CHECK 4종, `reached_at DATETIME NULL`(NULL = 이관), `UNIQUE (participant_id, tier)`.
3. (Q23이 L1 · L2일 때) `CREATE TABLE IF NOT EXISTS concept_video_view` — `member_id` FK(CASCADE), `concept_id` FK(`math_concepts`), `video_id VARCHAR(32)`, `watched_date DATE`(KST), `watched_seconds INT`, `created_at`, `UNIQUE (member_id, concept_id, watched_date)`, `INDEX (member_id, watched_date)`.
4. 기존 참여 등급 이관: 참여마다 도달한 단계를 `INSERT IGNORE … reached_at NULL` (두 번 실행해도 같은 결과).
5. `schema.sql` · `db_design_guide.md` ER 갱신.

검증 계획: 006과 같이 백업 → 두 번 실행 → `SHOW CREATE TABLE` · 행 수 비교 (T-X1 ~ T-X3).

### 14-7. API · 화면 변경 (필드 추가만, 챌린지 엔드포인트 7개 그대로)

| 대상 | 변경 |
| :-- | :-- |
| `POST /api/challenges` | `goalType`에 `STREAK_SOLVE` · `STREAK_LECTURE` 허용, 두 유형은 `dailyMin` 사용 · 목표 ≤ 기간 일수 |
| 목록 · 상세 | `tierThresholds`, `myParticipation.tier`, 연속형이면 `currentStreak` · `bestStreak` · `streakAlive`, 랭킹 행 `tier` (구현: 연속 3필드와 `tierHistory`는 **상세에만** 싣는다. 목록 카드는 `tier`만 — 목록에서 행마다 원장 날짜를 읽지 않기 위해) |
| `challengeUpdates[]` | `tier`, `newTier` |
| 신규 (Q24) | `POST /api/concepts/{conceptId}/video-views` → `{ counted, challengeUpdates }` |
| 프론트 | `utils/challenge.js` 유형 2개 · 등급 표, `GoalTypeBadge` · 개설 폼 카드 2개, 상세 등급 사다리 · 🔥 현재 연속 표시 · 달력에서 연속 구간 강조, 카드 · 랭킹 등급 아이콘, 등급 토스트 |
| 프론트 (Q23 L2) | `ConceptVideoPanel.vue`: iframe에 `enablejsapi=1`, IFrame Player API로 재생 시간 누적 → 기준 넘으면 기록 API 1회 + `notifyChallengeUpdates` |

### 14-8. 영향 범위

| 영역 | 파일 | 담당 |
| :-- | :-- | :-- |
| DB | `007_challenge_tier_streak.sql`(신규), `schema.sql`, `db_design_guide.md`, `dummy_data.sql`(연속형 예시) | 김영효 |
| 백엔드 | `domain/challenge/**` (규칙 구조, 등급, 연속형, `ChallengeRewardPolicy` default 메서드) | 김영효 |
| 백엔드 | 강의 기록 도메인 신규 (위치 ❓Q24: `domain/concept` 또는 `domain/study`) + `ErrorCode` | 김영효 (최경환 리뷰) |
| 백엔드 | `StudyLogService` · `WrongNoteService` | **변경 없음** (이미 `ChallengeProgressService` 호출) |
| 문서 | `api_spec.md` §5 유형표 · 필드, (Q24) 새 엔드포인트 | 김영효 |
| 프론트 | `views/challenge/*`, `components/challenge/*`, `utils/challenge.js`, `api/challenge.js` | 김영효 |
| 프론트 | `components/common/ConceptVideoPanel.vue`, `utils/conceptVideo.js`(L2일 때) | **최경환 코드** — 합의 필요 |
| 프론트 | `utils/badges.js` | Q19에서 추가하기로 할 때만 (**최경환 화면**) |

### 14-9. 테스트 ID 초안

| ID | 시나리오 | 기대 |
| :-- | :-- | :-- |
| T-G1 | 기준값 계산: 목표 1 · 2 · 3 · 4 · 21 · 500 | 겹치는 단계 제거, 마스터 = 목표 |
| T-G2 | 제출로 브론즈 기준을 넘음 | `tier_log` 1행, `newTier = BRONZE`, 훅 1회 |
| T-G3 | 재동기화로 여러 단계를 한 번에 넘음 | 지난 단계 모두 기록, `newTier` = 가장 높은 단계, 훅 단계마다 1회 |
| T-G4 | 마스터 도달 | `COMPLETED` · 완주 훅 1회 + 등급 훅 1회, 토스트는 완주 하나 |
| T-G5 | 기간 종료 `FAILED` | 도달 등급 유지 표시 |
| T-G6 | 007 이관 | 기존 참여에 `reached_at NULL` 등급, 훅 호출 없음, 두 번 실행 동일 |
| T-K1 | 3일 연속 → 하루 빠짐 → 2일 | `bestStreak` 3 유지, `currentStreak` 2 |
| T-K2 | 오늘 아직 안 함, 어제까지 연속 | `streakAlive = true`, 현재 연속 = 어제까지 |
| T-K3 | `dailyMin` 3에서 2문제만 | 그날 단위 없음 |
| T-K4 | 같은 날 여러 번 제출 | 원장 `D:` 1행, 값 1회만 계산 |
| T-K5 | 취소 → 하루 이상 비우고 재참여 | 취소 기간의 빈 날 → 연속 끊김 (같은 날 · 다음 날 재참여로 빈 날이 없으면 이어짐) |
| T-K6 | KST 자정 경계 (23:59 / 00:00 제출) | 다른 날짜로 인정 |
| T-K7 | 재동기화 | 원장 날짜에서 최장 연속 다시 계산, 값은 줄지 않음 |
| T-K8 | `STREAK_LECTURE` 같은 개념 하루 2회 | 시청 기록 1행 |
| T-V1 | 시청 기록 API 중복 · 비로그인 · 없는 개념 | `200 counted=false` / `401` / `404` |
| T-V2 | (L2) 기준 미만 재생 | 호출 안 함 (프론트), 서버는 `watchedSeconds` 하한 검증 |
| T-C6 | 같은 날 같은 회원 연속형 제출 동시 10회 | `D:` 1행, `current_count` 한 번만 증가 |
| T-C7 | 등급 기준 직전에서 동시 제출 2회 | `tier_log` 해당 단계 1행, 훅 1회 |
| T-X1 ~ X3 | 007 두 번 실행 · CHECK 6종 · 기존 데이터 보존 | 006 검증과 같음 |
| T-F4 | 화면: 등급 사다리 · 연속 표시 · 등급 토스트 · 375px | 브라우저 확인 |

### 14-10. 확인 필요 사항 (Q16 ~) — 2026-12-14 결정

| Q | 질문 | 권장안 |
| :-- | :-- | :-- |
| Q16 | 등급 기준 | **G1 목표 대비 고정 비율** 25 · 50 · 75 · 100% |
| Q17 | 등급 이름 · 개수 | **브론즈 · 실버 · 골드 · 마스터(= 완주)** 4단계, 기존 뱃지 등급 이름과 같게 |
| Q18 | 등급 도달 시각 저장 | **저장** (`challenge_tier_log`, 단계당 1행) |
| Q19 | 등급 보상 | **토스트 · 상세 · 랭킹 표시 + 보상 훅(no-op)까지**. 대시보드 뱃지는 다음 단계 |
| Q20 | 연속이 끊기면 | **K2 최장 연속을 진행 값으로 유지**, 현재 연속은 따로 표시 |
| Q21 | 참여 취소 기간 | **연속 끊김** (취소 동안은 집계하지 않으므로) |
| Q22 | 하루 기준 | **`dailyMin` 재사용** (기본 1, 1 ~ 20) |
| Q23 | 강의 시청 기록 방식 | **보류** (나중에, 권장안은 L2 실제 재생 60초 또는 절반) |
| Q24 | 강의 기록 API (명세 추가) · 위치 | **보류** — 이번에는 엔드포인트를 만들지 않음 |
| Q25 | 칸아카데미 · YouTube 검색 새 창 링크 | **보류** (강의 기록과 함께) |
| Q26 | 작업 순서 · 브랜치 | **결정(변경)**: `feat/challenge`는 push · 병합하지 않고, `cc0316b`에서 새 브랜치 `feat/challenge-tier-streak`를 따서 ① 규칙 구조(GoalRule) 정리 → ② 등급 → ③ `STREAK_SOLVE` 순으로 커밋 |

**결정 요약 (2026-12-14, 사용자 승인)**: Q16 ~ Q22는 권장안대로 확정. Q23 ~ Q25와 `STREAK_LECTURE`(§14-2, §14-4 강의 행, §14-6 3번, §14-7 강의 행, T-K8 · T-V1 · T-V2)는 **보류**. 그래서 007은 CHECK에 `STREAK_SOLVE`만 추가하고 `concept_video_view` 테이블은 만들지 않는다. `ProgressEvent.Kind`에도 `LECTURE_WATCHED`를 넣지 않는다.

---

## 15. 시연 피드백 반영

> **상태**: ✅ **승인됨 (구현 중, 2026-12-15)** — Q27 ~ Q35 모두 권장안으로 확정 (사용자: "권장안대로 구현"). 설계 작성일 2026-12-15. 기준은 `origin/main` `2bb923e` (`feat/challenge-tier-streak` 병합)이고, 브랜치는 `feat/challenge-feedback`이다.
> 승인 전에는 `backend/` · `frontend/` · `docs/schema.sql` · `docs/api_spec.md` · `docs/dummy_data.sql` · `docs/migrations/`를 바꾸지 않는다. 아래 코드는 모두 **변경 예정 스니펫**이다. §1 ~ §14 승인 내용은 바꾸지 않는다.
> 보완 (2026-12-15, 수정 지시서 대조): 최소 검증 5가지 표, 읽을 자료(README · todoList · `application.yml` · `WebConfig` · `api_spec.md` §5 · §8-3) 근거, FB2 비교 기준(저장 · 정리 부담 · 관리자 수정 API 일관성)과 업로드 명세 초안, FB3 서버 · 클라이언트 검증표, FB5 전달 방법 3안, 필수 테스트 케이스, 체크리스트 구체화.
> 표기는 앞 절과 같다: ✅ 근거 확인 · ⚠️ 추측 · 📝 결정(제안) · ❓ 사용자 확인 필요. 시간은 KST, 새 문구는 해요체(Q9).

### 15-1. 피드백 요약과 현행 확인

| ID | 피드백 | 성격 | 이 절의 답 |
| :-- | :-- | :-- | :-- |
| FB1 | 상세 화면 내 진행 카드에 "바로 학습하러 가기" 버튼 (새로고침 · 참여 취소 위) | 필수 | §15-2 |
| FB2 | 배너 이미지: URL 유지 vs 로컬 첨부 | 결정 필요 | §15-3, ❓Q27 |
| FB3 | 개설 폼 상단 원클릭 추천 템플릿 칩 | 필수 | §15-4 |
| FB4 | 더미에 `STREAK_SOLVE` 공식 챌린지 1개 → 첫 화면에서 5유형 모두 보이게 | 필수 | §15-5 |
| FB5 | 완주 시 커뮤니티 인증글 공유 버튼 | 선택 | §15-6 |

**현행 확인 (main `2bb923e` 기준)**

| # | 확인 | 결과 |
| :-- | :-- | :-- |
| C1 | §8-4에 "문제 풀러 가기"가 설계돼 있었는가 | ✅ **없다.** §8-4 버튼 행은 참여 · 다시 참여 · 진행도 새로고침 · 참여 취소 · 삭제뿐이다 (`challenge_design.md` §8-4 "버튼" 행). 문서 전체에 "풀러 · 학습하러 · 바로가기" 0건. → 구현 누락이 아니라 **설계에 없던 기능**이다 |
| C2 | 상세 내 진행 카드 버튼 | ✅ `ChallengeDetailView.vue:332-389` `div.actions`: 비로그인 [로그인하고 참여하기], 미참여 · `DROPPED` [참여하기 / 다시 참여하기], `IN_PROGRESS` [진행도 새로고침](진행 중일 때만, `:354-363`) · [참여 취소](`:364-371`), 개설자 [챌린지 삭제]. 모두 `:disabled="!!busy"`로 동작 중 잠금 (`busy` = join · sync · leave · delete). 종료되면 `v-if="!ended"`로 참여 · 취소 숨김 |
| C3 | `/problems` 쿼리 필터 | ✅ `ProblemListView.vue:35-42` `syncFromQuery()`가 `school` · `category` · `difficulty` · `problemType` · `keyword` · `page`를 읽는다. 영역 선택지는 `getProblemFilters()`의 `categories`(`:68`), 서버는 `AND p.category = #{category}` 일치 비교 (`ProblemMapper.xml:9`). 챌린지 `category`는 §0-4의 실제 값 11종이라 **그대로 넘기면 맞는다**. `/problems`는 로그인 없이 열린다 (`router/index.js:101-105`) |
| C4 | `/wrong-notes` 영역 필터 | ✅ **없다.** `WrongNoteListView.vue`는 `filters.resolved` · `wrongReason`만 있고(`:14`, `:85-86`) `route.query`를 읽지 않는다. 영역은 목록 행의 표시용 배지뿐(`:217`). → FB1은 필터 없이 `/wrong-notes`로 보낸다 (로그인 필요, `router/index.js:131-135`) |
| C5 | 개설 폼 구조 | ✅ `ChallengeFormView.vue:27-39` `form` reactive (유형 · 영역 · 목표 · 하루 기준 · 기간 · 정원 · 제목 · 설명 · 이미지 URL), 이탈 경고는 `initialSnapshot` JSON 비교(`:45-46`) + `onBeforeRouteLeave`(`:165`). 클라이언트 검증은 서버 §4-3과 같음(`:69-115`), 연속 · 출석 목표는 기간 일수로 자동 보정(`watch`). ⚠️ 지시서의 "하루 약 N문제 미리 계산"은 **현재 폼에 없다** (검색 0건) |
| C6 | 이미지 URL 검증 · 표시 | ✅ 서버 `HTTP_URL = ^https?://\S+$` (`ChallengeService.java:60`, 적용 `:145-148`), 프론트 같은 규칙(`ChallengeFormView.vue:108-111`). 표시는 **상세 헤더에만** 있고(`ChallengeDetailView.vue:217-222`, `referrerpolicy="no-referrer"`) **로드 실패 처리(`@error`)가 없다** → 깨진 이미지 아이콘이 보인다. 목록 카드(`ChallengeCard.vue`)는 이미지를 그리지 않는다. 헤더 배경은 이미 유형별 그라데이션(`.hero-<type>`) |
| C7 | 파일 업로드 기반 | ✅ 백엔드 `MultipartFile`은 `AiController.java:57` `/api/ai/vision-grade` 한 곳뿐(AI 서버로 그대로 전달). 정적 리소스 핸들러 · S3 · 업로드 디렉터리 설정 0건. `api_spec.md`에 이미지 업로드 엔드포인트 없음 (multipart는 `:231` vision-grade뿐) |
| C8 | 관리자 챌린지 API | ✅ `api_spec.md:323-325` F1320 `POST` · `PUT` · `DELETE /api/admin/challenges…`는 **명세에만 있고 구현되지 않았다** (§13 C12 "하지 않음", 백엔드 검색 0건) |
| C9 | 더미 챌린지 · 회원 | ✅ `dummy_data.sql:37-58` 챌린지 1 ~ 6 (진행 중: 1 `WRONG_RESOLVE` · 2 `SOLVE_COUNT` 공식 · 3 `CORRECT_COUNT`(오늘 시작) · 4 `STUDY_DAYS`, 5 예정, 6 종료), 참여 1 ~ 8(`:59-68`), 원장은 실제 풀이로 다시 만든다는 주석(`:33-36`). 회원 1 · 2는 더미 해시라 **로그인할 수 없다**(`:4-8`, `:127` 주석). 관리자(`ROLE_ADMIN`) 더미 회원 없음 (`schema.sql:108` 기본 `ROLE_USER`) |
| C10 | 더미 ↔ 007 의존 | ✅ 이미 의존한다: `dummy_data.sql`이 `challenge_tier_log`를 지우고 채운다(§14 커밋). 007 전 DB에 넣으면 그 줄에서 멈추는데, **그 전까지의 INSERT는 이미 들어간 뒤**다 (mysql 클라이언트는 첫 오류에서 멈춤) |
| C11 | 목록 정렬 · 첫 화면 | ✅ 기본 탭 `ongoing`(`ChallengeListView.vue:19`), 한 쪽 12개(`:11`), 정렬 `is_official DESC, end_date ASC`(`ChallengeMapper.xml:67-71`), 진행 중 조건 `start_date <= 오늘 AND end_date >= 오늘`(`:15`) → 오늘 시작한 챌린지 3도 진행 중 탭에 들어간다 |
| C12 | 게시글 작성 화면 | ✅ `/boards/new`(`router/index.js:66-69`, 로그인 필요)는 `?problemId=`만 초기값으로 읽는다(`BoardFormView.vue:44-45`). 유형 기본값 `QUESTION`(`:20`), 유형 `QUESTION/SOLUTION/FREE`(`constants/board.js`, `schema.sql:285`). 본문은 `MathContent` 기본 `text` 모드 = HTML 이스케이프(`MathContent.vue:16`, `:33-50`) → 사용자 문자열이 본문에 들어가도 XSS 안전 |
| C13 | 담당 | ✅ `/problems` · `/wrong-notes` 화면은 최경환(`router/index.js:100` 주석), 게시판 · 챌린지는 김영효(README 담당표) |
| C14 | 업로드 · 정적 서빙 설정 | ✅ `application.yml:14-18` `spring.servlet.multipart` 10MB는 **Vision 채점 손글씨 사진용**(주석 `:16`). `WebConfig.java:15-22`는 `addArgumentResolvers`만 있고 `addResourceHandlers` 없음. `spring.web.resources` · 업로드 경로 설정 0건 (`application-secret.yml.example` 포함) |
| C15 | 명세 | ✅ `api_spec.md:172` §5 개설 본문에 `imageUrl` 문자열만, 업로드 엔드포인트 없음. §8-3(`:315-325`) 관리자 챌린지 `PUT`은 "챌린지 수정 (개설자와 관계없이)"만 적혀 있고 필드 · 검증 규칙은 미정 |
| C16 | README · todoList의 유형 수 · 시연 표기 | ✅ `README.md`에 챌린지 유형 수 표기 없음(`:32` "학습 습관 챌린지", `:86` 담당표뿐). `todoList.md`(메인 체크아웃)에도 "4종 · 5종" 표기 없음, 시연은 `:187` "[ ] 발표 자료 · 시연 시나리오 준비" 미완 항목뿐. → FB4로 고칠 유형 수 문구는 **없다** |

**지시서 최소 검증 5가지**

| # | 검증 | 결과 | 근거 |
| :-: | :-- | :-- | :-- |
| 1 | §8-4에 학습 화면 이동 버튼이 있었는가, 빠진 이유 | ✅ 없었다. §8-4는 "참여 관리" 버튼만 정의했고, 진행도는 F1301 제출 · 쌍둥이 인증에서 **자동 반영**(§5)되도록 설계해 "어디서 풀지"를 화면이 안내할 필요를 따로 다루지 않았다 ⚠️(이유는 문서 구성으로 추정, 명시 기록 없음) | `challenge_design.md:1245`, C1 |
| 2 | `/problems` · `/wrong-notes` 쿼리 필터 ↔ 챌린지 `category` | ✅ `/problems?category=`는 일치 비교로 지원, 챌린지 영역 허용값 11종(`utils/challenge.js:84-96`, 서버 `normalizeCategory` = 문제 테이블의 실제 영역, `ChallengeService.java:168-176`)이 그대로 맞는다. `/wrong-notes`는 영역 필터 없음 | C3, C4 |
| 3 | 서버 파일 업로드 · 저장 기반, 명세의 업로드 엔드포인트 | ✅ 둘 다 없다 (multipart 설정은 Vision 채점 전달용) | C7, C14, C15 |
| 4 | 현재 더미 기준 목록 첫 화면(진행 중 탭 · 1쪽)의 유형 | ✅ 챌린지 2 · 1 · 4 · 3 = `SOLVE_COUNT` · `WRONG_RESOLVE` · `STUDY_DAYS` · `CORRECT_COUNT` **4유형**, `STREAK_SOLVE` 없음 (5는 예정, 6은 종료 탭) | C9, C11 |
| 5 | 게시글 작성 화면이 외부 초기값을 받을 수 있는가 | ✅ `?problemId=`만 받는다. 유형 · 제목 · 본문은 못 받음 → FB5에 `BoardFormView` 수정 필요 | C12 |

### 15-2. FB1 바로 학습하러 가기

**이동 경로 매핑** (📝 `utils/challenge.js`의 `studyLinkOf(challenge)` 한 곳에서 정한다)

| goalType | 영역 = 전체 | 영역 = 특정 (예: 기하) | 버튼 | 아래 안내 (작은 글씨) |
| :-- | :-- | :-- | :-- | :-- |
| `SOLVE_COUNT` | `/problems` | `/problems?category=기하` | 📝 문제 풀러 가기 | 아직 안 푼 문제를 풀 때마다 1개씩 올라가요. (+ 영역이면 "‘기하’ 문제만 세요.") |
| `CORRECT_COUNT` | `/problems` | `/problems?category=기하` | ✅ 정답 맞히러 가기 | 처음 맞힌 문제만 세요. |
| `STUDY_DAYS` | `/problems` | `/problems?category=…` | 📅 오늘 출석하러 가기 | 오늘 서로 다른 문제 N개를 풀면 출석이에요. (오늘 n개 반영) |
| `STREAK_SOLVE` | `/problems` | `/problems?category=…` | 🔥 오늘 연속 이어가기 | 오늘 서로 다른 문제 N개를 풀면 연속이 이어져요. |
| `WRONG_RESOLVE` | `/wrong-notes` | `/wrong-notes` (영역 필터 없음, C4) | 🔁 오답 클리닉 열기 | 쌍둥이 문제로 극복하면 1개씩 올라가요. (+ 영역이면 "‘기하’ 오답만 세요.") |

- 영역 값은 `encodeURIComponent` 없이 `router.push({ name: 'problems', query: { category } })`로 넘긴다 (라우터가 인코딩). `'전체'`면 `query` 없음.
- 문제 목록에는 "안 푼 문제만" 필터가 없다. 이미 푼 문제는 다시 풀어도 세지 않는다(§5, 원장 중복 방지)는 안내 문구로 대신한다 (📝 화면 변경은 최경환 화면이라 하지 않음).

```js
// utils/challenge.js (변경 예정)
/** 상세 "바로 학습하러 가기" 대상 (§15-2). 영역이 '전체'면 필터 없이 연다. */
export function studyLinkOf(challenge) {
  const area = challenge.category && challenge.category !== ALL_CATEGORY ? challenge.category : null
  if (challenge.goalType === 'WRONG_RESOLVE') {
    return { to: { name: 'wrong-notes' }, icon: '🔁', label: '오답 클리닉 열기',
             hint: `${area ? `‘${area}’ 오답만 세요. ` : ''}쌍둥이 문제로 극복하면 1개씩 올라가요.` }
  }
  const to = { name: 'problems', query: area ? { category: area } : {} }
  const daily = challenge.dailyMin ?? 1
  const byType = {
    SOLVE_COUNT: ['📝', '문제 풀러 가기', '아직 안 푼 문제를 풀 때마다 1개씩 올라가요.'],
    CORRECT_COUNT: ['✅', '정답 맞히러 가기', '처음 맞힌 문제만 세요.'],
    STUDY_DAYS: ['📅', '오늘 출석하러 가기', `오늘 서로 다른 문제 ${daily}개를 풀면 출석이에요.`],
    STREAK_SOLVE: ['🔥', '오늘 연속 이어가기', `오늘 서로 다른 문제 ${daily}개를 풀면 연속이 이어져요.`],
  }
  const [icon, label, base] = byType[challenge.goalType] ?? byType.SOLVE_COUNT
  return { to, icon, label, hint: `${area ? `‘${area}’ 문제만 세요. ` : ''}${base}` }
}
```

**노출 조건** (📝 권장: 진행 중 + `IN_PROGRESS`일 때만 주 버튼)

| 참여 상태 \ 단계 | 예정 (`upcoming`) | 진행 (`ongoing`) | 종료 (`ended`) |
| :-- | :-- | :-- | :-- |
| 비로그인 | 숨김 (주 버튼은 [로그인하고 참여하기]) | 숨김 | 숨김 |
| 미참여 | 숨김 ([참여하기]가 주 버튼) | 숨김 | 숨김 |
| `IN_PROGRESS` | **보조 버튼** · 활성, 안내 "시작일(MM.DD)부터 반영돼요" | **주 버튼** · 활성 + 유형별 안내 | (표시 상태 `FAILED`) 숨김 |
| `COMPLETED` | — (예정에는 완주 불가) | **보조 버튼** "계속 학습하기" · 안내 "완주했어요. 더 풀어도 진행도는 그대로예요." | 숨김 |
| `DROPPED` | 숨김 ([다시 참여하기]가 주 버튼) | 숨김 | 숨김 |
| `displayStatus = FAILED` | — | — | 숨김 (기간이 끝나 반영되지 않음) |

- ❓Q28: 예정 · 완주 상태에도 보조 버튼을 보일지. 권장: **보인다** (학습 유도는 해롭지 않고, 안내 문구로 "진행도에는 안 들어간다"를 분명히 함). 단순화를 원하면 "진행 중 + `IN_PROGRESS`만"으로 줄인다.
- 이동은 `RouterLink`(버튼 모양)라 `busy` 잠금과 무관하게 누를 수 있다. 📝 `busy`일 때도 막지 않는다 (요청과 경합하지 않음).

**버튼 위계 · 배치**

```mermaid
flowchart TB
  P["진행 막대 · 순위 · 등급 사다리"] --> S["🔥 주 버튼: 오늘 연속 이어가기 (btn-primary, 전체 폭)"]
  S --> H["안내 한 줄 (작은 글씨)"]
  H --> R["진행도 새로고침 (btn-secondary)"]
  R --> L["참여 취소 (btn-link, 위험 색 아님)"]
  L --> D["챌린지 삭제 (btn-danger, 개설자만)"]
```

```vue
<!-- ChallengeDetailView.vue div.actions, IN_PROGRESS 분기 맨 위 (변경 예정) -->
<template v-else-if="mine.status === 'IN_PROGRESS'">
  <RouterLink :to="studyLink.to" class="btn btn-block" :class="phase === 'ongoing' ? 'btn-primary' : 'btn-secondary'">
    <span aria-hidden="true">{{ studyLink.icon }}</span> {{ studyLink.label }}
  </RouterLink>
  <p class="hint study-hint">{{ phase === 'upcoming' ? `시작일(${shortDate(challenge.startDate)})부터 반영돼요.` : studyLink.hint }}</p>
  <button v-if="phase === 'ongoing'" type="button" class="btn btn-secondary btn-block" :disabled="!!busy" @click="sync">…진행도 새로고침…</button>
  <button type="button" class="btn btn-link leave-btn" :disabled="!!busy" @click="askLeave">참여 취소</button>
</template>
<template v-else-if="mine.status === 'COMPLETED' && phase === 'ongoing'">
  <RouterLink :to="studyLink.to" class="btn btn-secondary btn-block">계속 학습하기</RouterLink>
  <p class="hint study-hint">완주했어요. 더 풀어도 진행도는 그대로예요.</p>
</template>
```

- [참여 취소]를 `btn-secondary` → `btn-link`(`main.css:201`)로 낮추는 것은 §8-4의 **시각 위계만** 바꾸는 것이라 승인 범위 안으로 본다(동작 · 확인 모달 그대로). ❓Q29.
- 모바일(≤ 900px)은 이미 사이드 카드가 본문 위로 쌓이므로(§8, 현행) 순서만 위와 같으면 된다. 주 버튼은 높이 44px 이상.
- 재사용: 목록 카드는 카드 전체가 링크라 버튼을 넣으면 링크 중첩이 된다 → **넣지 않는다**. 홈 배너의 "가장 가까운 챌린지"(`HomeView.vue:309-326`)에 "이어서 풀기" 링크를 붙이는 것은 ❓Q30 (권장: 이번엔 상세만).

### 15-3. FB2 배너 이미지 입력 방식

| 기준 | **A. URL 유지 + 보강** | B. 로컬 이미지 첨부 | C. 기본 배너 갤러리 + URL |
| :-- | :-- | :-- | :-- |
| 내용 | 폼에 실시간 미리보기, 로드 실패 시 유형별 기본 배너로 대체, 비율 안내(가로 3:1 권장) | 파일 선택 → 서버 저장 → URL 저장 | 프리셋 몇 장 중 고르기 + URL 직접 입력 |
| 구현량 | 작음 (프론트 2화면) | 큼 (업로드 API · 저장소 · 정적 서빙 · 정리 작업 · 프론트) | 중간 (프리셋 자산 · 저장 값 규칙 · 서버 검증 변경) |
| 명세 영향 | 없음 | **새 엔드포인트** (`POST /api/uploads/images` 등) → R2 "새 엔드포인트 없음"과 충돌 | 저장 값을 상대 경로나 키로 하면 `imageUrl` 의미 확장 → 검증 변경 · 명세 문구 추가 |
| 보안 | 지금과 같음 (`https?://`만, `javascript:` · `data:` 차단 유지, `no-referrer`) | 확장자 · MIME · 매직 바이트 · 크기 · 재인코딩, 경로 탐색, 저장소 권한, 악성 SVG 차단 등 새 공격면 | 프리셋은 안전, URL 부분은 A와 같음 |
| 시연 품질 | 깨진 이미지가 사라지고 미리보기로 확인 가능. 이미지 없어도 유형별 배너가 예쁘게 보임 | 가장 좋음 | 좋음 |
| 저장 · 정리 부담 | 없음 (외부 이미지가 사라지면 기본 배너) | 저장 용량 · 고아 파일 정리 작업 · 백업 · 배포 환경별 경로 · 챌린지 삭제 시 파일 삭제 | 프리셋 자산을 `public/`에 두고 관리 (정리 작업 없음) |
| 관리자 수정 API(F1320 `PUT`) 일관성 | 같은 검증 함수를 쓰면 끝 (규칙 하나) | 관리자도 업로드 엔드포인트를 거쳐야 하고, 이미지 교체 시 옛 파일 정리 규칙이 필요 | 프리셋 키와 URL 두 형식을 관리자 `PUT`도 받아야 함 → 검증 규칙 두 갈래 |

- 그 밖의 대안 D. 이미지 입력 없애고 유형별 기본 배너만: 구현은 가장 작지만 기존 `imageUrl` 데이터 · 명세 필드를 쓰지 않게 되고 꾸미기 기능이 사라져 피드백 취지와 어긋난다 → 제외.

📝 **권장: A.** 저장소 기반이 없고(C7), B는 R2와 정면 충돌한다. C의 장점(이미지 없이도 보기 좋음)은 **"`imageUrl`이 비었거나 로드에 실패하면 유형별 기본 배너"**로 A 안에서 얻을 수 있어, 저장 값의 의미를 바꿀 필요가 없다.

- **서버 검증 변경 없음.** `imageUrl` 의미(외부 절대 URL, 선택값)와 규칙(`^https?://\S+$`, 500자)을 그대로 둔다 → 하위 호환. `javascript:` · `data:` · 상대 경로는 계속 거절.
- ⚠️ 배포가 https면 `http://` 이미지는 브라우저가 섞인 콘텐츠로 막거나 경고할 수 있다. 📝 서버는 그대로 허용(기존 값 호환)하고, 폼에 "https 주소를 권장해요" 안내만 둔다. https만 허용하도록 좁히는 것은 기존 데이터를 거절하는 변경이라 ❓Q31.
- 관리자 수정(`PUT /api/admin/challenges/{id}`)은 아직 구현되지 않았다(C8). 구현할 때 같은 검증 함수를 쓴다고 적어 둔다.
- B를 고른다면(❓Q27) `api_spec.md` §5에 넣을 문구 초안 (확정 아님, R2 예외 승인 필요):

  ```markdown
  | F1312 | `POST` | `/api/challenges/images` | O | 챌린지 배너 이미지 업로드 (`multipart/form-data`, 필드 `image`, jpg · png · webp, 2MB 이하) → `201 { imageUrl }`. 서버가 다시 인코딩해 메타데이터를 지우고 UUID 파일명으로 저장한다. 돌려준 `imageUrl`을 개설 본문에 넣는다. 24시간 안에 챌린지에 쓰이지 않은 파일은 지운다 |
  ```

- B를 고른다면 그 밖에 필요한 것: 명세 추가(예: `POST /api/challenges/images`, 인증 O, `multipart/form-data` `image` ≤ 2MB, jpg/png/webp만, 서버에서 재인코딩해 메타데이터 제거, UUID 파일명, 응답 `{ imageUrl }`), 저장 위치(로컬 `uploads/challenge/` + 정적 서빙 또는 S3), 정리 정책(챌린지에 쓰이지 않은 파일 24시간 뒤 삭제, 챌린지 삭제 시 파일 삭제). → **이 절에서는 확정하지 않는다.**

```vue
<!-- 공통: 배너 이미지 + 실패 시 기본 배너 (변경 예정, components/challenge/ChallengeBanner.vue 신규) -->
<script setup>
import { ref, watch } from 'vue'
const props = defineProps({ imageUrl: String, goalType: String })
const failed = ref(false)
watch(() => props.imageUrl, () => { failed.value = false })
</script>
<template>
  <div class="banner" :class="`banner-${(goalType || 'SOLVE_COUNT').toLowerCase()}`">
    <img v-if="imageUrl && !failed" :src="imageUrl" alt="" referrerpolicy="no-referrer"
         loading="lazy" @error="failed = true" />
    <span v-else class="banner-icon" aria-hidden="true">{{ goalTypeOf(goalType).icon }}</span>
  </div>
</template>
```

- 쓰는 곳: 상세 헤더(지금 `<img>` 자리), 개설 폼 이미지 주소 입력 바로 아래 미리보기(실패 시 "이미지를 불러오지 못했어요. 주소를 확인해 주세요. 그래도 저장할 수 있고, 화면에는 기본 배너가 보여요."). 목록 카드는 지금처럼 이미지 없음(카드 높이 유지) — 카드에도 넣을지는 ❓Q30과 함께.

### 15-4. FB3 추천 템플릿 칩

**템플릿 정의** (📝 프론트 상수 `frontend/src/utils/challengeTemplates.js`. 새 API · DB 없음 — 템플릿은 "폼 기본값 묶음"일 뿐이고 서버는 지금처럼 `POST /api/challenges` 본문만 본다)

| # | 칩 | goalType | category | target | dailyMin | 시작 ~ 종료 (KST 오늘 = T) | 제목 | 설명 |
| :-: | :-- | :-- | :-- | --: | :-: | :-- | :-- | :-- |
| 1 | 🔥 7일 연속 풀기 | `STREAK_SOLVE` | 전체 | 7 | 1 | T ~ T+6 (7일) | 7일 연속 문제 풀기 | 하루 한 문제라도 7일 동안 이어 가요. |
| 2 | 🔁 오답 5개 졸업 | `WRONG_RESOLVE` | 전체 | 5 | — | T ~ T+13 (14일) | 오답 5개 졸업하기 | 오답노트에서 쌍둥이 문제로 5개를 극복해요. |
| 3 | 🎲 확률과 통계 20문항 | `SOLVE_COUNT` | 확률과 통계 | 20 | — | T ~ T+13 (14일) | 확률과 통계 20문항 풀기 | 확률과 통계 문제 20개를 풀어 봐요. |
| 4 | 📅 매일 3문제 2주 출석 | `STUDY_DAYS` | 전체 | 14 | 3 | T ~ T+13 (14일) | 매일 3문제 2주 출석 | 하루에 서로 다른 문제 3개 이상 풀면 출석이에요. |
| 5 | ✅ 기하 정답 10개 | `CORRECT_COUNT` | 기하 | 10 | — | T ~ T+13 (14일) | 기하 정답 10개 모으기 | 기하 문제를 10개 맞혀 봐요. |
| 6 | 📝 한 달 100문제 | `SOLVE_COUNT` | 전체 | 100 | — | T ~ T+29 (30일) | 한 달 100문제 도전 | 30일 동안 서로 다른 문제 100개를 풀어요. |

- 영역 값 '확률과 통계'(425문항) · '기하'(64문항)는 §0-4 실제 값과 같다 ✅. 기하 정답 10개는 문항 수(64)보다 충분히 작다.
- 정원은 모두 "제한 없음", 이미지는 비움(기본 배너, §15-3).

**검증 통과표** (§4-3 서버 규칙과 클라이언트 `validate()`를 함께 대조. 서버 = `ChallengeService` 개설 검증, 클라이언트 = `ChallengeFormView.vue:71-115` "서버 규칙과 같은 검사" — 두 쪽 규칙이 같으므로 한 칸에 적는다. 📝 테스트 T-FB3-2로 서버 쪽을 자동 확인)

| # | 제목 2 ~ 60자 | 시작일: 오늘 ≤ T ≤ 오늘+30 | 기간 상한 1 ~ 90일 | 목표 범위 | 목표 ≤ 기간 일수 (출석 · 연속만) | dailyMin 1 ~ 20 | 영역 허용값 | 결과 (서버 / 클라) |
| :-: | :-: | :-: | :-: | :-- | :-: | :-: | :-- | :-: |
| 1 | 11자 ✓ | T ✓ | 7 ✓ | 연속 1 ~ 7 → 7 ✓ | 7 ≤ 7 ✓ | 1 ✓ | 전체 ✓ | 통과 / 통과 |
| 2 | 10자 ✓ | T ✓ | 14 ✓ | 오답 1 ~ 200 → 5 ✓ | 해당 없음 | 무시(NULL 저장) | 전체 ✓ | 통과 / 통과 |
| 3 | 14자 ✓ | T ✓ | 14 ✓ | 1 ~ 500 → 20 ✓ | 해당 없음 | 무시 | 확률과 통계 ✓ (11종 안) | 통과 / 통과 |
| 4 | 12자 ✓ | T ✓ | 14 ✓ | 출석 1 ~ 14 → 14 ✓ | 14 ≤ 14 ✓ | 3 ✓ | 전체 ✓ | 통과 / 통과 |
| 5 | 13자 ✓ | T ✓ | 14 ✓ | 1 ~ 500 → 10 ✓ | 해당 없음 | 무시 | 기하 ✓ | 통과 / 통과 |
| 6 | 12자 ✓ | T ✓ | 30 ✓ | 1 ~ 500 → 100 ✓ | 해당 없음 | 무시 | 전체 ✓ | 통과 / 통과 |

- 설명은 모두 2000자 이하, 정원 "제한 없음"(검사 생략), 이미지 빈 값(검사 생략).
- 영역 허용값: 클라이언트는 `CHALLENGE_CATEGORIES` 11종 선택지(`utils/challenge.js:84-96`), 서버는 문제 테이블의 실제 영역 집합(`ChallengeService.java:168-176`) → 템플릿 상수에 오타가 있으면 서버가 `400 INVALID_CHALLENGE_CATEGORY`. 📝 단위 테스트(T-FB3-0)로 템플릿 영역 ⊂ `CHALLENGE_CATEGORIES`를 확인한다.

- 시작일은 📝 **오늘(T)**: 템플릿 1 · 4는 "오늘부터 이어 가기"가 자연스럽고, 서버는 `start ≥ 오늘`을 허용한다. ⚠️ 자정 직전에 칩을 누르고 자정 뒤 제출하면 시작일이 어제가 되어 `400 startDate`가 난다 → 날짜는 **칩을 누를 때가 아니라 제출 직전에 한 번 더 확인**하고, 어제가 됐으면 서버 오류 메시지를 그대로 보여 준다(기본 폼도 같은 문제를 이미 가지고 있음).
- 상한(Q6): 템플릿도 일반 개설이라 개설 3개 · 참여 10개 상한을 똑같이 받는다. `409` 메시지를 그대로 보여 준다.

**동작 규칙**

| 상황 | 동작 |
| :-- | :-- |
| 칩 클릭, 폼이 처음 상태 | 바로 채움 (유형 · 영역 · 목표 · 하루 기준 · 기간 · 제목 · 설명). 정원 · 이미지는 건드리지 않음 |
| 칩 클릭, 사용자가 이미 값을 바꿈 (`isDirty`) | 📝 확인 모달 "입력한 내용을 템플릿으로 바꿀까요?" [바꾸기] [그대로 두기] |
| 칩으로 채운 뒤 값을 고침 | 칩 선택 표시를 끈다 (선택 칩 = 현재 폼이 템플릿 값과 같을 때만 `aria-pressed="true"`) |
| 칩으로 채운 상태에서 이탈 | 📝 dirty로 본다 → 기존 이탈 경고 (칩을 눌렀다는 건 개설 의사가 있었다는 뜻) |
| 제목 중복 | 허용 (지금도 제목 유일 제약 없음, 사용자가 고칠 수 있음) |
| 제출 | 📝 **칩은 채우기만 한다.** 사용자가 미리보기를 보고 [챌린지 열기]를 눌러야 제출 (오개설 · 상한 소진 방지). "원클릭"은 "한 번에 다 채움"으로 해석 (❓Q32) |
| 모바일 | 칩 줄은 한 줄 가로 스크롤(`overflow-x: auto`, `scroll-snap`), 데스크톱은 줄바꿈. 칩 높이 36px 이상 |

```js
// utils/challengeTemplates.js (변경 예정)
import { addDays, todayKst } from './challenge'
export const CHALLENGE_TEMPLATES = [
  { key: 'streak7', icon: '🔥', label: '7일 연속 풀기', goalType: 'STREAK_SOLVE', category: '전체',
    targetCount: 7, dailyMin: 1, days: 7, title: '7일 연속 문제 풀기', description: '하루 한 문제라도 7일 동안 이어 가요.' },
  // … 표의 2 ~ 6
]
/** 템플릿 → 폼 값 (시작일은 KST 오늘) */
export function templateToForm(t, today = todayKst()) {
  return { goalType: t.goalType, category: t.category, targetCount: t.targetCount,
           dailyMin: t.dailyMin ?? 3, startDate: today, endDate: addDays(today, t.days - 1),
           title: t.title, description: t.description }
}
```

```vue
<!-- ChallengeFormView.vue 폼 맨 위 (변경 예정) -->
<div class="template-chips" role="group" aria-label="추천 템플릿">
  <button v-for="t in CHALLENGE_TEMPLATES" :key="t.key" type="button" class="chip"
          :aria-pressed="selectedTemplate === t.key" @click="applyTemplate(t)">
    <span aria-hidden="true">{{ t.icon }}</span> {{ t.label }}
  </button>
</div>
```

### 15-5. FB4 시연용 `STREAK_SOLVE` 공식 챌린지 더미

**첫 화면 노출 검증** (진행 중 탭 · 한 쪽 12개 · 공식 먼저 · 종료 임박순, C11)

| 순서 | ID | 유형 | 공식 | 기간 (CURDATE 기준) | 비고 |
| :-: | :-: | :-- | :-: | :-- | :-- |
| 1 | **7** | `STREAK_SOLVE` | ✓ | -3 ~ +11 | 공식끼리는 종료 임박순 → 7이 2보다 먼저 |
| 2 | 2 | `SOLVE_COUNT` | ✓ | -5 ~ +25 | |
| 3 | 1 | `WRONG_RESOLVE` | | -3 ~ +10 | |
| 4 | 4 | `STUDY_DAYS` | | -2 ~ +12 | |
| 5 | 3 | `CORRECT_COUNT` | | 0 ~ +14 | 오늘 시작이라 진행 중에 들어감 ✅ (`start_date <= 오늘`) |

→ 첫 화면 5장 = 5유형 모두 ✅. (로컬 DB에 다른 진행 중 챌린지가 많으면 7개 넘게 쌓여도 12개 안이라 첫 쪽에 남는다. 공식 2장은 항상 맨 위.)

**INSERT 스니펫** (변경 예정, `dummy_data.sql` 4절)

```sql
-- 챌린지 7: 공식 연속 챌린지 (STREAK_SOLVE, 007 필요). 공식은 관리자 API(F1320)가 아직 없어 더미로 만든다 (§13 C12).
--   개설자는 챌린지 2 와 같이 회원 1 (더미에 관리자 회원이 없음, is_official 만으로 공식 표시)
  (7, 1, '공식 7일 연속 풀기 챌린지', '하루에 한 문제라도 7일 동안 이어 가요. 끊겨도 최고 기록은 남아요.', '전체',
   'STREAK_SOLVE', 7, 1, NULL, DATE_SUB(CURDATE(), INTERVAL 3 DAY), DATE_ADD(CURDATE(), INTERVAL 11 DAY), 1)
-- 참여: 회원 1 (연속 기록 시연), 회원 2 (랭킹 2위 · 0일)
  (9,  7, 1, 0, 0.00, 'IN_PROGRESS', DATE_SUB(CURDATE(), INTERVAL 3 DAY), DATE_SUB(CURDATE(), INTERVAL 3 DAY)),
  (10, 7, 2, 0, 0.00, 'IN_PROGRESS', DATE_SUB(CURDATE(), INTERVAL 3 DAY), DATE_SUB(CURDATE(), INTERVAL 3 DAY))
-- 원장: 기간 안 서로 다른 문제 dailyMin(1)개 이상 푼 날 → D:날짜 (챌린지 4 와 같은 식)
INSERT IGNORE INTO challenge_progress_log (participant_id, unit_key, activity_date, source_detail_id)
SELECT 9, CONCAT('D:', x.day), x.day, x.source_detail_id
FROM (SELECT DATE(d.solved_at) AS day, MIN(d.detail_id) AS source_detail_id
      FROM study_log_detail d
      WHERE d.member_id = 1 AND d.solved_at >= DATE_SUB(CURDATE(), INTERVAL 3 DAY)
      GROUP BY DATE(d.solved_at)
      HAVING COUNT(DISTINCT d.problem_id) >= 1) x;
-- current_count: 연속형은 행 수가 아니라 최장 연속 (§14-4). SQL 로 최장 연속을 구한다 (날짜 - 순번 = 같은 묶음)
UPDATE challenge_participant cp
JOIN (SELECT participant_id, MAX(len) AS best
      FROM (SELECT participant_id, COUNT(*) AS len
            FROM (SELECT participant_id, activity_date,
                         DATE_SUB(activity_date, INTERVAL ROW_NUMBER() OVER (PARTITION BY participant_id ORDER BY activity_date) DAY) AS grp
                  FROM challenge_progress_log WHERE participant_id IN (9, 10) AND activity_date IS NOT NULL) s
            GROUP BY participant_id, grp) r
      GROUP BY participant_id) b ON b.participant_id = cp.participant_id
JOIN challenge c ON c.challenge_id = cp.challenge_id
SET cp.current_count = LEAST(b.best, c.target_count),
    cp.progress_rate = ROUND(LEAST(b.best, c.target_count) * 100 / c.target_count, 2);
```

- ⚠️ 윈도 함수를 `INTERVAL` 식 안에 쓰는 부분은 구현 때 MySQL 8.4에서 실행해 확인한다 (안 되면 `TO_DAYS(activity_date) - ROW_NUMBER()`로 묶는다).
- 📝 기존 "원장 행 수로 다시 계산" UPDATE(`dummy_data.sql` 4절)는 참여 1 ~ 8에만 쓰고, 9 · 10은 위 최장 연속 UPDATE를 쓴다. 원장 재구성 `DELETE … BETWEEN 1 AND 8`과 등급 이관 `BETWEEN 1 AND 8`은 **`1 AND 10`**으로 넓힌다.

**풀이 기록 · 연속 기록이 의미 있게 보이도록** (❓Q33)

지금 회원 1의 풀이 날짜는 D-4 · D-2 · D0(`dummy_data.sql:22-27`)라 집계 기간(D-3 ~) 안에서는 **D-2, D0 → 최장 1일, 현재 1일**로 밋밋하다. 📝 정답 풀이 2건(오답노트 아님)을 더하면 D-3 ~ D0 **4일 연속 → 실버**(목표 7: 2 · 4 · 6 · 7)가 된다.

| 날짜 | 기존 풀이 | 추가 (📝) | 연속 |
| :-- | :-- | :-- | :-: |
| D-3 | — | 1건 (`log_id` 4, 정답) | 1 |
| D-2 | 3건 (detail 4 ~ 6) | — | 2 |
| D-1 | — | 1건 (`log_id` 5, 정답) | 3 |
| D0 | 2건 (detail 7 · 8) | — | 4 |

- 추가 행은 `solved_at = DATE_SUB(CURDATE(), INTERVAL n DAY) + INTERVAL 10 HOUR`(자정 경계 회피), 문제는 기존과 겹치지 않는 실존 ID, `submitted_answer`는 그 문제의 정답(구현 때 조회해 고정), `is_wrong_note = 0`.
- 부수 효과(⚠️ 확인 필요): 챌린지 2(`SOLVE_COUNT`, D-5 ~) 회원 1 진행이 8 → 10, 챌린지 4(`STUDY_DAYS`, 하루 3문제)는 하루 1건이라 변화 없음, **대시보드 잔디 · 통계(최경환 화면)에 회원 1의 학습일 2일이 늘어난다.** 오답노트 수는 그대로.
- ⚠️ 더미 회원 1 · 2는 로그인할 수 없어(C9) 시연 계정의 "내 진행"에는 안 보이고, **랭킹(4/7 · 실버 아이콘)과 목록 카드**로만 보인다. 시연 계정의 연속 기록까지 보이려면 시연 계정 기준 더미가 필요하다(이번 범위 밖, ❓Q33에 함께).

**적재 순서와 멱등성**

| 위험 | 대책 (📝) |
| :-- | :-- |
| 007 전 DB에 넣으면 챌린지 7 INSERT가 CHECK 위반, 그 전 INSERT는 이미 들어감(C10) | 파일 맨 위에 **가드 한 줄**: `SELECT 1 FROM challenge_tier_log LIMIT 0;` — 007 전이면 `1146 Table doesn't exist`로 **아무것도 넣기 전에** 멈춘다 (007이 테이블과 CHECK를 함께 바꾸므로 테이블 존재 = CHECK 갱신됨) + 주석 "007 먼저 적용" |
| 재실행 | 챌린지 · 참여는 `ON DUPLICATE KEY UPDATE`, 원장 · 등급은 `DELETE … BETWEEN 1 AND 10` 후 다시 만듦, 풀이 · 세션은 `ON DUPLICATE KEY UPDATE` → 두 번 실행해도 같다 (T-FB4-3) |
| 실행 순서 문서화 | `dummy_data.sql` 머리 주석: `schema.sql`(새 DB) 또는 `006` → `007`(기존 DB) 다음에 실행 |

**문서 갱신 위치**: README에는 유형 수 표기가 없다(✅ 검색 0건). 별도 시연 시나리오 문서도 없다(✅ `docs/` 목록). `api_spec.md` §5 유형표는 이미 5종. → 갱신할 곳은 `dummy_data.sql` 주석뿐이다.

### 15-6. FB5 (선택) 완주 인증글 공유

- **노출**: 내 참여가 `COMPLETED`인 상세 화면의 내 진행 카드, 완주 문구 아래 보조 버튼 "🎉 완주 인증하기". 랭킹의 다른 사람 행에는 없음. 종료된 뒤에도 보인다(완주는 사라지지 않음).
- **방식**: `/boards/new`로 이동하며 게시판 유형 `FREE`와 제목 · 본문 초안을 채운다. 새 API 없음. 작성 화면은 지금 `?problemId=`만 읽는다(C12) → **`BoardFormView.vue` 수정 필요**(김영효 담당).

| 방식 | URL 길이 | 새로고침 | 개인정보 · 공유 | 판단 |
| :-- | :-- | :-- | :-- | :-- |
| 쿼리에 제목 · 본문 전체 | 본문이 길면 수 KB | 유지 | 초안 문구가 주소창 · 방문 기록 · 로그에 남음 | ✗ |
| **쿼리에 `fromChallenge={id}`만** | 짧음 | 유지 (초안을 상세 API로 다시 만든다) | 챌린지 ID만 (공개 정보) | 📝 권장 |
| 라우트 `state` (`history.state`) | 없음 | ⚠️ 새로고침은 대체로 유지되지만 새 탭 · 주소 복사로는 사라짐 | 남지 않음 | 차선 |
| `sessionStorage`에 초안 저장 후 이동 | 없음 | 같은 탭에서 유지 | 남지 않음, 그러나 다 쓴 뒤 지우는 정리 코드 · 다른 챌린지 초안이 남는 경우 처리 필요 | ✗ (상태 관리만 늘어남) |

📝 `/boards/new?fromChallenge=7` → 작성 화면이 `getChallenge(7)`을 불러 **내 참여가 `COMPLETED`일 때만** 초안을 채운다(아니면 무시). 유형 `FREE`, 이탈 경고 기준(`initialSnapshot`)은 초안을 채운 **뒤** 잡는다(손대지 않으면 그냥 나갈 수 있음).

```text
제목: [챌린지 완주] {챌린지 제목}
본문:
‘{챌린지 제목}’ 챌린지를 완주했어요! 🎉
- 목표: {goalSentence 요약, 예: 하루 1문제 · 7일 연속}
- 완주일: {completedAt yyyy.MM.dd}
- 등급: {등급 이름}
- 챌린지 보기: {location.origin}/challenges/{id}
```

- XSS: 제목 · 설명은 사용자 입력이지만 게시글 본문은 `MathContent` `text` 모드(이스케이프)로 그린다(C12) → 안전 ✅. 제목은 200자 제한(`BoardFormView.vue:10`) 안(챌린지 제목 ≤ 60자 + 9자).
- 중복 공유: 📝 **막지 않는다.** 글 작성은 사용자가 직접 확인 · 제출하고, 게시글 남용은 기존 관리자 숨김 기능으로 다룬다. 막으려면 게시글 ↔ 챌린지 연결 컬럼이 필요해 스키마 변경이 된다.
- 우선순위 낮음 → 체크리스트 ⑤ 별도 커밋.

### 15-7. 영향 범위

| 파일 | 변경 | 항목 | 담당 |
| :-- | :-- | :-- | :-- |
| `frontend/src/utils/challenge.js` | `studyLinkOf` 추가 | FB1 | 김영효 |
| `frontend/src/views/challenge/ChallengeDetailView.vue` | 학습 바로가기 · 위계 · 배너 컴포넌트 사용 · (FB5) 공유 버튼 | FB1 · FB2 · FB5 | 김영효 |
| `frontend/src/components/challenge/ChallengeBanner.vue` (신규) | 이미지 + 실패 시 기본 배너 | FB2 | 김영효 |
| `frontend/src/utils/challengeTemplates.js` (신규) | 템플릿 상수 · `templateToForm` | FB3 | 김영효 |
| `frontend/src/views/challenge/ChallengeFormView.vue` | 칩 줄, 적용 · 확인 모달, 이미지 미리보기 · https 안내 | FB2 · FB3 | 김영효 |
| `frontend/src/views/community/BoardFormView.vue` | `?fromChallenge=` 초안 (선택) | FB5 | 김영효 |
| `docs/dummy_data.sql` | 가드 · 챌린지 7 · 참여 9 · 10 · 원장 · 최장 연속 UPDATE · (Q33) 풀이 2건 | FB4 | 김영효 (풀이 기록 추가는 **최경환 확인**: 대시보드 시연 값 변경) |
| `frontend/src/views/problem/ProblemListView.vue` | **변경 없음** (`?category=` 이미 지원) | FB1 | 최경환 |
| `frontend/src/views/wrongnote/WrongNoteListView.vue` | **변경 없음** (영역 필터 없음, 필터 없이 이동) | FB1 | 최경환 |
| `backend/**`, `docs/schema.sql`, `docs/api_spec.md`, `docs/migrations/**` | **변경 없음** (권장안 A 기준) | — | — |

### 15-8. 테스트 ID 초안

| ID | 시나리오 | 기대 |
| :-- | :-- | :-- |
| T-FB1-1 | `studyLinkOf` 5유형 × (전체 · 특정 영역) | 표 §15-2 매핑과 같음, 전체면 `query` 비어 있음 |
| T-FB1-2 | 진행 중 + `IN_PROGRESS` | 주 버튼 노출 · 새로고침 · 참여 취소보다 위, 클릭 → `/problems?category=기하` |
| T-FB1-3 | 비로그인 · 미참여 · `DROPPED` | 학습 버튼 없음, 기존 주 버튼 그대로 |
| T-FB1-4 | 종료 챌린지 (`FAILED` · `COMPLETED`) | 학습 버튼 없음 |
| T-FB1-5 | 예정 + `IN_PROGRESS` / 진행 중 + `COMPLETED` (Q28) | 보조 버튼 + "시작일부터 반영돼요" / "계속 학습하기" |
| T-FB1-6 | `WRONG_RESOLVE` | `/wrong-notes`로 이동(필터 없음), 영역이 있으면 안내에 영역 표시 |
| T-FB1-7 | `busy`(새로고침 중) | 학습 버튼은 눌림, 새로고침 · 취소는 잠김 |
| T-FB2-0 | 정상 `https://` 이미지 URL 입력 | 폼 미리보기에 이미지, 저장 후 상세 헤더에 같은 이미지 |
| T-FB2-1 | 깨진 이미지 URL | 상세 · 폼 미리보기 모두 유형별 기본 배너, 콘솔 오류 외 깨진 아이콘 없음 |
| T-FB2-2 | 악성 값 `javascript:alert(1)` · `data:image/svg+xml,…` · 상대 경로 `/x.png` | 프론트 · 서버 모두 거절 `400 imageUrl` (기존 동작 유지), 화면에 실행 · 표시 없음 |
| T-FB2-3 | 형식 위반: 501자 URL · 공백이 든 URL · `ftp://` | 프론트 · 서버 모두 `400 imageUrl` |
| T-FB3-0 | 템플릿 상수 (단위) | 영역 ⊂ `CHALLENGE_CATEGORIES`, 제목 길이 · 목표 범위 · 목표 ≤ 기간 만족 |
| T-FB3-1 | 칩 6개 각각 클릭 | 폼 값이 표와 같음, 미리보기 카드 갱신 |
| T-FB3-2 | 6개 템플릿을 그대로 서버에 제출 (자동, `ChallengeServiceCommandTest`) | 모두 `201` (검증 통과표) |
| T-FB3-3 | 값 입력 후 칩 클릭 | 확인 모달, [그대로 두기] 시 값 유지 |
| T-FB3-4 | 칩 적용 후 목표 수정 | 칩 선택 표시 해제, 이탈 시 경고 |
| T-FB3-5 | 개설 상한 3개 상태에서 템플릿 제출 | `409` 메시지 표시 |
| T-FB3-7 | 칩 적용 직후 [취소] · 다른 메뉴로 이동 | 이탈 경고 모달 (기존 `onBeforeRouteLeave`) |
| T-FB3-6 | 375px | 칩 줄 가로 스크롤, 페이지 가로 넘침 없음 |
| T-FB4-1 | 007 적용 DB에 더미 실행 | 진행 중 탭 첫 쪽에 5유형, 순서 7 · 2 · 1 · 4 · 3 |
| T-FB4-2 | 챌린지 7 상세 | 회원 1 최장 연속 = 원장 최장 연속(Q33 채택 시 4, 실버), 랭킹 2명 |
| T-FB4-3 | 더미 두 번 실행 | 챌린지 · 참여 · 원장 · 등급 행과 값 동일 |
| T-FB4-5 | 진행도 ↔ 원장 일치 (SQL) | 참여 1 ~ 10 모두 `current_count = LEAST(측정값(원장), 목표)` (§3 불변식, 연속형은 최장 연속) |
| T-FB4-4 | 007 전 DB에 더미 실행 | 가드 줄에서 `1146`으로 멈추고 **어떤 행도 바뀌지 않음** |
| T-FB5-1 | `COMPLETED` 상세 → 완주 인증하기 | `/boards/new?fromChallenge=id`, 유형 자유 · 제목 · 본문 초안 |
| T-FB5-0 | 비로그인 · 미참여 · `IN_PROGRESS` · `DROPPED` · 다른 사람이 완주한 챌린지 상세 | [완주 인증하기] 없음 (내 참여가 `COMPLETED`일 때만) |
| T-FB5-2 | `?fromChallenge=`에 완주하지 않은 · 없는 챌린지 | 초안 없음, 빈 작성 화면 |
| T-FB5-3 | 제목에 `<script>alert(1)</script>` · `&lt;` · 따옴표 · 이모지가 든 챌린지로 공유 | 작성 화면 입력칸 · 게시 후 본문에 글자 그대로 보임, 실행 안 됨, 200자 안 |

### 15-9. 확인 필요 사항 (Q27 ~)

| Q | 질문 | 권장안 | 근거 |
| :-- | :-- | :-- | :-- |
| Q27 | 배너 이미지 입력 방식 | **A. URL 유지 + 미리보기 + 실패 시 유형별 기본 배너** | 업로드 저장소 없음(C7), B는 새 엔드포인트로 R2 충돌, C의 장점은 A의 기본 배너로 얻음. 서버 · 명세 변경 0 |
| Q28 | 예정 · 완주 상태에도 학습 버튼(보조) | **보인다** (안내 문구로 반영 여부 명시) | 학습 유도는 무해, 시연 흐름 끊기지 않음 |
| Q29 | [참여 취소]를 `btn-link`로 낮춤 (§8-4 시각 위계 조정) | **낮춘다** | 주 버튼이 하나여야 행동이 분명함. 동작 · 확인 모달은 그대로 |
| Q30 | 홈 배너 · 목록 카드에도 학습 링크 / 배너 이미지 | **이번엔 상세만** | 카드는 링크 중첩, 홈은 다른 기능과 공유 영역 |
| Q31 | 이미지 URL을 https만 허용으로 좁히기 | **좁히지 않음** (폼 안내만) | 기존 값 · 요청을 거절하는 하위 비호환 변경 |
| Q32 | "원클릭"의 뜻 | **한 번에 채우고 사용자가 확인 후 제출** | 오개설 · 개설 상한(3개) 소진 방지 |
| Q33 | 연속 시연용 풀이 기록 2건 추가 (회원 1의 학습일 +2) | **추가** (최경환에게 대시보드 값 변화 공유) | 추가 없으면 최장 1일로 연속 기능이 안 보임. 시연 계정 전용 더미는 별도 |
| Q34 | FB5 이번 범위 포함 여부 | **포함하되 마지막 커밋** (여유 없으면 제외) | 새 API 없음, `BoardFormView` 소폭 수정 |
| Q35 | 템플릿 시작일 = 오늘 vs 내일 | **오늘** | 연속 · 출석은 오늘부터가 자연스럽고 서버가 허용 |

**명세 변경이 필요한 항목**: 권장안(Q27 = A) 기준 **없음**. Q27에서 B를 고르면 `api_spec.md`에 업로드 엔드포인트 추가가 필요하다(§15-3 초안, R2 예외 승인 필요).

### 15-10. 구현 순서 체크리스트

**준비**: 작업 폴더 `resolve-challenge-feedback`(워크트리), 브랜치 `feat/challenge-feedback`(`origin/main` `2bb923e` → 설계 커밋). 커밋은 아래 단위마다 하나, 한국어 Conventional Commits + `Co-Authored-By`. push · MR은 지시가 있을 때만. ①은 Q28 · Q29, ③은 Q27 · Q31, ④는 Q33, ⑤는 Q34가 정해진 뒤 시작한다.

**공통 검증 명령** (단계마다)

```bash
cd backend && ./gradlew test
cd frontend && npx vite build && npx oxlint . && npx eslint .   # npm run lint 는 --fix 라 쓰지 않는다
```

| 순서 | 커밋 (예시 메시지) | 바꾸는 파일 | 자동 검증 | 수동 확인 (브라우저, 1280px · 375px) |
| :-: | :-- | :-- | :-- | :-- |
| ① | `feat(frontend): 챌린지 상세에 바로 학습하러 가기 버튼 추가` | `utils/challenge.js`, `ChallengeDetailView.vue` | 공통 명령 | 5유형 × 전체 · 특정 영역 이동 경로, 비로그인 · 미참여 · `IN_PROGRESS` · `COMPLETED` · `DROPPED` × 예정 · 진행 · 종료 노출표(§15-2) 그대로인지, 새로고침 중에도 학습 버튼 눌림 (T-FB1-1 ~ 7) |
| ② | `feat(frontend): 챌린지 개설 폼에 추천 템플릿 칩 추가` + `test(challenge): 추천 템플릿 개설 검증 테스트` | `utils/challengeTemplates.js`(신규), `ChallengeFormView.vue`, `ChallengeServiceCommandTest`(템플릿 6개 본문으로 개설 → 통과) | 공통 명령 | 칩 6개 값 · 미리보기, 입력 후 칩 → 확인 모달, 칩 뒤 수정 → 선택 해제, 이탈 경고, 개설 상한 409, 375px 가로 스크롤 (T-FB3-0 ~ 7) |
| ③ | `feat(frontend): 챌린지 배너 이미지 미리보기 · 기본 배너` | `components/challenge/ChallengeBanner.vue`(신규), `ChallengeDetailView.vue`, `ChallengeFormView.vue` | 공통 명령 (서버 검증 테스트 기존 것 통과 확인) | 정상 URL · 깨진 URL · `javascript:` · `data:` · 501자 (T-FB2-0 ~ 3) |
| ④ | `chore(docs): 더미에 STREAK_SOLVE 공식 챌린지 추가` | `docs/dummy_data.sql` | 아래 DB 절차 | 진행 중 탭 첫 화면 5유형 · 순서 7 · 2 · 1 · 4 · 3, 챌린지 7 랭킹 · 등급 (T-FB4-1 ~ 5) |
| ⑤ | (선택) `feat(frontend): 챌린지 완주 인증글 공유` | `ChallengeDetailView.vue`, `views/community/BoardFormView.vue` | 공통 명령 | 완주자만 노출, 초안 채움, 특수문자 · 스크립트 제목 (T-FB5-0 ~ 3) |

**④ DB 절차** (로컬 `resolve_db`를 바꾸므로 실행 직전에 SQL과 백업 계획을 보여 주고 승인받는다)

1. 백업: `mysqldump`로 `challenge` · `challenge_participant` · `challenge_progress_log` · `challenge_tier_log` · `study_log` · `study_log_detail`을 `db_backups/resolve_db_challenge_before_fb4_<YYYYMMDD_HHMM>.sql`에 (기존 백업 파일은 건드리지 않음).
2. 007 적용 확인: `SHOW TABLES LIKE 'challenge_tier_log'` 1행.
3. `mysql --default-character-set=utf8mb4 resolve_db < docs/dummy_data.sql` **두 번** 실행 → 두 번째 뒤 행 수 · 값 비교 (T-FB4-3).
4. 진행도 ↔ 원장 검증 SQL (T-FB4-5), 목록 API `GET /api/challenges?status=ongoing&size=12` 첫 5개 유형 확인 (T-FB4-1).
5. 007 미적용 동작(T-FB4-4)은 실제 DB 대신 빈 임시 스키마에 `schema.sql` 이전 버전 + 가드 줄로 확인하고 임시 스키마를 지운다.

**진행 기록** (커밋마다 갱신)

- [x] ① 상세 "바로 학습하러 가기" — `studyLinkOf`, 노출(진행 중 `IN_PROGRESS` 주 버튼 · 시작 전 `IN_PROGRESS` / 진행 중 `COMPLETED` 보조 버튼), [참여 취소] 글자 링크(Q29). `./gradlew test` 366/366, `vite build` · `oxlint` · `eslint` 통과
- [x] ② 추천 템플릿 칩 — `utils/challengeTemplates.js`, 칩 줄 · 덮어쓰기 확인 모달 · 선택 표시(폼 값이 템플릿 그대로일 때만) · 375px 가로 스크롤. T-FB3-2는 `ChallengeServiceQueryTest`에 넣었다(개설 테스트가 있는 곳, 설계의 `CommandTest`에서 바뀜). `./gradlew test` 367/367, T-FB1-1 · T-FB3-0 모듈 검사 22/22 PASS
- [x] ③ 배너 이미지 미리보기 · 기본 배너 — `ChallengeBanner.vue`(이미지 · `@error` 시 유형별 기본 배너), 상세 헤더 교체, 폼 주소 아래 미리보기 · 실패 안내 · "https 권장" 안내 (Q31). 서버 · 명세 변경 없음
- [x] ④ 더미 `STREAK_SOLVE` 공식 챌린지 — `dummy_data.sql` 파일만 (로컬 `resolve_db` 적재는 승인 후). 가드 줄 · 챌린지 7 · 참여 9 · 10 · 원장 · 최장 연속 UPDATE · 범위 `1 AND 10`.
  - 설계에서 바뀐 점: 연속 시연 풀이를 **2건 → 4건**(D-3 ~ 오늘 하루 1건, 번호 `log_id` · `detail_id` 901 ~ 904)으로 했다. 3절 풀이는 다시 실행해도 `solved_at`이 바뀌지 않아(처음 적재한 날짜 고정) 오래된 DB에서는 D-2 · 오늘 풀이가 없기 때문이다. 4건만으로 어느 DB에서나 4일 연속(실버)이 된다. 4 · 5번은 로컬 DB에서 다른 회원 기록이 쓰고 있어 901번대를 쓴다.
  - 부수 효과 (새 DB 기준): 챌린지 2 회원 1 진행 8 → 12, 챌린지 4 출석 1 → 2일(오늘 3문제가 됨), 회원 1 학습일 +2 (오래된 DB는 +4).
  - 임시 스키마(`resolve_fb4_scratch`, 확인 후 삭제)에서 확인: T-FB4-4 가드 `1146`으로 멈추고 행 변화 0 ✅, T-FB4-3 두 번 실행 결과 동일 ✅, T-FB4-1 진행 중 정렬 7 · 2 · 1 · 4 · 3 ✅, T-FB4-5 참여 1 ~ 10 진행도 = 원장 측정값, 참여 9 = 4일 · 브론즈 · 실버 ✅
- [x] ⑤ 완주 인증글 공유 — 상세 [완주 인증하기](내 참여 `COMPLETED`, 끝난 뒤에도), `/boards/new?fromChallenge=id`, 작성 화면이 상세 API로 완주 여부를 확인하고 자유 게시판 초안을 채움 (`completionShareDraft`). 사용자 문자열은 `v-html` 없이 그려짐(`MathContent` 외 `v-html` 0건). `./gradlew test` 367/367, 초안 모듈 검사 PASS

**로컬 DB 적재 · 화면 확인 결과** (2026-12-15 KST, 사용자 승인 "Approve full load")

- 백업 `db_backups/resolve_db_challenge_before_fb4_20261215_1352.sql` (챌린지 · 학습 기록 · 게시판 · 회원 · 팔로우 10개 테이블) 뒤 `dummy_data.sql` 전체를 `resolve_db`에 두 번 실행. 적재 전 챌린지 1 참여 1 · 2의 진행 8 · 5와 레거시 원장 13행 · 등급 1행은 원장 재구성으로 0이 됐다(백업에 남음).
- 시험 계정 `smoke_f01`(회원 78)로 화면 확인 → 끝난 뒤 회원 삭제(연쇄 삭제)로 챌린지 37 ~ 39 · 게시글 46 · 풀이 · 참여를 모두 지움. 지운 뒤 챌린지 · 참여 · 원장 · 등급 · 풀이 상태가 적재 직후와 같음을 비교로 확인. 임시 Vite(5175) · 토큰 파일 정리, 8080 · 5173은 건드리지 않음.

| 테스트 | 결과 | 확인 방법 · 비고 |
| :-- | :-- | :-- |
| T-FB1-1 | ✅ 통과 | 모듈 검사 (5유형 × 전체 · 기하) + 화면 링크 (`/problems?category=기하`, `/wrong-notes`) |
| T-FB1-2 | ✅ 통과 | 챌린지 7 주 버튼 → `/problems`, 새로고침 · 참여 취소(글자 링크) 위 |
| T-FB1-3 | ✅ 통과 | 비로그인 · 미참여(2) · `DROPPED`(4): 학습 버튼 없음 |
| T-FB1-4 | ⚠️ 일부 | 끝난 챌린지(6, 미참여) 버튼 없음 확인. 끝난 뒤 `COMPLETED` · `FAILED` 데이터가 없어 화면 확인 못 함 (`studyMode`가 종료면 `null`인 코드로 확인) |
| T-FB1-5 | ✅ 통과 | 시작 전 참여(5): 보조 버튼 + "시작일(12.22)부터 반영돼요", 완주(37): "계속 학습하기" + 안내 |
| T-FB1-6 | ✅ 통과 | 챌린지 1 → `/wrong-notes` |
| T-FB1-7 | ✅ 통과 | 새로고침 중 새로고침 · 취소 잠김, 학습 링크는 눌림 |
| T-FB2-0 | ✅ 통과 | 폼 미리보기 → 저장 → 상세 헤더에 같은 이미지 |
| T-FB2-1 | ✅ 통과 | 깨진 주소: 폼 미리보기 · 상세 모두 유형별 기본 배너, 폼 안내 문구 |
| T-FB2-2 | ✅ 통과 | `javascript:` · `data:` · 상대 경로: 폼 미리보기 안 그림 + 제출 오류, 서버 `400` |
| T-FB2-3 | ✅ 통과 | `ftp://` · 공백 · 501자 이상: 서버 `400` |
| T-FB3-0 | ✅ 통과 | 모듈 검사 |
| T-FB3-1 | ✅ 통과 | 칩 6개 값 · 미리보기 카드 |
| T-FB3-2 | ✅ 통과 | `ChallengeServiceQueryTest` + 실제 화면에서 템플릿으로 개설(38) |
| T-FB3-3 | ✅ 통과 | 수정 후 칩 → 확인 모달, [그대로 두기] 값 유지 · [바꾸기] 적용 |
| T-FB3-4 | ✅ 통과 | 칩 뒤 목표 수정 → 선택 표시 모두 해제 |
| T-FB3-5 | ✅ 통과 | 개설 3개 상태에서 템플릿 제출 → "3개까지 열 수 있어요" |
| T-FB3-6 | ✅ 통과 | 375px: 칩 한 줄 가로 스크롤(301 / 845px), 페이지 가로 넘침 없음, 칩 높이 36px |
| T-FB3-7 | ✅ 통과 | 칩 적용 후 이동 → 이탈 경고 |
| T-FB4-1 | ✅ 통과 | 서버 목록 API: 7 · 2 · 1 · 4 · 36 · 3 (로컬의 다른 챌린지 36 포함, 5유형) |
| T-FB4-2 | ✅ 통과 | 챌린지 7 랭킹: 경환튜터 4 · 실버, 영효개발자 0 |
| T-FB4-3 | ✅ 통과 | 실제 DB 두 번 실행 결과 동일 |
| T-FB4-4 | ✅ 통과 | 임시 스키마에서 `1146`, 행 변화 0 |
| T-FB4-5 | ✅ 통과 | 진행도 = 원장 측정값 (임시 스키마 · 실제 DB) |
| T-FB5-0 | ✅ 통과 | 공유 버튼은 완주(37)에만, 진행 중 · 미참여 · 취소에는 없음 |
| T-FB5-1 | ✅ 통과 | 유형 자유 · 제목 · 본문 초안, 새로고침해도 같은 초안, 손대지 않으면 이탈 경고 없음 |
| T-FB5-2 | ✅ 통과 | 완주 전(7) · 없는 번호(999999): 빈 작성 화면 |
| T-FB5-3 | ✅ 통과 | `<script>` · `&` · 따옴표 · 이모지 제목으로 게시 → 글자 그대로, 스크립트 실행 없음 |

- 참고 (기존 동작): 작성 화면에서 주소의 쿼리만 바뀌는 이동(`/boards/new?…` → `/boards/new?…`)은 화면을 다시 초기화하지 않는다 (`?problemId=`도 같음). 화면에 그런 이동 경로는 없다.

**마무리**: `todoList.md` · `challenge_design.md` §15에 결과(테스트 ID별 PASS/FAIL) 기록, 시연 계정 · 테스트 데이터 정리, 8080 · 5173(사용자 서버)은 건드리지 않음.
