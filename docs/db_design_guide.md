# 🗄️ Re:Solve DB 설계 명세서 & 로컬 세팅 가이드 (for 팀원 & AI)

> **문서 목적**: MySQL 8.4 기반 `resolve_db`의 전체 ERD, 테이블 구조, 개발/AI 연동 시 반드시 알아야 할 규칙, 그리고 로컬 DB 초기 구축 절차를 정리한 기준 문서입니다.  
> **관련 파일**: `docs/schema.sql`, `data_pipeline/load_csv_to_mysql.py`, `data_pipeline/output_csv/*.csv`

---

## ⚙️ 1. DB 기본 환경

* **DBMS**: MySQL 8.4 (InnoDB)
* **Database Name**: `resolve_db`
* **Character Set / Collation**: `utf8mb4` / `utf8mb4_0900_ai_ci` (한글, LaTeX 수식, HTML `<table>`, 원문자 `①~⑤` 원형 보존)
* **마스터 데이터 적재 현황**:
  * `math_concepts`: **1,631건** (초·중·고 수학 개념 사전)
  * `math_concept_edges`: **3,446건** (개념 간 선수-후속 지식 그래프)
  * `math_problems`: **2,010건** (중학교 853 / 고등학교 956 / 대학교 201)

---

## 🚨 2. 개발자 & AI 필독 핵심 규칙 (주의사항)

백엔드(Spring Boot/MyBatis), 프론트엔드(Vue 3), AI 서버(FastAPI) 구현 시 아래 4가지를 반드시 준수해야 합니다.

1. **`math_concept_edges` 방향성 주의 (가장 중요)**
   * **`from_concept_id` = 상위(후속) 개념**, **`to_concept_id` = 하위(선수) 개념**입니다.
   * 예: `3249 (고등-수1, 거듭제곱)` → `1442 (중2, 거듭제곱)`
   * 따라서 오답 문제의 선수 개념을 역추적할 때는 반드시 **`from_concept_id` → `to_concept_id` 방향**으로 탐색합니다.
2. **제3정규형(3NF) 적용에 따른 CSV 대비 제외 컬럼**
   * CSV에 있던 `math_concept_edges.(from_name, to_name)`과 `math_problems.concept_name`은 중복 컬럼이므로 테이블에 저장하지 않습니다. 개념명이 필요할 때는 `math_concepts`와 `JOIN`해서 조회합니다.
3. **문제 PK 및 본문 렌더링 주의**
   * `math_problems`의 PK는 자동 증가 정수 **`problem_id` (`BIGINT`)**이며, 원본 코드 `problem_code`는 `UNIQUE` 키입니다. API 경로와 FK 참조는 모두 `problem_id`를 사용합니다.
   * `question_text`와 `solution`은 `MEDIUMTEXT`이며, **LaTeX 수식(`$...$`, `\[...\]`)과 HTML `<table>` 태그**가 함께 들어 있습니다. 프론트엔드에서 KaTeX/MathJax + HTML 안전 렌더링을 함께 처리해야 합니다.
   * 객관식 정답(`answer`)은 `①~⑤` 단일 문자로 통일되어 있으며, 주관식의 `choices` 컬럼은 `NULL`입니다.
4. **카테고리 표기 통일 & 대시보드 조회 최적화**
   * 적재 스크립트에서 `'대학수학(선형대수/미적분)'` 2건을 `'대학수학(미적분/선형대수)'`로 자동 통일했습니다.
   * `study_log_detail` 테이블은 오답노트 및 영역별 취약점 대시보드 조회 성능(`JOIN` 최소화)을 위해 `member_id` 컬럼을 의도적으로 포함(역정규화)했습니다.

---

## 🗺️ 3. 전체 ERD (13개 테이블)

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
    member ||--o{ comment : "comments"
    member ||--o{ ai_coaching_log : "receives"
    member ||--o{ ai_weekly_report : "receives"

    study_log ||--o{ study_log_detail : "contains"
    math_problems ||--o{ study_log_detail : "solved_in"
    math_problems ||--o{ board : "tagged_in"
    math_problems ||--o{ ai_coaching_log : "coached_on"
    study_log_detail ||--o{ ai_coaching_log : "triggers"

    challenge ||--o{ challenge_participant : "has"
    board ||--o{ comment : "has"
```

---

## 📋 4. 도메인별 테이블 요약

| 도메인 | 테이블명 | 주요 역할 및 핵심 컬럼 | 대응 요구사항 |
| :--- | :--- | :--- | :--- |
| **수학 마스터** | `math_concepts` | 초·중·고 개념 사전 (`concept_id`, `name`, `semester`, `description`, `chapter`) | 지식 그래프 노드 |
| **수학 마스터** | `math_concept_edges` | 개념 연결 트리 (`from_concept_id` → `to_concept_id` 선수 개념) | 지식 그래프 엣지 |
| **수학 마스터** | `math_problems` | 통합 문제 은행 (`problem_id`, `problem_code`, `school`, `grade`, `category`, `difficulty`, `concept_id`) | 문제 풀이 / 추천 |
| **회원/소셜** | `member` | 회원 정보 (`email` 로그인 ID, `password` BCrypt, `school_level`, `daily_goal_count`, `status`) | F1306~F1310 |
| **회원/소셜** | `member_follow` | 팔로우/팔로잉 관계 (`follower_id`, `following_id`) | F1311 |
| **학습/오답** | `study_log` | 일일 학습 세션 헤더 (`log_id`, `member_id`, `study_date`, `title`, `memo`) | F1301~F1304 |
| **학습/오답** | `study_log_detail` | 개별 문제 풀이 & 오답노트 (`is_correct`, `is_wrong_note`, `is_resolved`, `wrong_reason`, `wrong_memo`) | F1301~F1305 |
| **챌린지** | `challenge` | 학습 챌린지 (`creator_id`, `category`, `target_count`, `start_date`, `end_date`) | F1312 |
| **챌린지** | `challenge_participant` | 참여자 및 달성률 (`current_count`, `progress_rate`, `status`) | F1313 |
| **커뮤니티** | `board` | 수학 질문방/풀이 공유 (`board_type`: `QUESTION`/`SOLUTION`/`FREE`, `problem_id` 태그) | F1314 |
| **커뮤니티** | `comment` | 게시글 댓글 (`board_id`, `member_id`, `content`) | F1315 |
| **AI 심화** | `ai_coaching_log` | RAG 튜터 & Vision 손글씨 채점 로그 (`coaching_type`: `RAG_TUTOR`/`VISION_GRADING`, `traced_concept_ids` JSON, `partial_score`) | F1316~F1317 |
| **AI 심화** | `ai_weekly_report` | 주간 메타인지 리포트 (`weak_category`, `root_concept_id`, `summary_json` JSON, `ai_report_content`) | 주간 AI 리포트 |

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

## 🚀 6. 팀원용 로컬 DB 초기 세팅 가이드 (3분 완료)

### Step 1. 스키마 및 테이블 생성
MySQL Workbench(또는 SQL 클라이언트)에서 `docs/schema.sql` 전체를 실행합니다. (`resolve_db` 생성 + 13개 테이블 생성)

### Step 2. Python 필수 패키지 설치
터미널(Git Bash / PowerShell)에서 아래 명령어를 실행합니다. (`cryptography`는 MySQL 8.4 `caching_sha2_password` 인증에 필수입니다.)

```bash
pip install pandas pymysql cryptography
```

### Step 3. CSV 3종 일괄 적재 실행
`data_pipeline/` 폴더로 이동해 적재 스크립트를 실행합니다. (비밀번호는 코드에 하드코딩되어 있지 않으며 실행 시 프롬프트로 입력받습니다.)

```bash
cd data_pipeline

# Windows Git Bash 환경:
winpty python load_csv_to_mysql.py

# Windows PowerShell / CMD / macOS 환경:
python load_csv_to_mysql.py
```

### Step 4. 정상 적재 확인
터미널에 아래 건수가 출력되면 세팅 완료입니다.

```text
=== DB 적재 검증 ===
 - math_concepts: 1,631건
 - math_concept_edges: 3,446건
 - math_problems: 2,010건
```