# 🗄️ Re:Solve DB 설계 명세서 & 로컬 세팅 가이드 (`v2.8`)

> **문서 목적**: MySQL 8.4 기반 `resolve_db`의 전체 ERD(총 26개 테이블), 테이블 구조, 개발/AI 연동 시 반드시 알아야 할 규칙, 그리고 로컬 DB 초기 구축 및 데이터 갱신 절차를 정리한 기준 문서입니다.  
> **관련 파일**: `docs/schema.sql`, `docs/migrations/001_member_social_login.sql` ~ `012_site_notice_banned_word.sql`, `data_pipeline/build_math_dataset.ipynb`, `data_pipeline/load_csv_to_mysql.py`, `data_pipeline/fix_data_bugs.py`, `data_pipeline/sql/clean_math_problems.sql`, `data_pipeline/output_csv/*.csv`  
> **최종 데이터 버전**: `v2.5` (2026-12-21 7차 전수 감사·개념 재매핑 SQL 일괄 정제 완료 — **1,918문항** · `001` ~ `012` 전체 마이그레이션 반영)

---

## ⚙️ 1. DB 기본 환경

- **DBMS**: MySQL 8.4 (InnoDB)
- **Database Name**: `resolve_db`
- **Character Set / Collation**: `utf8mb4` / `utf8mb4_0900_ai_ci` (한글, LaTeX 수식, HTML `<table>`, 원문자 `①~⑤`, 수학 꺾쇠 `⟨p⟩`, 유니코드 위·아래첨자 `²`, `ᶜ`, `ₙ` 원형 보존)
- **마스터 데이터 적재 현황 (`v2.5` 최종)**:
  - `math_concepts`: **1,631건** (초·중·고 수학 개념 사전)
  - `math_concept_edges`: **3,446건** (상위 → 선수 개념 지식 그래프)
  - `math_problems`: **1,918건** (중학교 794 / 고등학교 924 / 대학교 200)

---

## 🚨 2. 개발자 & AI 필독 핵심 규칙 (주의사항)

백엔드(Spring Boot/MyBatis), 프론트엔드(Vue 3), AI 서버(FastAPI) 구현 시 아래 6가지를 반드시 준수해야 합니다.

1. **`math_concept_edges` 방향성 주의 (가장 중요)**
   - **`from_concept_id` = 상위(후속) 개념**, **`to_concept_id` = 하위(선수) 개념**입니다.
   - 예: `3249 (고등-수1, 거듭제곱)` → `1442 (중2, 거듭제곱)`
   - 따라서 오답 문제의 선수 개념을 역추적할 때는 반드시 **`from_concept_id` → `to_concept_id` 방향**으로 탐색합니다.
2. **제3정규형(3NF) 적용에 따른 CSV 대비 제외 컬럼**
   - CSV에 있던 `math_concept_edges.(from_name, to_name)`과 `math_problems.concept_name`은 중복 컬럼이므로 테이블에 저장하지 않습니다. 개념명이 필요할 때는 `math_concepts`와 `JOIN`해서 조회합니다.
3. **문제 PK · 활성 플래그 및 본문 렌더링 주의**
   - `math_problems`의 PK는 자동 증가 정수 **`problem_id` (`BIGINT`)**이며, 원본 코드 `problem_code`는 `UNIQUE` 키입니다. API 경로와 FK 참조는 모두 `problem_id`를 사용합니다.
   - `010_report_problem_admin.sql`로 추가된 `is_active` (`TINYINT(1) DEFAULT 1`)가 `0`인 문제는 일반 문제은행·진단·트레일·추천 출제에서 제외됩니다.
   - `question_text`와 `solution`은 `MEDIUMTEXT`이며, **LaTeX 수식(`$...$`, `\[...\]`)과 HTML `<table>` 태그**가 함께 들어 있습니다. 프론트엔드에서 `MathContent`(KaTeX + DOMPurify)로 안전 렌더링을 처리하고, 카드 미리보기 말줄임 시에는 `utils/mathPreview.js`를 사용해 수식·표 중간 절단을 방지합니다.
   - 객관식 정답(`answer`)은 `①~⑤` 단일 문자로 통일되어 있으며, 주관식의 `choices` 컬럼은 `NULL`입니다.
4. **카테고리 표기 통일 & 대시보드 조회 최적화**
   - `category`는 총 11개 정제 영역으로 통일되어 있습니다. (`문자와 식`, `확률과 통계`, `고등심화(대수/미적분)`, `문자와 식(대수)`, `수와 연산`, `대학수학(미적분/선형대수)`, `대학수학(현대대수)`, `함수와 수열`, `기하`, `함수`, `미적분`)
   - 슬래시(`/`)가 포함된 영역명(`고등심화(대수/미적분)`, `대학수학(미적분/선형대수)`) 조회 시 URL Path 인코딩 차단을 피하기 위해 쿼리 파라미터 엔드포인트(`GET /api/trails/detail?category=...`)를 사용합니다.
   - `study_log_detail` 테이블은 오답노트 및 영역별 취약점 대시보드 조회 성능(`JOIN` 최소화)을 위해 `member_id` 컬럼을 의도적으로 포함(역정규화)했습니다.
5. **챌린지 진행 원장 · 등급 불변식 및 커뮤니티 이미지 · 관리자 이력 규칙**
   - `challenge_progress_log`(`UNIQUE(participant_id, unit_key)`)과 `challenge_tier_log`(`UNIQUE(participant_id, tier)`)는 `INSERT IGNORE` 영향 행 수(1)일 때만 진행도·등급·공식 챌린지 크레딧 보상을 반영합니다.
   - 쓰기 경로의 행 잠금 순서는 교착 방지를 위해 항상 `challenge → challenge_participant → challenge_progress_log → challenge_tier_log` 순을 유지합니다.
   - `community_image`는 글·댓글 삭제 시 파일 경로 유실을 막기 위해 `ON DELETE SET NULL`로 연결만 끊고, 주기적 배치(`CommunityImageCleanupJob`)가 디스크 파일과 DB 행을 함께 삭제합니다.
   - `ai_call_log` · `admin_action_log`는 회원이나 대상이 삭제되어도 통계·감사 이력을 보존하기 위해 의도적으로 FK를 두지 않습니다.
6. **스키마 변경 시 데이터 보존 주의**
   - `docs/schema.sql` 상단에는 전체 26개 테이블 `DROP TABLE IF EXISTS` 구문이 포함되어 있어 통째로 재실행하면 마스터 데이터까지 초기화됩니다. 운영/개발 중 기능 확장 시에는 `docs/migrations/004_admin.sql ~ 012_site_notice_banned_word.sql`로 점진 적용하며(`004`·`010`은 1회만 실행, 나머지는 멱등 SQL), `schema.sql`을 처음부터 다시 실행할 때는 반드시 아래 순서(통합 DDL → Python CSV 적재 → `clean_math_problems.sql`)를 지켜 수행합니다.

---

## 🗺️ 3. 전체 ERD (총 26개 테이블 — `migrations 001 ~ 012` 전체 반영)

```mermaid
erDiagram
    math_concepts ||--o{ math_concept_edges : "from_concept (상위)"
    math_concepts ||--o{ math_concept_edges : "to_concept (선수)"
    math_concepts ||--o{ math_problems : "maps_to"
    math_concepts ||--o{ ai_weekly_report : "root_concept"

    member ||--o{ member_follow : "follower"
    member ||--o{ member_follow : "following"
    member ||--o{ study_log : "writes"
    member ||--o{ study_log_detail : "solves"
    member ||--o{ challenge : "creates"
    member ||--o{ challenge_participant : "joins"
    member ||--o{ board : "posts"
    member ||--o{ board_like : "likes"
    member ||--o{ comment : "comments"
    member ||--o{ community_image : "uploads"
    member ||--o{ ai_coaching_log : "receives"
    member ||--o{ ai_weekly_report : "receives"
    member ||--o| member_membership : "has"
    member ||--o{ payment_order : "orders"
    member ||--o{ report : "reports"
    member ||--o{ problem_report : "reports_problem"

    study_log ||--o{ study_log_detail : "contains"
    math_problems ||--o{ study_log_detail : "solved_in"
    math_problems ||--o{ board : "tagged_in"
    math_problems ||--o{ ai_coaching_log : "coached_on"
    math_problems ||--o{ problem_report : "reported_in"
    study_log_detail ||--o{ ai_coaching_log : "triggers"

    challenge ||--o{ challenge_participant : "has"
    challenge_participant ||--o{ challenge_progress_log : "counts"
    challenge_participant ||--o{ challenge_tier_log : "reaches"
    board ||--o{ comment : "has"
    board ||--o{ board_like : "liked_by"
    board ||--o{ community_image : "attaches"
    comment ||--o{ community_image : "attaches"
```

_(참고: `email_verification`(이메일 인증번호 해시), `ai_call_log`(AI 호출 기록), `admin_action_log`(관리자 활동 감사 로그), `site_notice`(서비스 공지 배너), `banned_word`(게시판 금칙어) 5개 테이블은 비회원 단계 동작 또는 삭제 이력 보존을 위해 FK를 두지 않는 독립 보조/운영 테이블로 함께 구성됩니다 — ERD 관계 테이블 21개 + 독립 테이블 5개 = 총 26개.)_

---

## 📋 4. 도메인별 테이블 요약 (총 26개)

| 도메인          | 테이블명                 | 주요 역할 및 핵심 컬럼                                                                                                                                                                                                                                     | 대응 요구사항                         |
| :-------------- | :----------------------- | :--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | :------------------------------------ |
| **수학 마스터** | `math_concepts`          | 초·중·고 개념 사전 (`concept_id`, `name`, `semester`, `description`, `chapter`)                                                                                                                                                                            | 지식 그래프 노드                      |
| **수학 마스터** | `math_concept_edges`     | 개념 연결 트리 (`from_concept_id` → `to_concept_id` 선수 개념)                                                                                                                                                                                             | 지식 그래프 엣지                      |
| **수학 마스터** | `math_problems`          | 통합 문제 은행 (`problem_id`, `problem_code`, `school`, `grade`, `category`, `difficulty`, `concept_id`, `is_active` 010)                                                                                                                                  | 문제 풀이 / 추천 / 트레일 / F1320     |
| **회원/소셜**   | `member`                 | 회원 정보 (`email`, `login_id`, `password` BCrypt, `provider`, `school_level`, `daily_goal_count`, `role`, `status`: `ACTIVE`/`INACTIVE`(탈퇴)/`SUSPENDED`(관리자 정지), `suspended_reason` · `suspended_at` · `suspended_by`)                             | F1306~F1310, F1318                    |
| **회원/소셜**   | `email_verification`     | 이메일 6자리 인증번호 SHA-256 해시 (`email`, `purpose`: `SIGNUP`/`RESTORE`/`PASSWORD_RESET`, `code_hash`, `attempt_count`, `expires_at`, `verified_at`) — `003`                                                                                            | F1306, F1310                          |
| **회원/소셜**   | `member_follow`          | 팔로우/팔로잉 관계 (`follower_id`, `following_id`)                                                                                                                                                                                                         | F1311                                 |
| **학습/오답**   | `study_log`              | 일일 학습 세션 헤더 (`log_id`, `member_id`, `study_date`, `title`, `memo`)                                                                                                                                                                                 | F1301~F1304                           |
| **학습/오답**   | `study_log_detail`       | 개별 문제 풀이 & 오답노트 (`is_correct`, `is_wrong_note`, `is_resolved`, `wrong_reason`, `wrong_memo`)                                                                                                                                                     | F1301~F1305                           |
| **챌린지**      | `challenge`              | 학습 챌린지 (`creator_id`, `category` 영역 필터, `goal_type`: `SOLVE_COUNT`/`CORRECT_COUNT`/`STUDY_DAYS`/`WRONG_RESOLVE`/`STREAK_SOLVE`(007), `target_count`, `daily_min`, `max_participants`, `start_date`, `end_date`, `is_official` 공식) — `006`·`007` | F1312                                 |
| **챌린지**      | `challenge_participant`  | 참여자 및 달성률 (`current_count`, `progress_rate`, `status`: `IN_PROGRESS`/`COMPLETED`/`DROPPED`, `counting_since`, `completed_at`, `dropped_at`) — `006`                                                                                                 | F1313                                 |
| **챌린지**      | `challenge_progress_log` | 챌린지 진행 원장 (`participant_id` + `unit_key` 유니크로 같은 단위 중복 집계 방지, `activity_date` 출석 캘린더, `source_detail_id`) — `006_challenge.sql`                                                                                                  | F1313                                 |
| **챌린지**      | `challenge_tier_log`     | 챌린지 등급 도달 기록 (`participant_id` + `tier` 유니크, `BRONZE`/`SILVER`/`GOLD`/`MASTER`, `reached_at` NULL = 이관분, 알림·보상 훅 1회 보장) — `007_challenge_tier_streak.sql`                                                                           | F1313                                 |
| **커뮤니티**    | `board`                  | 수학 질문방/풀이 공유 (`board_type`: `QUESTION`/`SOLUTION`/`FREE`, `problem_id` 태그, `is_hidden` 관리자 숨김, `is_notice` 공지)                                                                                                                           | F1314, F1319                          |
| **커뮤니티**    | `board_like`             | 게시글 좋아요 (`board_id` + `member_id` UNIQUE `uk_board_like`, 인기순 정렬 · 내가 좋아요한 글 목록, 탈퇴 회원 좋아요 집계 제외) — `008_board_like.sql`                                                                                                    | F1314                                 |
| **커뮤니티**    | `comment`                | 게시글 댓글 (`board_id`, `member_id`, `content`, `is_hidden` 관리자 숨김)                                                                                                                                                                                  | F1315, F1319                          |
| **커뮤니티**    | `community_image`        | 글·댓글 첨부 이미지 메타데이터 (`file_name` UNIQUE, `storage_key`, `content_type`, `width`/`height`, `board_id`/`comment_id` `ON DELETE SET NULL`, `status`: `TEMP`/`ATTACHED`, `status_at` 배치 정리 기준) — `009_community_image.sql`                    | F1314~F1315                           |
| **AI 심화**     | `ai_coaching_log`        | RAG 튜터 & Vision 손글씨 채점 로그 (`coaching_type`: `RAG_TUTOR`/`VISION_GRADING`, `traced_concept_ids` JSON, `partial_score`)                                                                                                                             | F1316~F1317                           |
| **AI 심화**     | `ai_weekly_report`       | 주간 메타인지 리포트 (`weak_category`, `root_concept_id`, `summary_json` JSON, `ai_report_content`)                                                                                                                                                        | 주간 AI 리포트                        |
| **결제/멤버십** | `member_membership`      | 회원별 멤버십 · AI 쿼터 (`member_id` PK/FK, `plan_type`: `FREE`/`PRO`, `pro_expires_at`, `ai_credits`, `daily_free_used`, `daily_usage_date`) — `005_payment.sql`                                                                                          | 토스페이먼츠 PRO · 공식 챌린지 크레딧 |
| **결제/멤버십** | `payment_order`          | 토스페이먼츠 주문·승인·취소 이력 (`order_id` UNIQUE, `payment_key` UNIQUE, `plan_code`, `amount`, `granted_days`, `granted_credit`, `status`, `method`, `receipt_url`, `approved_at`, `canceled_at`) — `005_payment.sql`                                   | 토스페이먼츠 결제 · 환불              |
| **관리자/운영** | `report`                 | 게시글·댓글 신고 (`reporter_id`, `target_type`: `BOARD`/`COMMENT`, `target_id`, `reason_type`, `status`: `PENDING`/`RESOLVED`/`REJECTED`, `uk_report_reporter_target`) — `010_report_problem_admin.sql`                                                    | 관리자 신고 관리 (F1318~F1336)        |
| **관리자/운영** | `problem_report`         | 문제 오류 신고 (`problem_id` FK, `reporter_id` FK, `reason`, `status`: `PENDING`/`RESOLVED`/`REJECTED`, `handled_by`, `handled_at`) — `010_report_problem_admin.sql`                                                                                       | 문제 오류 신고/검수                   |
| **관리자/운영** | `ai_call_log`            | FastAPI 호출 기록 (`member_id`, `call_type`, `used_model`, `success`, `latency_ms`, `error_message` — FK 없는 이력용) — `011_ai_call_admin_action_log.sql`                                                                                                 | 관리자 AI 호출 모니터링               |
| **관리자/운영** | `admin_action_log`       | 관리자 변경 API 감사 로그 (`admin_id`, `action_type`, `target_type`, `target_id`, `detail` JSON — 같은 트랜잭션 기록, FK 없음) — `011_ai_call_admin_action_log.sql`                                                                                        | 관리자 활동 감사 로그                 |
| **관리자/운영** | `site_notice`            | 서비스 상단 공지 배너 (`message`, `level`: `INFO`/`WARNING`, `starts_at`, `ends_at` KST, `chk_site_notice_period`) — `012_site_notice_banned_word.sql`                                                                                                     | 서비스 공지 배너                      |
| **관리자/운영** | `banned_word`            | 게시판 금칙어 (`word` UNIQUE `uk_banned_word`, 대소문자·공백 무시 부분 일치 차단) — `012_site_notice_banned_word.sql`                                                                                                                                      | 게시판 금칙어 관리                    |

---

## 🌲 5. 핵심 참조 SQL (선수 개념 역추적 — MyBatis / FastAPI 공용)

특정 문제(`problem_id`)의 핵심 개념(`depth = 0`)부터 최대 3단계 하위 선수 개념까지 한 번에 역추적하는 MySQL 8.4 재귀 쿼리입니다.

```sql
WITH RECURSIVE prereq_tree AS (
    -- 1) 시작점: 문제에 매핑된 핵심 개념 (depth = 0)
    SELECT c.concept_id, c.name, c.semester, c.description, 0 AS depth
    FROM math_problems p
    JOIN math_concepts c ON p.concept_id = c.concept_id
    WHERE p.problem_id = #{problemId}

    UNION ALL

    -- 2) 재귀: from_concept_id(상위) -> to_concept_id(선수) 방향으로 역추적
    SELECT c.concept_id, c.name, c.semester, c.description, pt.depth + 1 AS depth
    FROM prereq_tree pt
    JOIN math_concept_edges e ON pt.concept_id = e.from_concept_id
    JOIN math_concepts c ON e.to_concept_id = c.concept_id
    WHERE pt.depth < 3
)
SELECT concept_id, name, semester, description, MIN(depth) AS depth
FROM prereq_tree
GROUP BY concept_id, name, semester, description
ORDER BY depth ASC, concept_id ASC;
```

---

## 🚀 6. 팀원용 로컬 DB 세팅 & 업데이트 가이드

> **안내**: 2차 보정이 완료된 CSV(`v2.0`, 1,976문항)가 이미 `data_pipeline/output_csv/`에 반영되어 있으므로 **`build_math_dataset.ipynb`나 `fix_data_bugs.py`는 다시 실행할 필요가 없습니다.** 적재 후 `data_pipeline/sql/clean_math_problems.sql`과 마이그레이션 SQL을 실행하면 최신 상태가 됩니다.

### Case A. 로컬 DB를 처음 세팅하거나 `schema.sql`을 재실행하는 경우 (3분 완료)

1. **최신 코드 받기**: `git pull origin main`
2. **통합 스키마 및 26개 테이블 생성**: MySQL Workbench에서 `docs/schema.sql` 전체 실행 (`resolve_db` 및 `001 ~ 012` 전체 반영 26개 테이블 일괄 생성 — 별도 마이그레이션 실행 불필요)
3. **Python 패키지 설치**:
   ```bash
   pip install pandas pymysql cryptography
   ```
4. **CSV 3종 일괄 적재**:
   ```bash
   cd data_pipeline
   winpty python load_csv_to_mysql.py   # Windows Git Bash
   # python load_csv_to_mysql.py        # PowerShell / CMD / macOS
   ```
5. **3~7차 SQL 일괄 정제 실행**: MySQL Workbench에서 `data_pipeline/sql/clean_math_problems.sql` 전체 실행 (`v2.5`)
6. _(선택)_ 시연용 챌린지·커뮤니티·좋아요·팔로우 샘플 데이터가 필요하면 `docs/dummy_data.sql` 실행

### Case B. 기존 `v2.0` ~ `v2.4` DB를 이미 적재해 둔 경우 (10초 갱신 — 권장)

기존 회원·게시글·챌린지·학습 기록 데이터를 유지한 채 최신 정제와 마이그레이션만 안전하게 추가합니다(`TRUNCATE` 불필요).

1. **최신 코드 받기**: `git pull origin main`
2. **SQL 일괄 정제 실행**: MySQL Workbench에서 `data_pipeline/sql/clean_math_problems.sql` 전체 실행 _(참고: 운영 중 관리자가 `PUT /api/admin/problems/{id}`로 수정한 문항이 있다면 재실행 시 정제값으로 덮어쓸 수 있으므로 초기 적재·업그레이드 시 1회 실행을 권장)_
3. **마이그레이션 순서대로 실행** (미적용 파일만 실행 — **`004`·`010`은 1회만 실행**, 나머지는 멱등 SQL):
   - `docs/migrations/004_admin.sql` *(1회 실행)*
   - `docs/migrations/005_payment.sql`
   - `docs/migrations/006_challenge.sql`
   - `docs/migrations/007_challenge_tier_streak.sql`
   - `docs/migrations/008_board_like.sql`
   - `docs/migrations/009_community_image.sql`
   - `docs/migrations/010_report_problem_admin.sql` *(1회 실행)*
   - `docs/migrations/011_ai_call_admin_action_log.sql`
   - `docs/migrations/012_site_notice_banned_word.sql`

### ✅ 최종 정상 적재 확인 (공통)

```text
=== DB 적재 최종 검증 (v2.8) ===
 - 전체 테이블 수: 26개 (migrations 001 ~ 012 반영)
 - math_concepts: 1,631건
 - math_concept_edges: 3,446건
 - math_problems: 1,918건 (중학교 794 / 고등학교 924 / 대학교 200 · is_active 컬럼 확인 · v2.5 회귀 검증 0건)
 - 결제/멤버십 테이블: member_membership, payment_order 생성 확인
 - 챌린지 확장 테이블: challenge_progress_log, challenge_tier_log 및 006/007 컬럼 확인
 - 커뮤니티 확장 테이블: board_like, community_image 생성 확인
 - 관리자/운영 확장 테이블: report, problem_report, ai_call_log, admin_action_log, site_notice, banned_word 생성 확인
```

> _(참고: 기존 로컬 DB에 삭제 대상 문항의 테스트 풀이·AI 로그가 남아 있으면 FK 보호로 해당 문항만 삭제가 보류될 수 있으며, 해당 테스트 로그를 정리한 뒤 재실행하면 정확히 1,918건이 됩니다.)_

---

## 📝 7. 데이터 및 스키마 변경 이력 (Changelog)

- **`v2.0` (2026-12-01)**: 전수 무결성 2차 보정 (`data_pipeline/fix_data_bugs.py`)
  - HTML 표 OCR 숫자 손상(30건) 및 수식 누락(4건) 총 34문항 제거 (`2,010건 → 1,976건`)
  - 2022 개정 교육과정 성취기준 기반 `category` 오분류 217건 교정 (중1 통계/고1 복소수/중2 일차함수·기하 등)
  - 주관식 `choices` 오염 및 `answer` 앞 원문자(`①~⑤`)·`=` 기호 37건 정리
  - HTML 태그·더미 문구 제거 및 학년/단원 필터링 TF-IDF로 `concept_id` 정밀 재매핑
  - `math_concepts.name` 리터럴 `\n` 노이즈 5건 제거
- **`v2.1` (2026-12-08)**: 실화면 QA 기반 3차 SQL 일괄 정제 (`data_pipeline/sql/clean_math_problems.sql`)
  - 본문 OCR 오타(`옿지`→`옳지`, `앝은`→`않은`, `올지 않은`→`옳지 않은`, `qkswlfmadl`→`반지름이`) 및 `⑤` 보기 중복 4건 교정
  - KMMLU 여집합(`Aᶜ`), 행렬 지수·역행렬(`A²+(3A⁻¹)²`), 오타(`B(1,2)`), 평문 1~3자리 거듭제곱(`2[x]²`, `x¹¹` 등) 위첨자 일괄 보정
  - KaTeX 미지원 `\differentialD` → `\mathrm{d}` 표준화 (`math_concepts`, `math_problems`)
  - 이미지 필수·조건 누락·표 셀 수식 깨짐 불량 문항 20건 FK 보호 삭제 (`1,976건 → 1,956건`)
  - 정답 문항이 오답노트로 잘못 등록된 기존 테스트 레코드 정리
- **`v2.2` (2026-12-09)**: 정밀 QA 기반 4차 SQL 일괄 정제 & 원클릭 전처리 노트북 통합 (`clean_math_problems.sql`, `build_math_dataset.ipynb`)
  - KMMLU 수열 제곱/오타 5건 수학적 검산 선교정(`S₄ - S₂ = a₂²`, `2n²-n`, `r²+1`, `a₁=1, a₂=2,`, `2ᵐ×3ⁿ`) 및 문자별 첨자 신호 가드 기반 아래첨자(`aₙ`, `bₙ`, `Sₙ`) 일괄 보정
  - S3 객관식 보기 `$` 짝 깨짐(`S3_고등_1_020480`), 누락 번호(`S3_중등_3_015382`), HTML 잔여 태그, 중복/빈 번호, HWP 사설 유니코드 깨짐 문자(`U+E000~U+F8FF`) 전수 교정
  - MMMLU `high_school_mathematics` 평문 LaTeX 보기 43건 `$` 자동 래핑 및 `college_mathematics` 엑셀 날짜 오염 보기 8건(`2-Jan`, `Feb-69`, `12-Jul` 등) 분수 원복
  - 본문 HTML 태그 오인 방어(`MMMLU_abstract_algebra_1` `<p>`→`⟨p⟩`, `KMMLU_Math_test_135` `0 ≤ a ≤ b < c < 12` 보정)
  - 조건 누락·출제 오류·보기 전면 파손 불량 문항 5건 FK 보호 삭제 (`1,956건 → 1,951건`, 최종 보기 회귀 검증 **0건** 달성)
  - 1~2차 전처리·보정 과정을 원클릭 통합 노트북 `data_pipeline/build_math_dataset.ipynb`로 정리
- **`v2.3` (2026-12-10)**: PDF 출력 및 타 출처 전수 점검 기반 5차 SQL 일괄 정제 (`clean_math_problems.sql`)
  - 본문 수식 내 공백 없는 `<b` 패턴 HTML 태그 오인 방어 5건 (`S3_중등_1_020160/020163/020168/020169`, `MMMLU_high_school_mathematics_4232`)
  - 3차원 좌표 쉼표 오타 단독 교정 (`KMMLU_Math_test_253`: `A(1. 0, -1)` → `A(1, 0, -1)`)
  - 객관식 보기(`choices`) 22건 및 `S3_` 본문(`question_text`) 소수점 뒤 OCR 공백(`9. 8` → `9.8`) 일괄 제거 (총 문항 수 **1,951건** 유지, 0건 회귀 검증 통과)
- **`005_payment` (2026-12-11)**: 토스페이먼츠 결제 · PRO 멤버십 · AI 쿼터 독립 테이블 추가 (`docs/migrations/005_payment.sql`)
  - 기존 `member` 테이블을 수정하지 않고 `member_membership`과 `payment_order` 2개 테이블 분리 생성 (`order_id`/`payment_key` UNIQUE, `granted_days`/`granted_credit` 취소 회수 지원)
- **`006_challenge` (2026-12-14)**: 학습 습관 챌린지 고도화 및 진행 원장 추가 (`docs/migrations/006_challenge.sql`)
  - `challenge`에 `goal_type`, `daily_min`, `max_participants`, `is_official` 추가 및 `'오답격파'` 이관
  - `challenge_participant`에 `counting_since`, `completed_at`, `dropped_at` 추가 및 `idx_cp_member_status` 교체
  - 중복 집계 방지용 `challenge_progress_log` 진행 원장 신설 및 기존 레거시 진행도(`L:n`) 보존
- **`007_challenge_tier_streak` (2026-12-14)**: 챌린지 등급 · 연속 풀기 확장 (`docs/migrations/007_challenge_tier_streak.sql`)
  - `chk_challenge_goal_type` CHECK 제약에 `STREAK_SOLVE`(N일 연속 문제 풀기) 추가
  - 등급 도달 기록 `challenge_tier_log`(`BRONZE`/`SILVER`/`GOLD`/`MASTER`, `UNIQUE(participant_id, tier)`) 신설 및 기존 참여 등급 이관
- **`008_board_like` (2026-12-16)**: 커뮤니티 게시글 좋아요 테이블 신설 (`docs/migrations/008_board_like.sql`)
  - `board_like`(`UNIQUE(board_id, member_id)`) 추가 및 인기순 정렬(`sort=likes`), 내가 좋아요한 글 조회 지원
- **`009_community_image` (2026-12-18)**: 커뮤니티 글·댓글 이미지 첨부 테이블 신설 (`docs/migrations/009_community_image.sql`)
  - `community_image`(`file_name` UNIQUE, `status`: `TEMP`/`ATTACHED`, `ON DELETE SET NULL`) 추가 및 미사용/삭제 이미지 자동 정리 배치 연동
- **`v2.4` (2026-12-20)**: 대학수학·고등심화 ASCII 수식 및 화폐 `$` 충돌 6차 SQL 일괄 정제 (`clean_math_problems.sql`)
  - KMMLU 누락 위·아래첨자 7건(`+4m²+`, `log₃(-n³+15n²...)`, `R³`, `a₀~a₁₀`, `m₁, m₂` 등) 개별 정제
  - MMMLU 대학수학(`abstract_algebra`, `college_mathematics`) 및 고등심화 평문 ASCII 수식(`sqrt()`, `^`, `_`, 이중 첨자 `a_{i_k}`, 극한 `\lim`) KaTeX 일괄 정제
  - MMMLU 화폐 달러(`$`)·이스케이프(`\$`)·퍼센트(`%`) KaTeX 충돌 8건 교정 (`question_odd_dollar`, `raw_sqrt` 포함 최종 0건 회귀 검증 통과)
- **`v2.5` (2026-12-21)**: 실화면 전수 감사 기반 7차 SQL 일괄 정제 & 핵심 개념 오매핑 교정 (`clean_math_problems.sql`)
  - `S3_` 수식 밖 `몇 \%` 8건, 오타(`성적과이`, `전 체의`), `#609` 원문자 함수(`f⁻¹(4)`), `#436·459·463` 어순, `#465` 객관식 5지선다 보기 분리, `#104`(`S3_중등_1_020158`) 4지선다 복원
  - `KMMLU` 그리스문자 거듭제곱(`ω`, `α`, `β`), 대문자 여집합(`Aᶜ`/`Bᶜ`/`Sᶜ`), 이항계수·로그 밑·첨자(`x₁`, `f₁`)·오타 보정 및 `MMMLU` `\#`·`\in`·환(`\mathbb{Z}_3`) KaTeX 정규화
  - `ORCA_KR` 중복 단위(`cm(cm)`)·오역(`직육면체`, `마름모`, `끈`, `정사각뿔`, `가영` 등) 교정 및 4개 출처 핵심 개념(`concept_id`) 오매핑 **153건**(`ORCA_KR` 130·`KMMLU` 15·`MMMLU` 7·`S3_` 1) 전수 재매핑
  - 수식 증발 `KMMLU` 25건, 출제 오류 `KMMLU_Math_test_90`, VLM 이미지 캡션 잔여 `S3_중등_2_019068`, 복수정답+보기 누락 `S3_중등_1_020076`, 결함 명제 `MMMLU_abstract_algebra_34` 등 총 **29건** FK 보호 안전 삭제 (클린 DB 기준 `1,947 → 1,918건`, 확장 회귀 검증 **0건** 통과)
- **`010 ~ 012` (2026-12-21)**: 통합 관리자 페이지 · 신고 · AI 모니터링 · 서비스 공지 · 금칙어 테이블 신설 (`docs/migrations/010_report_problem_admin.sql`, `011_ai_call_admin_action_log.sql`, `012_site_notice_banned_word.sql`)
  - `010`: `math_problems.is_active` 추가, 게시글·댓글 신고(`report`) 및 문제 오류 신고(`problem_report`) 신설
  - `011`: FastAPI 호출 기록(`ai_call_log`) 및 관리자 활동 감사 로그(`admin_action_log`) 신설 (이력 보존을 위해 FK 제외)
  - `012`: 상단 서비스 공지 배너(`site_notice`) 및 게시판 금칙어(`banned_word`) 신설 (통합 `docs/schema.sql` 총 **26개 테이블** 반영)