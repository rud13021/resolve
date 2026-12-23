# 📚 [SSAFY 관통 프로젝트] Re:Solve 데이터 파이프라인 · 정제 히스토리 & 서비스 아키텍처 가이드 (`v2.6`)

> **문서 목적**: **Re:Solve : 개념 역추적·AI 첨삭 수학 성장 플랫폼**의 원본 데이터 수집 → 1~7차 정제(이상치 탐지 `SELECT` · 수학적 검산 · SQL 보정 · 0건 회귀 검증 · 현직 교과서 편집자 검수) → MySQL 8.4 적재 → AI 모델/3중 폴백 최적화 · 모바일 퍼스트 UI/UX까지의 전체 구축 내역을 정리한 기준 문서입니다.  
> **관련 문서**: `docs/db_design_guide.md` (`v2.8`), `docs/schema.sql`, `docs/api_spec.md` (`v1.13`), `docs/ai_utilization_guide.md` (`v1.4`)

---

## 📂 1. 프로젝트 레포지토리 구조 (`resolve/`)

무거운 AI Hub 원본 JSON 파일과 중간 백업 CSV는 Git에서 제외하고, 아래 **정제 CSV 3종**과 원클릭 통합 노트북·적재·보정·SQL 일괄 정제 스크립트만 공유합니다.

```text
📁 resolve/                                       <-- GitLab 저장소 루트
 ├── 📄 .gitignore
 ├── 📄 README.md
 ├── 📁 data_pipeline/
 │    ├── 📄 build_math_dataset.ipynb             (원클릭 통합 전처리 노트북 — Run All로 최종 CSV 3종 재생성)
 │    ├── 📄 jsontocsv1.ipynb                     (초기 1차 전처리 실험 이력 보존본)
 │    ├── 📄 fix_data_bugs.py                     (2차 보정 스크립트: 전수 무결성 검증 · 도메인 TF-IDF 재매핑)
 │    ├── 📄 load_csv_to_mysql.py                 (MySQL 8.4 3NF 기준 일괄 적재 스크립트)
 │    ├── 📁 sql/
 │    │    └── 📄 clean_math_problems.sql         (3~7차 SQL 일괄 정제 스크립트 — v2.5)
 │    └── 📁 output_csv/
 │         ├── 📄 math_concepts.csv               (초·중·고 수학 개념 사전 — 1,631건)
 │         ├── 📄 math_concept_edges.csv          (상위 → 선수 개념 지식 그래프 — 3,446건)
 │         └── 📄 math_problems_clean_final.csv   (통합 문제 은행 — 1,976건 적재 → SQL 정제 1,918건)
 ├── 📁 docs/
 │    ├── 📄 data_pipeline_guide.md               (현재 문서 v2.6)
 │    ├── 📄 db_design_guide.md                   (ERD 26개 테이블, 로컬 DB 세팅 가이드 v2.8)
 │    ├── 📄 api_spec.md                          (전체 REST API 명세서 v1.13)
 │    ├── 📄 ai_utilization_guide.md              (AI 3중 폴백 · 프롬프트 엔지니어링 가이드 v1.4)
 │    ├── 📄 schema.sql                           (MySQL 8.4 통합 DDL — 001~012 전체 26개 테이블 반영)
 │    └── 📁 migrations/                          (001_member_social_login ~ 012_site_notice_banned_word)
 ├── 📁 backend/                                  (Spring Boot + MyBatis)
 ├── 📁 frontend/                                 (Vue 3 + KaTeX + Mobile-First 디자인 시스템)
 └── 📁 ai-server/                                (Python FastAPI v0.2.3 · 3중 폴백 GMS gpt-5.4-mini / gemini-3.5-flash)
```

---

## 🔗 2. 최종 데이터셋 스펙 및 단계별 변화 요약 (`v2.5`)

### 2-1. 파이프라인 단계별 문항 수 변화

| 파이프라인 단계                         | 수행 스크립트                                                | 핵심 처리 내용                                                                                                                                                                                                                                                                                          |        문항 수 변화         |
| :-------------------------------------- | :----------------------------------------------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | :-------------------------: |
| **1차 수집·통합**                       | `jsontocsv1.ipynb`                                           | AI Hub(`S3_`) + Hugging Face(`KMMLU`, `Orca-Math`) + OpenAI(`MMMLU KO_KR`) 통합, 이미지 필수 문항 ~400건 선제 제거, 초기 `concept_id` 매핑                                                                                                                                                              |        → **2,010건**        |
| **2차 전수 무결성 보정 (`v2.0`)**       | `fix_data_bugs.py`<br>_(통합본: `build_math_dataset.ipynb`)_ | HTML 표 OCR 숫자 손상(30건)·수식 누락(4건) 제거, 2022 개정 교육과정 기반 `category` 오분류 217건 교정, 주관식 오염 37건 정리, 학년/단원 필터링 TF-IDF 정밀 재매핑                                                                                                                                       | 2,010 → **1,976건** (`-34`) |
| **3차 실화면 QA SQL 정제 (`v2.1`)**     | `clean_math_problems.sql`                                    | OCR 오타 교정, `⑤` 보기 중복 4건 정리, KMMLU 여집합(`Aᶜ`)·행렬 지수·평문 거듭제곱(1~3자리) 위첨자 일괄 보정, `\differentialD` 표준화, 이미지/표 깨짐 불량 문항 20건 FK 보호 삭제                                                                                                                        | 1,976 → **1,956건** (`-20`) |
| **4차 정밀 QA SQL 정제 (`v2.2`)**       | `clean_math_problems.sql`                                    | 수열 제곱/첨자 충돌(`a₂²` vs `a₂₂`) 선교정 + 수열 아래첨자(`aₙ`, `bₙ`, `Sₙ`) 보정, S3 깨진 보기·HTML 잔여물·중복/빈 번호 정리, MMMLU 평문 LaTeX 보기 43건 `$` 래핑, 엑셀 날짜 오염(`2-Jan` 등) 8건 분수 원복, HWP 깨짐 문자 제거, `<p>`→`⟨p⟩`·부등호 HTML 오인 방어, 조건 누락·출제 오류 5건 삭제       | 1,956 → **1,951건** (`-5`)  |
| **5차 PDF·전수 QA SQL 정제 (`v2.3`)**   | `clean_math_problems.sql`                                    | 수식 내 공백 없는 `<b` HTML 오인 5건 방어, 3차원 좌표 오타(`KMMLU_Math_test_253`: `A(1. 0, -1)` → `A(1, 0, -1)`) 단독 교정, 객관식 보기 22건 및 `S3_` 본문 소수점 OCR 공백(`9. 8` → `9.8`) 일괄 제거                                                                                                    |     **1,951건** (유지)      |
| **6차 대학·화폐수식 SQL 정제 (`v2.4`)** | `clean_math_problems.sql`                                    | KMMLU 누락 위·아래첨자 7건(`+4m²+`, `log₃(-n³+15n²...)`, `R³`, `a₀~a₁₀`, `m₁, m₂`) 개별 정제, MMMLU 대학수학·고등심화 평문 ASCII 수식(`sqrt()`, `^`, `_`, 이중 첨자 `a_{i_k}`, `\lim`) KaTeX 일괄 정제, 화폐 달러(`$`)·퍼센트(`%`) KaTeX 충돌 8건 교정 (`question_odd_dollar`·`raw_sqrt` 포함 0건 통과) |     **1,951건** (유지)      |
| **7차 전수 감사·개념 교정 SQL 정제 (`v2.5`)** | `clean_math_problems.sql` | `S3` 수식 밖 `\%` 8건·보기 혼입(`#465`)·번호 누락(`#104`)·원문자 함수(`#609`)·어순 복원, `KMMLU` 그리스문자/여집합/이항계수/로그 밑 보정, `MMMLU` `\#`·`\in`·환(`\mathbb{Z}_3`) KaTeX 정규화, `ORCA_KR` 오역·중복단위(`cm(cm)`) 교정, 핵심 개념(`concept_id`) 오매핑 **153건** 전수 재매핑, 수식 증발·출제오류·복수정답 **29건** FK 보호 삭제 (`v2.5` 확장 회귀 검증 0건 통과 · 현직 고교 공통수학2·미적분1 교과서 편집자 해설 검수 양호) | 1,947 → **1,918건** (`-29`, 클린 DB 기준) |

### 2-2. 최종 마스터 테이블 스펙

1. **`math_concepts` (1,631건)**: 초·중·고 교육과정 핵심 개념 사전 (`concept_id`, `name`, `semester`, `description`, `chapter`) — 개념명 내 리터럴 `\n` 노이즈 5건 제거 및 `\differentialD` → `\mathrm{d}` 표준화 완료
2. **`math_concept_edges` (3,446건)**: **상위/후속(`from_concept_id`) → 하위/선수(`to_concept_id`)** 지식 그래프 (`from_name`, `to_name`은 3NF 정규화에 따라 적재 시 제외하고 `JOIN` 조회)
3. **`math_problems` (최종 1,918건 — 클린 DB 기준)**:
   - **중학교 (794문항)**: 문자와 식(486) · 확률과 통계(155) · 수와 연산(137) · 기하(11) · 함수(5)
   - **고등학교 (924문항)**: 확률과 통계(270) · 고등심화(대수/미적분)(265) · 문자와 식(대수)(164) · 함수와 수열(67) · 문자와 식(54) · 기하(53) · 함수(29) · 미적분(22)
   - **대학교 (200문항)**: 대학수학(미적분/선형대수)(101) · 대학수학(현대대수)(99)

### 🔑 RDB 참조 무결성 구조

- `math_problems.concept_id` (FK) → `math_concepts.concept_id` (PK)
- `math_concepts.concept_id` (PK) ↔ `math_concept_edges.from_concept_id (상위) / to_concept_id (선수)` (FK)
- **설계 효과**:
  1. **Spring Boot 단독 조회**: AI 서버 호출 없이 MySQL `WITH RECURSIVE` 쿼리만으로 _틀린 문제의 핵심 개념_, _선수 개념 구멍 지도_, *단계별 개념 트레일*을 즉시 화면에 렌더링
  2. **RAG 환각 억제**: LLM 프롬프트에 매핑된 정확한 교육과정 개념 설명(`description`)과 선수 개념 트리를 컨텍스트로 주입해 교육과정 기반 코칭 품질 확보

---

## ⚙️ 3. DB 적재 파이프라인 (End-to-End 실행 절차)

`docs/schema.sql`은 `001 ~ 012` 마이그레이션이 모두 반영된 **총 26개 테이블**을 일괄 초기화하므로, 클린 세팅 시 **통합 DDL 생성 → Python CSV 적재(FK 부모→자식 순) → SQL 정제(`v2.5`)** 순서로 실행합니다. _(원본 JSON부터 CSV를 처음부터 다시 생성할 때는 `data_pipeline/build_math_dataset.ipynb`에서 `Run All` 1회만 실행하면 중간 임시 CSV 없이 최종 3종 CSV가 그대로 생성됩니다.)_

```bash
# Step 1) MySQL Workbench에서 docs/schema.sql 전체 실행 (001~012 반영 총 26개 테이블 일괄 생성)

# Step 2) Python 일괄 적재 (math_concepts -> math_concept_edges -> math_problems 순 적재)
pip install pandas pymysql cryptography
cd data_pipeline
winpty python load_csv_to_mysql.py   # Windows Git Bash (PowerShell/macOS: python load_csv_to_mysql.py)

# Step 3) MySQL Workbench에서 data_pipeline/sql/clean_math_problems.sql 전체 실행 (v2.5 최종 1,918건)
```

### 적재 단계 핵심 설계 포인트 (`load_csv_to_mysql.py`)

- **문자셋 원형 보존**: `utf8mb4` 연결을 강제해 LaTeX 백슬래시, 원문자(`①~⑤`), 유니코드 위·아래첨자(`²`, `ᶜ`, `ₙ`), 수학 꺾쇠(`⟨p⟩`), HTML `<table>` 손실 차단
- **3NF 정규화 적재**: CSV 검수용 중복 컬럼(`from_name`, `to_name`, `concept_name`)을 적재 시 제외하고 서비스 조회 시 `math_concepts`와 `JOIN`
- **FK 순서 & NULL 처리**: `math_concepts` → `math_concept_edges` → `math_problems` 순서로 배치 `INSERT`하며, 주관식 `choices`의 `NaN`은 DB `NULL`로 치환

---

## 🔄 4. 1~2차 Python 전처리 및 무결성 보정 (`build_math_dataset.ipynb` 통합)

초기 시행착오가 분산되어 있던 `jsontocsv1.ipynb`와 `fix_data_bugs.py`에서 중복 임시 CSV 저장·덮어쓰기 1차 TF-IDF 매핑을 제거하고, 한 번의 `Run All`로 동일한 정제 CSV 3종을 재현하는 **`build_math_dataset.ipynb`**로 정리했습니다.

### [Stage 1~2] 이기종 4개 수학 데이터셋 수집·표준화

- **AI Hub 수학 지식체계 JSON**: 1,631개 개념 노드(`math_concepts`, 리터럴 `\n` 5건 제거)와 3,446개 선수-후속 연결(`math_concept_edges`) 추출
- **AI Hub 중·고등 문제(`S3_`)**: 외부 이미지(도형·히스토그램·그래프)에 의존하는 ~400건 및 VLM 이미지 캡션 노이즈를 선제 필터링하고 순수 텍스트·LaTeX·HTML `<table>`만으로 완결되는 문항 선별
- **Hugging Face `KMMLU` (Math) & `Orca-Math` (KR)**: 고등 심화 객관식과 중등 서술형 응용 주관식을 결합하고 단위 지수(`cm3`, `m2` 등) 오추출 방지 정규식 적용
- **OpenAI `MMMLU` (`KO_KR`)**: 대학교 전공 수학(`college_mathematics`, `abstract_algebra`)과 고교 심화 보강, 전체 객관식 정답을 `①~⑤` 단일 원문자로 표준화

### [Stage 3~4] 전수 무결성 2차 보정 & 도메인 TF-IDF 정밀 매핑 (`v2.0`)

1. **HTML 표 OCR 손상 & 수식 누락 제거 (34건 삭제: `2,010 → 1,976건`)**: 표 셀 내부 `$3$0` 숫자 깨짐 30건 및 지문 수식 통누락 4건 제거
2. **2022 개정 교육과정 성취기준 기반 `category` 오분류 217건 교정**: 중1 통계·고1 복소수·중2 일차함수/기하 등 잘못 묶인 영역 라벨을 성취기준 키워드로 재분류해 총 11개 표준 영역 확립
3. **주관식 데이터 오염 37건 정리**: 주관식 `choices` 오염 값을 `NULL`로, `answer` 앞 원문자(`①~⑤`)·`=` 기호 제거
4. **학년·단원 필터링 TF-IDF 정밀 재매핑**: HTML 태그와 더미 문구가 코사인 유사도를 왜곡하던 문제를 해결하기 위해 태그·노이즈 제거 후 **동일 학교급·관련 단원 후보군으로 1차 필터링 → TF-IDF 재매핑** 수행

---

## 🔍 5. 3~7차 실화면 QA 기반 이상치 탐지(`SELECT`) → 정제(`UPDATE/DELETE`) → 검증 사이클

실제 Vue 3(KaTeX + DOMPurify) 화면과 오답 시험지 PDF 출력에서 발견된 결함들을 **① `SELECT` 전수 탐지 → ② 수학적 검산 및 예외 분리 → ③ SQL(`clean_math_problems.sql`) 작성 → ④ 0건 회귀 검증**의 4단계 사이클로 해결했습니다.

### 5-1. 이상치 탐지용 `SELECT` 진단 쿼리 (Discovery Queries)

무작정 정규식 일괄 `UPDATE`를 실행하면 정상 문항을 훼손할 위험이 있으므로, 먼저 아래 `SELECT` 쿼리로 전수 후보를 추출하고 패턴을 분류했습니다.

```sql
-- [탐지 1] 본문 수식/조건 누락 결손 문항 탐지
SELECT problem_id, problem_code, question_text
FROM math_problems
WHERE question_text REGEXP '(은|는|이|가)[[:space:]]+(라|이라)[[:space:]]*정의'
   OR question_text REGEXP '(은|는|이|가)[[:space:]]*,'
   OR question_text REGEXP '=[[:space:]]*(일|이|라|이고|이면|을|를)';

-- [탐지 2] KMMLU 수열 평문에서 아래첨자 vs 거듭제곱 충돌 후보 전수 추출
SELECT problem_id, problem_code, question_text
FROM math_problems
WHERE problem_code LIKE 'KMMLU_%'
  AND question_text NOT LIKE '%$%'
  AND (
      REGEXP_LIKE(question_text, '(?<![a-zA-Z])[abS](n|k|[0-9])[2-9]', 'c')
      OR (
          REGEXP_LIKE(question_text, '수열|등차|등비|첫째항|일반항|귀납적', 'c')
          AND REGEXP_LIKE(question_text, '(?<![a-zA-Z])[nrxy][2-9]', 'c')
      )
  );

-- [탐지 3] 객관식 보기 깨짐 전수 탐지
SELECT problem_id, problem_code, choices
FROM math_problems
WHERE choices IS NOT NULL
  AND (
      choices REGEXP '[①②③④⑤][[:space:]]*\\\\'
      OR INSTR(choices, '$ $') > 0
      OR (LENGTH(choices) - LENGTH(REPLACE(choices, '$', ''))) % 2 = 1
      OR choices LIKE '%</%'
      OR choices REGEXP '[①②③④⑤][[:space:]]*/'
  );

-- [탐지 4] MMMLU 원본 CSV의 엑셀 날짜 자동변환 오염 탐지 (1/2 -> 2-Jan, 2/69 -> Feb-69 등)
SELECT problem_id, problem_code, choices
FROM math_problems
WHERE problem_code LIKE 'MMMLU_%'
  AND choices REGEXP '(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)-[0-9]|[0-9]-(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)';

-- [탐지 5] 전체 출처 본문·해설의 '<영문자' HTML 태그 오인 위험 탐지
SELECT problem_code, LEFT(question_text, 120) AS q_preview
FROM math_problems
WHERE question_text REGEXP '<[a-zA-Z]'
  AND question_text NOT REGEXP '<(table|tbody|thead|tr|td|th|div|span|br|p|sub|sup|b|i|strong|em|img|ul|ol|li)[ >]';

-- [탐지 6] 소수점 OCR 공백('9. 8') 탐지 및 비-S3 예외 분리 (목록 번호·좌표 오타 충돌 방지)
SELECT problem_code, LEFT(question_text, 140) AS preview
FROM math_problems
WHERE problem_code NOT LIKE 'S3_%'
  AND question_text REGEXP '[0-9]\\. [0-9]';

-- [탐지 7] MMMLU(대학수학·고등심화) 평문 ASCII 수식(sqrt, ^, _) 및 화폐 '$' 홀수 개 문항 탐지
SELECT problem_id, problem_code, LEFT(question_text, 140) AS q_preview
FROM math_problems
WHERE problem_code LIKE 'MMMLU_%'
  AND (
      question_text REGEXP 'sqrt\\(|\\^|_[0-9a-zA-Z{]'
      OR (LENGTH(question_text) - LENGTH(REPLACE(question_text, '$', ''))) % 2 = 1
  );
```

### 5-2. 핵심 트러블슈팅 8선 & 정제 SQL 로직

#### ① KMMLU 평문 거듭제곱(1~3자리) 위첨자 보정 & 첨자 오변환 차단 (`v2.1`)

- **문제**: KMMLU 평문에 LaTeX `$`가 없어 `(x-1)²`, `2[x]²`, `x¹¹`, `Aᶜ`가 `(x-1)2`, `2[x]2`, `x11`, `Ac`로 뭉개져 가독성이 저하됨
- **해결 전략**:
  - 문항 내 `[xyzt][01]`(좌표 첨자 `x1`, `x2`) 또는 `수열|등차|등비|첫째항|일반항|귀납적` 신호가 있으면 거듭제곱 일괄 변환에서 제외해 오변환 차단
  - 두~세 자리 지수(`x11`→`x¹¹`, `x100`→`x¹⁰⁰`)는 `1(?=[0-9])`로 첫 자리만 먼저 위첨자화한 뒤 후속 숫자를 연쇄 치환하는 **2-Pass 정규식** 적용

```sql
-- 1-Pass: 변수(x, y, z, t) 거듭제곱 변환 (0/1 첨자 문항 제외 가드)
UPDATE math_problems
SET question_text = REGEXP_REPLACE(
      REGEXP_REPLACE(question_text, '(?<!ma|co|de|qr|in)([xyzt])1(?=[0-9])', '$1¹', 1, 0, 'c'),
      '(?<!ma|co|de|qr|in)([xyzt])2', '$1²', 1, 0, 'c')
WHERE problem_code LIKE 'KMMLU_%'
  AND question_text NOT LIKE '%$%'
  AND NOT REGEXP_LIKE(CONCAT(question_text, ' ', IFNULL(choices, '')), '(?<![a-zA-Z])[xyzt][01](?![0-9])', 'c');

-- 2-Pass: 위첨자 뒤 후속 숫자 연쇄 변환으로 2~3자리 지수 완성 (x¹1 -> x¹¹)
UPDATE math_problems
SET question_text = REGEXP_REPLACE(question_text, '([⁰¹²³⁴⁵⁶⁷⁸⁹])1', '$1¹', 1, 0, 'c')
WHERE problem_code LIKE 'KMMLU_%'
  AND CONCAT(question_text, ' ', IFNULL(choices, '')) REGEXP '[⁰¹²³⁴⁵⁶⁷⁸⁹][0-9]';
```

#### ② 수열 아래첨자 vs 제곱 충돌 해결 — 수학적 검산 기반 선교정 (`v2.2`)

- **문제**: 평문 수열에서 `a22`는 제22항($a_{22}$)일 수도, 둘째항의 제곱($a_2^2$)일 수도 있어 단순 정규식으로 일괄 치환하면 문제가 망가짐
- **수학적 검산 결과 (`[탐지 2]` 출력 5건 전수 검증)**:

| 문제 코드             | 원문 표현       | 수학적 검산 근거                                                                                                                     | 최종 교정                      |
| :-------------------- | :-------------- | :----------------------------------------------------------------------------------------------------------------------------------- | :----------------------------- |
| `KMMLU_Math_test_294` | `S4 - S2 = a22` | $a_1=\frac{1}{3}$일 때 $\frac{1}{3}r^2(1+r)=(\frac{1}{3}r)^2 \Rightarrow r=-\frac{2}{3} \Rightarrow S_4=\frac{13}{81}$ (보기 ① `13`) | `S₄ - S₂ = a₂²`                |
| `KMMLU_Math_train_17` | `a1=1, a22,`    | $a_1=1, a_2=2$일 때 주기 6 합 = 7 → 18항 합 = 21 (보기 ④ `21`)                                                                       | `a₁=1, a₂=2,` (등호 누락 오타) |
| `KMMLU_Math_train_38` | `a12의 값은?`   | $d=-2, a_3=11 \Rightarrow a_{12}=-7$ (보기 ① `-7`)                                                                                   | `a₁₂` (정상 두 자리 첨자)      |
| `KMMLU_Math_test_155` | `Sn = 2n2-n`    | 수열 합 공식의 이차식                                                                                                                | `Sₙ = 2n²-n`                   |
| `KMMLU_Math_test_218` | `r2+1의 값은?`  | 공비 $r$의 제곱                                                                                                                      | `r²+1`                         |

- **해결**: 예외 5건을 **먼저 개별 선교정**한 뒤, 수열 문항 중 **문자별 첨자 신호**(`{an}`/`an`/`a1`, `{bn}`, `Sn`/`S1`)가 실제로 존재하는 문항에만 아래첨자(`aₙ₊₂`, `a₈`, `Sₙ`)를 일괄 변환하는 **2중 가드** 적용

```sql
-- 1) 수학적 검산 기반 예외 선교정 (아래첨자 변환 전 실행)
UPDATE math_problems
SET question_text = REPLACE(REPLACE(question_text, 'S4 - S2 = a22', 'S₄ - S₂ = a₂²'), 'n제항', '제n항')
WHERE problem_code = 'KMMLU_Math_test_294';

-- 2) 문자별 첨자 신호 가드 기반 아래첨자 일괄 변환 (an+2 -> aₙ₊₂, a8 -> a₈)
UPDATE math_problems
SET question_text = REGEXP_REPLACE(
      REGEXP_REPLACE(question_text, '(?<![a-zA-Z])an\\+([0-9])', 'aₙ₊$1', 1, 0, 'c'),
      '(?<![a-zA-Z])a8', 'a₈', 1, 0, 'c')
WHERE problem_code LIKE 'KMMLU_%'
  AND question_text NOT LIKE '%$%'
  AND REGEXP_LIKE(question_text, '수열|등차|등비|첫째항|일반항|귀납적', 'c')
  AND REGEXP_LIKE(question_text, '\\{a[nk]\\}|(?<![a-zA-Z])a(n[+-][0-9]|n(?![a-zA-Z])|[01](?![0-9]))', 'c');
```

#### ③ 객관식 보기 파손 · MMMLU `$` 누락(43건) · 엑셀 날짜 오염(8건) 복원 (`v2.2`)

- **S3 보기 깨짐**: 여는 `$` 누락으로 윈도우 폰트에서 `₩ 16`으로 깨지던 `S3_고등_1_020480`, 번호/구분자가 통째로 누락된 `S3_중등_3_015382`(정답 `②` 및 해설 대조 후 복원), HTML 잔여 태그(`</span></div>`), 빈 번호 토큰(`① 6 / ② / ② 9`), 동일 보기 중복(`① 18 / ① 18`), HWP 사설 유니코드 문자(`U+E000~U+F8FF`) 일괄 정리
- **MMMLU 평문 LaTeX 보기 43건 `$` 자동 래핑**: `\frac`, `\sqrt`, `\infty`가 평문으로 저장된 보기에 `REGEXP_REPLACE`로 `$...$` 자동 감싸기 + 닫는 중괄호 누락 1건(`\frac{\sqrt{2465}}{9}`) 수정
- **MMMLU 엑셀 날짜 오염 8건 분수 원복**: 원본 CSV가 엑셀에서 미국식 날짜(`2-Jan`, `12-Jul`, `8-May`, `3-Feb`)로 변질된 8개 문항을 오름차순 분수 패턴(`1/2`, `7/12`, `5/8`, `2/3`)으로 복원

#### ④ HTML 태그 오인 방어 (`7-5 ~ 7-6)`, `v2.2 ~ v2.3`)

- **문제**: `MathContent(mode="html")` 통과 시 생성 부분군 `<p>`(`MMMLU_abstract_algebra_1`)나 수식 내 공백 없는 부등호(`0≤a≤b<c<12`, `$a \leq x<b$`, `$a<b$`)가 `DOMPurify`에 의해 HTML 태그로 오인돼 텍스트가 잘릴 위험 존재
- **해결**: `<p>` → 수학 꺾쇠 `⟨p⟩`, 부등호 앞뒤 공백 보정(`x<b$` → `x < b$`, `$a<b$` → `$a < b$`)을 적용해 본문·해설 전수 0건 방어 완료

#### ⑤ 소수점 OCR 공백 제거 & 3차원 좌표 오타 분리 교정 (`7-7 ~ 7-9)`, `v2.3`)

- **문제**: AI Hub(`S3_`) OCR 원본에서 `9. 8시간`, `15. 5점`, `3. 14`처럼 소수점 뒤에 공백이 들어가 시험지 PDF 가독성을 해침. 단, 무작정 전체 치환 시 비-`S3` 문항의 `KMMLU_Math_test_253`(`A(1. 0, -1)` — 3차원 좌표 쉼표 오타)이 `A(1.0, -1)`로 훼손되는 함정 발견
- **해결**: `[탐지 6]`으로 비-`S3` 문항을 선분리해 `KMMLU_Math_test_253`만 `A(1, 0, -1)`로 단독 교정하고, 검증 완료된 `choices`(22건)와 `S3_` 본문에만 `REGEXP_REPLACE('([0-9])\\. ([0-9])', '$1.$2')` 적용

#### ⑥ 불량 문항 FK 보호 삭제 & 비표준 LaTeX 표준화 (`v2.1 ~ v2.2`)

- KaTeX 미지원 매크로 `\differentialD` → `\mathrm{d}` 일괄 표준화 (`math_concepts`, `math_problems`)
- 원본에서 함수식·첫째항이 통째로 빠져 **AI 튜터 환각을 유발하던 결손 문항**(`KMMLU_Math_train_6`, `test_12`, `test_142`), 출제 오류 전항 정답 문항(`test_61`), 보기 전면 파손 문항(`S3_중등_2_019139`) 및 이미지 의존 20건을 `NOT EXISTS` FK 보호 조건으로 안전 삭제

#### ⑦ 대학수학·고등심화 ASCII 수식 KaTeX 정제 · 화폐 `$` 충돌 방어 & KMMLU 누락 첨자 보정 (`[11]`, `v2.4`)

- **문제**:
  - `MMMLU` 대학수학(`abstract_algebra`, `college_mathematics`)과 일부 고등심화 문항에 `$` 구분자 없는 평문 ASCII 수식(`sqrt(2)`, `S_5`, `Z_8[x]`, `x^5`, `x_(n+1)`, `lim_n→∞`, 이중 첨자 `a_i_k`)이 그대로 노출됨
  - 미국 번역 문항(`MMMLU_high_school_mathematics`) 8건에 화폐 기호(`$325.00`, `$\$10,\!000$`, `$ 15 % $` 등)가 들어가 KaTeX 수식 구분자와 충돌하거나 `%` 주석 깨짐을 유발
  - `KMMLU` 평문에서 `m`·`n`·`a`/`b` 등 제외 가드에 걸려 남았던 7건(`+4m2+`, `log3(-n3+15n2...)`, `공간 R3`, `a0~a10`, `m1, m2`) 발견
- **해결**:
  - KMMLU 7건 및 `공간 R³`는 오변환 없이 문항별 개별 정확 교정 수행
  - 화폐 달러(`$`)·이스케이프(`\$`)·퍼센트(`%`) 8건을 한글 단위(`4,000달러`, `10,000달러`) 및 `$15\%$`로 선교정 (`LIKE`의 백슬래시 이중 이스케이프 회피를 위해 `INSTR` 사용)
  - 이중 첨자(`a_{i_k}`)·복합 수식·분수 보기 선교정 후, 나머지 MMMLU 평문 본문·보기의 `sqrt()`, `_`, `^`(다자리 밑 포함)을 단일 패스 정규식으로 KaTeX 일괄 변환하여 `question_odd_dollar` · `raw_sqrt` 포함 **0건 회귀 검증** 달성

#### ⑧ 실화면 전수 감사 기반 개념 오매핑 153건 재매핑 · `ORCA_KR` 오역 교정 & 결손 문항 29건 추가 제거 (`[12]`, `v2.5`)

- **문제**:
  - 6차 정제 이후 전수 실화면 검수에서 외부 데이터셋(`ORCA_KR` 130건·`KMMLU` 15건·`MMMLU` 7건)과 `S3_` 1건의 개념(`concept_id`) 오매핑이 확인됨 (`ORCA_KR`의 `정다면체의 종류` 27건 쏠림, `무게`→`무게중심`, `승현`→`현의 길이`, `선물 상자 부피`→`구의 부피` 등)
  - `ORCA_KR` 번역 오류(`cm(cm)` 5건, `입방 센티미터(cm)`, `정육면체`↔`직육면체`, `문자열`→`끈`, `사변형 피라미드`→`정사각뿔`, `게이영`→`가영`) 및 `S3_` 수식 밖 `몇 \%`(8건)·원문자 함수(`#609`: `f^{-1}④=2`)·보기 본문 혼입(`#465`)·번호 누락(`#104`) 발견
  - `KMMLU` 평문 그리스문자 거듭제곱(`ω`, `α`, `β`)·대문자 여집합(`Aᶜ`/`Bᶜ`/`Sᶜ`)·이항계수·로그 밑 누락과 `MMMLU` 미이스케이프 `#`(`#1627`), 수식 밖 `\in`(`#1464`), 환(`\mathbb{Z}_3`) 혼재 표기 확인
  - 원문 OCR 단계에서 조건식·등식·곡선식이 통째로 증발한 `KMMLU` 25건, 출제오류 전항정답 `KMMLU_Math_test_90`, VLM 캡션 잔여 `S3_중등_2_019068`, 복수정답+보기 누락 `S3_중등_1_020076`, 원문 손상 명제 `MMMLU_abstract_algebra_34` 등 풀이 불가 문항 29건 확인
- **해결**:
  - `math_concepts` 실존 PK 기준으로 4개 출처 핵심 개념 오매핑 **153건**을 전수 재매핑
  - `S3_`/`KMMLU`/`MMMLU`/`ORCA_KR` 텍스트·보기·KaTeX 결함 정밀 교정 및 불량 문항 **29건** FK 보호 안전 삭제 (`1,947 → 1,918건`)
  - 6개 확장 회귀 검증 항목(`s3_escaped_pct_outside_math`, `unescaped_hash_in_math`, `dup_cm_unit`, `circled_func_bug`, `mc_incomplete_choices`, `kmmlu_missing_cond`)을 추가해 **전수 0건 회귀 검증** 달성 및 현직 고교 공통수학2·미적분1 교과서 편집자 피드백(해설 퀄리티·표현 오류 양호) 확보

### 5-3. 정제 완료 후 0건 회귀 검증 쿼리 (`v2.5` Final Validation Query)

`clean_math_problems.sql` 실행 후 아래 검증 쿼리가 **0건**을 반환하면 보기 파손·본문/보기 `$ 짝 불일치`·평문 `sqrt(` 잔여·HTML 잔여물·소수점 OCR 공백·HTML 태그 오인 위험이 전수 해소되었음을 보증합니다.

```sql
SELECT problem_code, 'choices_broken' AS issue
FROM math_problems
WHERE choices IS NOT NULL
  AND (
      choices REGEXP '[①②③④⑤][[:space:]]*\\\\'
      OR (LENGTH(choices) - LENGTH(REPLACE(choices, '$', ''))) % 2 = 1
      OR choices LIKE '%</%'
      OR choices REGEXP '([①②③④⑤][^/]*?)[[:space:]]*/[[:space:]]*\\1(?=[[:space:]]*(?:/|$))'
      OR choices REGEXP '[\\uE000-\\uF8FF]'
      OR choices REGEXP '[0-9]\\. [0-9]'
  )
UNION ALL
SELECT problem_code, 'question_odd_dollar' AS issue
FROM math_problems
WHERE (LENGTH(question_text) - LENGTH(REPLACE(question_text, '$', ''))) % 2 = 1
UNION ALL
SELECT problem_code, 'raw_sqrt' AS issue
FROM math_problems
WHERE question_text LIKE '%sqrt(%'
   OR IFNULL(choices, '') LIKE '%sqrt(%'
UNION ALL
SELECT problem_code, 's3_question_decimal_space' AS issue
FROM math_problems
WHERE problem_code LIKE 'S3_%'
  AND question_text REGEXP '[0-9]\\. [0-9]'
UNION ALL
SELECT problem_code, 'html_lt_tag_risk' AS issue
FROM math_problems
WHERE question_text REGEXP '<[a-zA-Z]'
  AND question_text NOT REGEXP '<(table|tbody|thead|tr|td|th|div|span|br|p|sub|sup|b|i|strong|em|img|ul|ol|li)[ >]'
UNION ALL
SELECT problem_code, 's3_escaped_pct_outside_math' AS issue
FROM math_problems
WHERE problem_code LIKE 'S3_%'
  AND INSTR(question_text, '몇 \\%') > 0
UNION ALL
SELECT problem_code, 'unescaped_hash_in_math' AS issue
FROM math_problems
WHERE question_text REGEXP '\\$[^$]*(?<!\\\\)#[^$]*\\$'
UNION ALL
SELECT problem_code, 'dup_cm_unit' AS issue
FROM math_problems
WHERE INSTR(question_text, 'cm(cm)') > 0
UNION ALL
SELECT problem_code, 'circled_func_bug' AS issue
FROM math_problems
WHERE question_text REGEXP '[a-zA-Z})][①②③④⑤]|[①②③④⑤][[:space:]]*='
UNION ALL
SELECT problem_code, 'mc_incomplete_choices' AS issue
FROM math_problems
WHERE problem_type = '객관식'
  AND (choices IS NULL OR INSTR(choices, '②') = 0)
UNION ALL
SELECT problem_code, 'kmmlu_missing_cond' AS issue
FROM math_problems
WHERE problem_code LIKE 'KMMLU_%'
  AND (question_text LIKE '%가 를 %' OR question_text LIKE '%단,  는 %' OR question_text LIKE '%÷?%');
-- 기대 결과: 0 rows returned (2026-12-21 v2.5 검증 기준)
```

---

## 🧠 6. AI 서버 고도화 & 프론트엔드 모바일 퍼스트 UX 개선

### 6-1. AI 서버 모델 최적화 · 3중 폴백 & 환각 방지 가드레일 (`ai-server v0.2.3`)

- **멀티 프로바이더 3중 자동 폴백 클라이언트 (`llm_client.py`, `config.py`)**:
  - **1순위 SSAFY GMS 텍스트 (`gpt-5.4-mini`)**: 기존 `gpt-4o-mini`의 순열 곱 위수 오계산·환각을 추론 모델로 해소하고, `gpt-5-mini` 지원 종료(Deprecated)에 대응해 직계 후속 `gpt-5.4-mini`로 업그레이드(추론 모델 `temperature` 자동 생략 분기).
  - **1순위 SSAFY GMS Vision (`gemini-3.5-flash`)**: `httpx` 기반 GMS Gemini `generateContent` REST 경로 + `temperature=0.0` 고정으로 첨자(`a₆` vs `a₅`)·숫자 오독을 줄이고 줄 단위 독립 검산 정확도를 향상.
  - **2순위 공용 Gemini Gateway → 3순위 개인 Gemini API**: 1순위 GMS 실패 시 `httpx` 커스텀 `User-Agent`로 공용 게이트웨이 네이티브 REST(`/v1/generate`, `/v1/generate/vision`)로, 동시 장애 시 3순위 개인 Gemini API(`gemini-flash-latest`)로 무중단 자동 전환(실전 `404`+`503` 동시 장애 시 `200 OK` 검증 완료). 단계별 15초 폴백 타임아웃 예약(`FALLBACK_RESERVE_SEC`, 전체 55초)으로 지연 시에도 3순위 실행 여력을 보장.
- **프롬프트 가드레일 & 파싱 안정성 (`app/main.py`)**:
  - **독립 검산 우선 & 비약 금지**: 정답에 억지 끼워맞춤 차단, 결손 문항 시 누락 사실 정직 안내
  - **대학수학 개념 트리 선별 활용**: 중·고등 교육과정 트리 밖의 대학수학 문항에 무관한 고교 개념이 매핑된 경우 억지 인용을 금지하고 정확한 대학수학 기초 정의를 직접 설명
  - **Vision 정밀 OCR & JSON 복구**: 모범 해설 복사 금지, JSON 이스케이프 기반 `_LATEX_COLLISION_RE`(`\rightarrow`, `\theta_1`, `\underline`, `\times`, `\frac`) 자동 복구 파서 적용(최종 파싱 실패 시 `502` 반환 및 선차감 쿼터 자동 환불)
  - **문제 추천 단일화**: LLM을 쓰지 않는 쌍둥이·징검다리 추천은 Spring Boot(`ProblemMapper.xml`, `is_active = 1`)로 단일화하고 AI 서버 미사용 중복 API 제거

### 6-2. 프론트엔드 렌더링 방어 & 모바일 퍼스트 UX 개선

- **수식·표 안전 미리보기 (`frontend/src/utils/mathPreview.js`)**: 카드 말줄임(`...`) 시 HTML `<table>`을 `[표 포함]`으로 치환하고 `$...$` / `$$...$$` 수식 경계 내부에서 절단되지 않도록 방어
- **에듀테크 디자인 시스템 (`main.css`, 전 핵심 뷰 통일)**:
  - `Pretendard` 타이포, `word-break: keep-all`, 버튼 `white-space: nowrap`, 시맨틱 컬러(코발트 블루=핵심 학습, 바이올렛=AI/Vision, 에메랄드=정복 완료, 앰버=취약 진단) 및 모눈종이 Hero + 라이브 프리뷰 카드 적용
  - AI 튜터 · Vision 채점 · 주간 리포트 생성 대기 중 **3단계 진행 상태 안내 + 스켈레톤 로딩 카드** 제공
- **스마트폰 최적화 (`≤ 900px`) & 로컬/외부망 접속**:
  - 모바일 하단 고정 5탭 내비게이션(홈 · 3분진단 · 트레일 · 오답 · 대시보드) + 슬라이드 드로어 메뉴 전환
  - 손글씨 업로드 UI를 **카메라 바로 촬영(`capture="environment"`) / 앨범 선택** 2버튼으로 분리하고, 갤럭시·아이폰 고화소 사진(최대 25MB)을 전송 직전 Canvas에서 2000px 이하로 자동 회전·리사이즈·압축
  - `vite.config.js` `/api` 프록시(`Origin` 헤더 보정 + `allowedHosts: true`)로 내부 Wi-Fi 및 강의실 외부망(`cloudflared` HTTPS 터널)에서 즉시 모바일 시연 가능
- **브랜드 아이덴티티 & 실시간 1:1 상담 (`KakaoChatButton.vue`)**:
  - 전용 R 브랜드 로고(`logo-mark.png`) · 파비콘(`favicon.ico`) · 모바일 홈 화면 아이콘(`apple-touch-icon.png`) 적용
  - 카카오톡 채널 1:1 상담 플로팅 버튼 전역 배치 (모바일 하단 5탭 바 회피 배치 및 `@media print` 자동 숨김)
- **나만의 오답 시험지 인쇄 / PDF 내보내기 (`WrongNoteExamModal.vue`)**:
  - 오답 클리닉 문항 체크 선택(페이지 이동 유지) → 1단/2단 구성 · 풀이 여백 조절 · 뒷장 빠른 정답표 & 모범 해설 자동 페이지 분할 조판
  - `MathContent(mode="html")`로 도수분포표·수식을 원형 렌더링하고, 네이티브 `@page` 여백과 영문 인쇄 제목 치환으로 PDF 스크롤 깨짐 및 한글 메타데이터 깨짐 방지
- **인터랙티브 선수 개념 지식 그래프 (`components/study/ConceptTreePanel.vue`)**:
  - 뿌리 개념 → 핵심 개념 방향 SVG 화살표 + KaTeX 노드 카드, 드래그 패닝 · 상단 줌 컨트롤(`-`/`+`/`초기화`), `구멍 주의(WEAK)` 펄스 및 경로 강조, `지식 그래프 | 단계별 리스트` 전환 지원
- **개념 영상 학습 (`components/common/ConceptVideoPanel.vue`, `utils/conceptVideo.js`)**:
  - 지식 그래프 상세와 개념 트레일 노드(`TrailNodeView.vue`)에 칸아카데미 한국어 · YouTube Data API v3 연동
  - `videoDuration='medium'`(4~20분)으로 `#shorts`를 원천 차단하고, 제목/설명 키워드 일치도 + 교육 채널 스코어링 · HTML 엔티티 디코딩 · `localStorage` 캐싱(`v2`) · 검색 링크 폴백으로 1,631개 전 개념에 안정적인 영상 학습 제공
- **입체 학습 대시보드 4탭 개편 · 16주 학습 잔디 & 45종 성취 뱃지 (`DashboardView.vue`, `components/dashboard/*`, `utils/badges.js`)**:
  - `학습 요약 | 성취 뱃지 | AI 주간 리포트 | 내 학습 일지` 4개 세부 탭(`?tab=`)과 2단 벤토 그리드(좌: 16주 학습 잔디 / 우: 대표 뱃지 9개 쇼케이스)로 스크롤 피로도 단축
  - `getStudyLogs`·`recentTrends`를 병합해 최근 16주(112일) 날짜별 학습 강도(0~4단계)와 최장 연속 학습일(오늘 미풀이 시에도 과거 기록 보존)을 집계
  - 실데이터와 아케이드 로컬 기록을 조합해 **일반 성취 뱃지 34종(풀이·습관, 오답·Vision, AI·트레일, PRO, 챌린지 4종, 아케이드 3종) + 11개 수학 영역별 승급형 마스터 뱃지(총 45종)**, 티어 포인트(`브론즈 10pt` ~ `마스터 100pt`), 학습자 칭호(`Lv.1 개념 입문자` → `Lv.6 Re:Solve 마스터`) 시스템 구현
- **웹 손글씨 · 수식 입력 연습장 → Vision 채점 직결 & 오답 처방전 고도화 (`HandwritingPad.vue`, `ProblemSolveView.vue`, `WrongNoteDetailView.vue`)**:
  - Pointer Events(마우스·터치·스타일러스) 벡터 히스토리 기반 HTML5 Canvas(펜 3색·굵기 3단계·지우개·`Ctrl+Z/Y` Undo/Redo·세로 공간 확장·모눈/줄노트/무지 전환·수학 기호 키패드 & 줄 단위 텍스트 스탬프) 구현
  - Vision 채점 요청 시 화면 가이드 격자·줄선을 제거하고 **순백(`#FFFFFF`) 배경 위 필기만 고해상도 PNG(1.5x)**로 합성해 기존 `POST /api/ai/vision-grade`로 직결 전송(기존 사진 업로드 모드와 `v-show` 전환으로 필기 보존)
  - 오답 클리닉 처방전(`WrongNoteDetailView.vue`)에 원문제 객관식 보기 파싱 및 내 오답·정답 배지 하이라이트, AI 튜터·손글씨 탭 직행 링크(`?tab=tutor|vision`), 쌍둥이 문제 접이식 웹 연습장 및 실제 경과 시간 측정(`solvedSeconds`) 연동
- **토스페이먼츠 결제 · PRO 멤버십 · AI 일일 무료 쿼터 & 공식 챌린지 크레딧 보상 (`domain/payment`, `PricingView.vue`, `UpgradeModal.vue`, `stores/membership.js`)**:
  - 기존 `member` 테이블을 건드리지 않고 독립 테이블(`member_membership`, `payment_order`, `005_payment.sql`)로 분리 구현
  - 학생 맞춤 5종 상품(PRO 7일/30일/90일 패스 · 영구 크레딧 15/55회팩), 서버 금액 위변조 검증(`FAILED` 커밋 보존) + `SELECT ... FOR UPDATE` 락 + `Idempotency-Key` 승인(`504` 응답 미수신 시 결과 재확인 UI), 동적 `window.location.origin` 콜백으로 로컬·터널·배포 호환
  - 매일 한국시간(KST) 00시 무료 AI 5회 자동 리셋, `FOR UPDATE` 행 잠금 선차감·실패 환불, 초과 시 `402 AI_QUOTA_EXCEEDED` 업그레이드 모달(서버 가격 동적 조회) 팝업, 헤더/대시보드 `PRO` 배지 및 `Re:Solve PRO` 스페셜 성취 뱃지 연동
  - `ChallengeAiCreditRewardPolicy(@Primary)`로 **공식 챌린지 한정 `GOLD(+1)` · `완주(+2)` 영구 AI 크레딧 자동 적립** 및 축하 토스트 연동
- **개념 트레일 연계 수학 사고력 아케이드 5종 (`views/arcade/ArcadeView.vue`, `components/arcade/*`)**:
  - 5대 영역과 1:1 매핑된 인터랙티브 게임(수식 워들 · 함수 그래프 저격수 · 도형 변환 랩 4종 도형/`y=x` 대칭/Par 난이도 상승 · 통계 밸런스 · 60초 수리 콤보 스프린트 대학수학 32 OX 비복원 덱+5종 동적 계산·연타 방지), 트레일 상세 ↔ 아케이드 양방향 직결 및 대시보드 뱃지 3종 연동
- **커뮤니티 수식 툴바 · 이미지 첨부 · 좋아요 & 챌린지 UX 고도화 (`MathToolbar.vue`, `ImageAttachButton.vue`, `LikeButton.vue`, `ChallengeBanner.vue`)**:
  - 글쓰기 좌우 분할 실시간 KaTeX·이미지 미리보기, `![사진 N]` 축약 토큰·하단 썸네일·EXIF 보정 업로드(`009_community_image.sql`), 게시글 좋아요·인기순 정렬·좋아요한 글(`008_board_like.sql`), 챌린지 5종·등급 사다리·추천 템플릿 칩·바로 학습 CTA·완주 인증글 공유 구현

---

## 🛠️ 7. 서비스 기능 명세 (필수 스펙 + Re:Solve 차별화 AI 기능)

SSAFY 관통 프로젝트 기준 기획서의 요구사항(F1301~F1317)을 수학 도메인으로 1:1 치환하고, 지식 그래프·Vision AI 특화 기능 및 통합 관리자 콘솔(`F1318~F1336`)을 결합했습니다.

### ✅ [Part A] 필수 및 추가 기능 (Spring Boot + Vue 3)

| 기능 ID         | 기존 기획서 명세              | Re:Solve 구현 내용                                                                                                                                                                                                            | 주요 테이블                                                                                   |
| :-------------- | :---------------------------- | :---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | :-------------------------------------------------------------------------------------------- |
| **F1301~F1304** | 식단 기록 CRUD                | **일일 학습 세션 & 오답 클리닉 CRUD**<br>• 대시보드 내 `내 학습 일지` 탭(`StudyLogPanel`) CRUD(풀이 포함 일지 날짜 잠금), 자동 채점(LaTeX 정규화·동의어 허용), 3분 진단/일반 학습 세션 자동 분리, 오답 원인 태깅/메모, 쌍둥이 극복 졸업 인증 | `study_log`,<br>`study_log_detail`,<br>`math_problems`                                        |
| **F1305**       | 영양성분 분석 및 시각화       | **입체 학습 대시보드 (4탭)**<br>• 최근 16주 학습 잔디, **45종** 성취·영역·챌린지·아케이드·PRO 뱃지 & 학습자 등급, 영역별 밸런스(정답률 vs Vision 부분점수 진단 태그), 취약 개념 TOP 5 뿌리 역추적, 최근 7일 학습 추이         | `study_log_detail`,<br>`math_problems`,<br>`ai_coaching_log`                                  |
| **F1306~F1310** | 회원 CRUD & 로그인/로그아웃   | **회원 관리 & JWT/소셜 인증**<br>• 이메일/아이디 로그인, 이메일 인증번호, 비밀번호 찾기, Google OAuth, 탈퇴 시 비밀번호 확인 & 계정 복구, 마이페이지 3탭, 회원 검색, 학교급(중/고/대학), 학년, 일일 목표 문항 수 관리         | `member`,<br>`email_verification`                                                             |
| **F1311**       | 팔로우/팔로잉                 | **학습 메이트 팔로우**<br>• 팔로우 추가/취소, 맞팔로우 배지, 공개 프로필, 팔로잉 피드, 팔로잉/팔로워 목록 검색·삭제, 댓글 즉시 팔로우                                                                                         | `member_follow`                                                                               |
| **F1312~F1313** | 챌린지 정보관리 & 사용자 참여 | **학습 습관 챌린지 (5종·등급·연속)**<br>• 5종 목표 유형(`STREAK_SOLVE` 포함), 추천 템플릿, 진행 원장 중복 방지, 브론즈~마스터 등급 사다리, 바로 학습 CTA, 완주 인증글 공유, **공식 챌린지 AI 크레딧 자동 보상**               | `challenge`,<br>`challenge_participant`,<br>`challenge_progress_log`,<br>`challenge_tier_log` |
| **F1314~F1315** | 커뮤니티 게시판 및 댓글 CRUD  | **수학 질문방 & 풀이 공유 커뮤니티**<br>• 문제 ID(`problem_id`) 태그, 좋아요/인기순 정렬/좋아요한 글, 팔로잉 피드, **LaTeX 수식 툴바·분할 실시간 미리보기**, **글·댓글 이미지 첨부 및 자동 정리 배치**, 신고·금칙어 차단·관리자 연동 | `board`, `board_like`,<br>`comment`, `community_image`,<br>`report`, `banned_word`            |

### 🚀 [Part B] Re:Solve 핵심 차별화 & AI 심화 기능 (F1316~F1317)

1. **⚡ 3분 빠른 개념 진단 (5문항 일괄 채점 & 이력 다시 보기)**
   - 회원 학교급 기준으로 영역별 5문항을 추출해 일괄 채점하고, 영역별 정답률과 최취약 영역을 진단해 맞춤형 개념 트레일로 즉시 연결하며 과거 진단 리포트 재열람을 지원합니다.
2. **🗺️ 코드트리식 단계별 개념 트레일 · 개념 영상 & 수학 사고력 아케이드 5종**
   - 영역별 수학 개념을 학년·학기순 로드맵(`stepOrder`)으로 제공하고, 개념 노드별 숙련도(`UNTRIED`/`WEAK`/`MASTERED`), 칸아카데미·유튜브 핵심 개념 영상, 직계 선수/후속 개념 이동, 난이도(`하→중→상`)순 연습 문제 및 트레일 1:1 연계 수학 아케이드 5종(수식 워들·그래프 저격수·도형 변환 랩·통계 밸런스·60초 스프린트)을 지원합니다.
3. **🌲 인터랙티브 지식 그래프 & 선수 개념 역추적 AI 튜터 (RAG · `gpt-5.4-mini`)**
   - 틀린 문제의 `concept_id`에서 `math_concept_edges`를 `from_concept_id → to_concept_id` 방향으로 역추적해 인터랙티브 방향 그래프로 시각화하고, 3중 폴백 기반의 독립 검산 LaTeX 단계별 해설을 생성·저장합니다.
4. **✍️ 웹 손글씨·수식 연습장 & 공책 사진 Vision 채점 (`gemini-3.5-flash`)**
   - 화면 내 **웹 손글씨·수식 입력 연습장**(격자 제거 순백 PNG 직결) 또는 스마트폰 카메라 촬영·앨범 업로드(최대 25MB → Canvas 자동 회전·리사이즈·압축) 후 멀티모달 Vision AI로 정밀 OCR·줄 단위 독립 검산·부분점수(0~100)·최초 오류 단계를 첨삭합니다.
5. **🎯 오답 클리닉 — 쌍둥이 극복 졸업 인증 & 나만의 오답 시험지 PDF**
   - **징검다리 & 쌍둥이 졸업 인증**: 원문제 보기 내 오답·정답 하이라이트, AI 튜터·손글씨 탭 직행, 선수 개념 징검다리 워밍업, 쌍둥이 문제 접이식 웹 연습장 및 실제 풀이 시간 측정으로 동일 `concept_id` 쌍둥이 문제를 해결하면 원 오답 항목이 자동으로 `극복 완료` 처리됩니다.
   - **맞춤 오답 시험지 인쇄/PDF**: 선택한 오답 문항을 1·2단 A4 시험지와 뒷장 빠른 정답표·모범 해설지로 조판해 PDF로 저장할 수 있습니다.
6. **📊 입체 학습 대시보드 & AI 주간 메타인지 학습 리포트**
   - 최근 16주 학습 잔디, **45종** 성취·영역·챌린지·아케이드·PRO 뱃지, 영역별 정답률 vs Vision 부분점수 밸런스를 한눈에 제공하고, 최근 N일(기본 7일) 풀이 통계와 반복 오답·뿌리 선수 개념을 분석해 주간 메타인지 리포트와 다음 주 3-Step 실천 루틴을 처방·아카이빙합니다.
7. **💳 토스페이먼츠 학생 맞춤 멤버십(PRO) & AI 크레딧 쿼터 시스템**
   - 핵심 학습 루프(문제은행·진단·트레일·아케이드·지식 그래프·오답 시험지 PDF)는 평생 무료 개방하고, API 원가가 발생하는 AI 3종에 `FOR UPDATE` 선차감·실패 환불 + 매일 KST 무료 5회 + 영구 크레딧(공식 챌린지 보상 연동) + 기간제 PRO 무제한 패스를 연동해 실서비스 수준의 BM과 결제·영수증·환불 흐름을 구현했습니다.