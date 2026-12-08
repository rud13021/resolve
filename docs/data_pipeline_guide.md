# 📚 [SSAFY 관통 프로젝트] Re:Solve 데이터 파이프라인 & 기능 기획 공유서

안녕하세요! 우리 팀의 **Re:Solve : 개념 역추적·AI 첨삭 수학 성장 플랫폼**의 데이터 전처리 파이프라인, 최종 데이터셋 스펙, 그리고 서비스 기능 기획안을 정리한 문서입니다.

**`problem` ↔ `concept_id` 외래키(FK) 매핑**, **2차 전수 무결성 보정(`fix_data_bugs.py`)**, 그리고 **실화면 QA 기반 3차 SQL 일괄 정제(`clean_math_problems.sql`)**까지 모두 완료했으며, 이 문서와 `docs/db_design_guide.md`를 기준으로 개발·테스트를 진행합니다.

---

## 📂 1. 프로젝트 레포지토리 구조 (`resolve/`)

무거운 AI Hub 원본 JSON 파일과 중간 백업 CSV는 Git에서 제외하고, 아래 **정제 CSV 3종**과 적재·보정·SQL 정제 스크립트만 공유합니다.

```text
📁 resolve/                                       <-- GitLab 저장소 루트
 ├── 📄 .gitignore
 ├── 📄 README.md
 ├── 📁 data_pipeline/
 │    ├── 📄 jsontocsv1.ipynb                     (1차 전처리 전체 파이프라인)
 │    ├── 📄 fix_data_bugs.py                     (2차 전수 무결성 보정 및 도메인 재매핑)
 │    ├── 📄 load_csv_to_mysql.py                 (MySQL 8.4 일괄 적재 스크립트)
 │    ├── 📁 sql/
 │    │    └── 📄 clean_math_problems.sql         (3차 SQL 일괄 정제 스크립트 — v2.1 최종 1,956건)
 │    └── 📁 output_csv/
 │         ├── 📄 math_concepts.csv               (초·중·고 수학 개념 사전 - 1,631건)
 │         ├── 📄 math_concept_edges.csv          (상위 → 선수 개념 연결 트리 - 3,446건)
 │         └── 📄 math_problems_clean_final.csv   (통합 문제 은행 - 1,976건 적재 후 SQL 정제 1,956건)
 ├── 📁 docs/
 │    ├── 📄 data_pipeline_guide.md               (현재 문서)
 │    ├── 📄 db_design_guide.md                   (ERD, 테이블 명세, 로컬 DB 세팅 가이드)
 │    ├── 📄 api_spec.md                          (전체 REST API 명세서 v1.1)
 │    └── 📄 schema.sql                           (MySQL 8.4 DDL)
 ├── 📁 backend/                                  (Spring Boot + MyBatis)
 ├── 📁 frontend/                                 (Vue 3)
 └── 📁 ai-server/                                (Python FastAPI + RAG + Vision)
```

---

## 🔗 2. 최종 데이터셋 스펙 및 테이블 연결 구조

### ① `math_concepts.csv` (1,631건)

- **설명**: 초등학교~고등학교 교육과정 핵심 수학 개념 사전 (개념명 내 리터럴 `\n` 노이즈 5건 제거 완료)
- **컬럼**: `concept_id` (PK), `name`, `semester`, `description`, `chapter`

### ② `math_concept_edges.csv` (3,446건)

- **설명**: 개념 간 **상위/후속(`from_concept_id`) → 하위/선수(`to_concept_id`)** 지식 체계 연결 그래프
- **컬럼**: `from_concept_id` (FK), `from_name`, `to_concept_id` (FK), `to_name`
- _(DB 적재 시 3NF 정규화에 따라 `from_name`, `to_name`은 제외하고 `math_concepts`와 `JOIN` 조회)_

### ③ `math_problems` (`clean_math_problems.sql` 적용 후 최종 1,956건)

- **설명**: 전수 무결성 검증, 도메인 기반 `concept_id` 매핑, 3차 SQL 정제가 완료된 중·고·대학 통합 문제 은행
- **학교급 · 영역별 분포 (총 1,956문항)**:
  - **중학교 (801문항)**: 문자와 식(486) · 확률과 통계(157) · 수와 연산(138) · 기하(14) · 함수(6)
  - **고등학교 (954문항)**: 확률과 통계(271) · 고등심화(대수/미적분)(265) · 문자와 식(대수)(175) · 함수와 수열(79) · 기하(55) · 문자와 식(54) · 함수(29) · 미적분(26)
  - **대학교 (201문항)**: 대학수학(미적분/선형대수)(101) · 대학수학(현대대수)(100)
- **컬럼**: `problem_code`, `school`, `grade`, `semester`, `category`, `problem_type`, `difficulty`, `achievement_standard`, `question_text`, `choices`, `answer`, `solution`, `concept_id` (FK)

### 🔑 RDB 참조 무결성 구조

- `math_problems.concept_id` (FK) → `math_concepts.concept_id` (PK)
- `math_concepts.concept_id` (PK) ↔ `math_concept_edges.from_concept_id (상위) / to_concept_id (선수)` (FK)
- **기대 효과**:
  1. **Spring Boot 단독 조회**: AI 서버 호출 없이 MySQL `WITH RECURSIVE` 쿼리만으로 _"틀린 문제의 핵심 개념"_, _"복습할 선수 개념 구멍 지도"_, *"단계별 개념 트레일"*을 즉시 화면에 표시 가능
  2. **RAG 정확도 극대화**: LLM 프롬프트에 매핑된 정확한 개념 설명(`description`)과 선수 개념 트리를 주입해 환각 없는 교육과정 기반 코칭 제공

---

## 🔄 3. 데이터 전처리 파이프라인 7단계 요약

1. **[Step 1] 수학 지식체계 추출**: AI Hub 수학 지식체계 JSON에서 1,631개 개념 노드와 3,446개 연결(Edge) 추출
2. **[Step 2] AI Hub 중·고등 문제 정제 (`S3_`)**: 외부 이미지(히스토그램 등)가 필수인 불량 문항 400여 개 및 VLM 이미지 캡션 노이즈 제거, 순수 텍스트·LaTeX 수식·HTML `<table>`로만 렌더링되는 문항 선별
3. **[Step 3] Hugging Face `KMMLU` & `Orca-Math` 결합**: 고등 심화 객관식(KMMLU)과 중등 서술형 응용 주관식(Orca-Math) 결합 및 단위 지수(`cm3`, `m2` 등) 오추출 방지 정규식 적용
4. **[Step 4] OpenAI `MMMLU` (`KO_KR`) 대학 수학 & 고교 심화 보강**: 대학교 전공 수학(`college_mathematics`, `abstract_algebra`)과 고교 심화(`high_school_mathematics`, `high_school_statistics`) 추가 및 전 객관식 정답 `①`~`⑤` 단일 문자 표준화
5. **[Step 5] 1차 `concept_id` 매핑**: 문자 N-gram TF-IDF 코사인 유사도 기반 초기 개념 매핑 수행
6. **[Step 6] 전수 무결성 2차 보정 (`fix_data_bugs.py`)**:
   - HTML 표 숫자 OCR 손상(`$3$0` 등) 30건 및 지문 수식 누락 4건 제거 (2,010건 → **1,976건**)
   - 2022 개정 교육과정 성취기준 기반 `category` 오분류 217건 일괄 교정
   - 주관식 `choices` 오염 및 `answer` 앞 소문제 원문자(`①~⑤`)·`=` 기호 37건 정리
   - HTML 태그·더미 해설 노이즈를 제거하고 **학년·영역(단원) 필터링 TF-IDF**로 전 문항 `concept_id` 정밀 재매핑
7. **[Step 7] 실화면 QA 기반 3차 SQL 일괄 정제 (`data_pipeline/sql/clean_math_problems.sql`)**:
   - OCR 오타(`옿지`→`옳지`, `앝은`→`않은`, `올지 않은`→`옳지 않은`, `qkswlfmadl`→`반지름이`) 교정 및 `⑤` 보기 중복 4건 정리
   - KMMLU 집합·여사건 평문 여집합 표기 6건(`Ac`→`Aᶜ`, `Bc`→`Bᶜ`, `)c`→`)ᶜ`) 위첨자 일괄 교정
   - 잔여 이미지 의존·조건 누락·표 셀 수식 깨짐 불량 문항 20건 안전 삭제 (1,976건 → 최종 **1,956건**)

---

## 🛠️ 4. 서비스 기능 명세 (필수 스펙 + Re:Solve 차별화 AI 기능)

SSAFY 관통 프로젝트 기준 기획서의 요구사항(F1301~F1317)을 수학 도메인으로 1:1 치환하고, 지식 그래프·Vision AI 특화 기능을 결합했습니다.

### ✅ [Part A] 필수 및 추가 기능 (Spring Boot + Vue 3)

| 기능 ID         | 기존 기획서 명세              | Re:Solve 구현 내용                                                                                                                                                          | 주요 테이블                                                  |
| :-------------- | :---------------------------- | :-------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | :----------------------------------------------------------- |
| **F1301~F1304** | 식단 기록 CRUD                | **일일 학습 세션 & 오답 클리닉 CRUD**<br>• 문제 풀이 제출·자동 채점(LaTeX 정규화·동의어 허용), 오답 원인 태깅/메모, 날짜(`studyDate`) 포함 세션 수정, 쌍둥이 극복 졸업 인증 | `study_log`,<br>`study_log_detail`,<br>`math_problems`       |
| **F1305**       | 영양성분 분석 및 시각화       | **입체 학습 대시보드**<br>• 영역별 밸런스(정답률 vs Vision 부분점수 진단 태그), 취약 개념 TOP 5 뿌리 역추적, 최근 7일 학습 추이                                             | `study_log_detail`,<br>`math_problems`,<br>`ai_coaching_log` |
| **F1306~F1310** | 회원 CRUD & 로그인/로그아웃   | **회원 관리 & JWT 인증**<br>• 이메일(`email`) 기반 인증, 학교급(중/고/대학), 학년, 일일 목표 문항 수 관리                                                                   | `member`                                                     |
| **F1311**       | 팔로우/팔로잉                 | **학습 메이트 팔로우**<br>• 팔로우 추가/취소 및 팔로잉/팔로워 목록 조회                                                                                                     | `member_follow`                                              |
| **F1312~F1313** | 챌린지 정보관리 & 사용자 참여 | **학습 습관 챌린지**<br>• 챌린지 개설/참여 및 문제 풀이 시 진행 중인 관련 챌린지 달성률(`current_count`/`progress_rate`) 자동 갱신                                          | `challenge`,<br>`challenge_participant`                      |
| **F1314~F1315** | 커뮤니티 게시판 및 댓글 CRUD  | **수학 질문방 & 풀이 공유 커뮤니티**<br>• 문제 ID(`problem_id`) 태그 질문글(`QUESTION`/`SOLUTION`/`FREE`) 및 LaTeX 지원 풀이 댓글 공유                                      | `board`,<br>`comment`                                        |

### 🚀 [Part B] Re:Solve 핵심 차별화 & AI 심화 기능 (F1316~F1317)

1. **⚡ 3분 빠른 개념 진단 (5문항 일괄 채점 & 이력 다시 보기)**
   - 회원 학교급 기준으로 영역별 5문항을 추출해 일괄 채점하고, 영역별 정답률과 최취약 영역을 진단해 맞춤형 개념 트레일로 즉시 연결하며 과거 진단 리포트 재열람을 지원합니다.
2. **🗺️ 코드트리식 단계별 개념 트레일**
   - 영역별 수학 개념을 학년·학기순 로드맵(`stepOrder`)으로 제공하고, 개념 노드별 숙련도(`UNTRIED`/`WEAK`/`MASTERED`), 직계 선수/후속 개념 이동, 난이도(`하→중→상`)순 연습 문제를 지원합니다.
3. **🌲 선수 개념 역추적 AI 튜터 (RAG)**
   - 틀린 문제의 `concept_id`에서 `math_concept_edges`를 `from_concept_id → to_concept_id` 방향으로 역추적하여 부족한 기초 개념을 진단하고, LaTeX 기반 단계별 해설을 생성·저장합니다.
4. **📸 손글씨 풀이 노트 Vision 채점 & 과정 첨삭**
   - 공책에 푼 풀이 사진(JPG/PNG/WEBP, ≤10MB)을 업로드하고 90° 단위 정방향 회전 보정 후 멀티모달 Vision AI로 OCR·줄 단위 검산·부분점수(0~100)·최초 오류 단계를 첨삭합니다.
5. **🎯 오답 클리닉 — 징검다리 & 쌍둥이 극복 졸업 인증**
   - **징검다리 문제**: 선수 개념(`to_concept_id`)에 매핑된 쉬운 문항으로 워밍업
   - **쌍둥이 극복 졸업 인증**: 동일 `concept_id`의 쌍둥이 문제를 해결하면 원 오답 항목이 자동으로 `극복 완료` 처리
6. **📊 AI 주간 메타인지 학습 리포트**
   - 최근 N일(기본 7일) 풀이 통계와 반복 오답·뿌리 선수 개념을 분석해 주간 메타인지 리포트와 다음 주 3-Step 실천 루틴을 처방·아카이빙합니다.
