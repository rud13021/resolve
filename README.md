# Re:Solve : 개념 역추적·AI 첨삭 수학 성장 플랫폼

> **틀린 문제의 뿌리 개념까지 찾아 실력으로 완성하는 지식 그래프·Vision AI 기반 수학 성장 플랫폼**  
> SSAFY 1학기 관통 프로젝트

---

## 📌 프로젝트 소개

**Re:Solve**는 단순히 틀린 문제만 모아두는 기존 오답노트의 한계를 넘어, **3분 진단 → 단계별 개념 트레일 → 지식 그래프 선수 개념 역추적 → 손글씨 Vision 과정 첨삭 → 쌍둥이 극복 졸업 인증**까지 하나의 성장 루프로 연결하는 풀스택 AI 수학 학습 플랫폼입니다.

### 핵심 차별화 4단계 성장 루프

1. **3분 빠른 개념 진단**: 학교급(중·고·대학)별 핵심 5문항으로 현재 실력과 최취약 영역을 진단하고 맞춤형 개념 트레일을 추천합니다.
2. **코드트리식 단계별 개념 트레일**: 수학 영역별 개념을 학년·학기순 로드맵으로 정렬하고, 개인 숙련도(`UNTRIED` / `WEAK` / `MASTERED`)와 난이도(`하 → 중 → 상`)순 연습 문제를 제공합니다.
3. **선수 개념 역추적 & AI RAG 튜터**: MySQL `WITH RECURSIVE`로 1,631개 개념·3,446개 선수 연결 지식 그래프를 깊이 3단계까지 역추적해 구멍 지도를 시각화하고, 환각 없는 단계별 LaTeX 해설을 제공합니다.
4. **손글씨 Vision 과정 채점 & 쌍둥이 극복 인증**: 공책에 푼 풀이 사진을 업로드하면 Vision AI가 수식을 OCR로 읽고 줄 단위 검산·부분점수(0~100)·오류 단계를 첨삭합니다. 이후 동일 개념 쌍둥이 문제를 맞히면 오답이 자동으로 **극복 완료** 처리됩니다.

---

## ✨ 주요 기능

| 영역                | 주요 기능                                                                                                                                  |
| :------------------ | :----------------------------------------------------------------------------------------------------------------------------------------- |
| **진단 · 트레일**   | 3분 빠른 개념 진단(5문항 일괄 채점·최취약 영역 도출), 영역별 단계별 개념 트레일 로드맵, 개념 노드별 직계 선수/후속 개념 탐색               |
| **문제은행 · 풀이** | 중·고·대학 1,956문항 필터·검색, LaTeX 수식·HTML 표 안전 렌더링, 자동 채점, 풀이 시간 측정, 쌍둥이·징검다리 문제 추천                       |
| **오답 클리닉**     | 오답 자동 등록, 오답 원인 태깅(`개념부족`/`계산실수`/`문제오독`/`시간부족`)·회고 메모, 선수 개념 구멍 지도, 쌍둥이 문제 극복 졸업 인증     |
| **AI 심화 코칭**    | 선수 개념 역추적 RAG 튜터, 손글씨 풀이 노트 Vision OCR·부분점수 채점, 최근 7일 통계 기반 AI 주간 메타인지 학습 리포트                      |
| **입체 대시보드**   | 누적/일일 목표 달성률, 연속 학습일(Streak), 영역별 밸런스(정답률 vs Vision 부분점수 진단 태그), 취약 개념 TOP 5 뿌리 역추적, 최근 7일 추이 |
| **소셜 · 커뮤니티** | JWT 회원 인증·프로필·학습 메이트 팔로우, 문제 태그 수학 질문방/풀이 공유 게시판·댓글, 학습 습관 챌린지(문제 풀이 시 달성률 자동 반영)      |

---

## 🏗️ 시스템 아키텍처 및 기술 스택

```text
[Vue 3 Frontend :5173]  ──(Axios + JWT)──▶  [Spring Boot Backend :8080]  ──(RestClient)──▶  [FastAPI AI Server :8000]
                                                       │                                                │
                                                       └──────────────▶ [MySQL 8.4 :3306] ◀─────────────┘
                                                                        (resolve_db · 13 Tables)
```

| 계층              | 기술 스택                                                                                   |
| :---------------- | :------------------------------------------------------------------------------------------ |
| **Frontend**      | Vue 3 (Composition API), Vite, Pinia, Vue Router, Axios, KaTeX, DOMPurify                   |
| **Backend**       | Java 17+, Spring Boot, MyBatis, Spring Security / JWT, RestClient, Swagger (OpenAPI 3)      |
| **AI Server**     | Python 3.11+, FastAPI, Uvicorn, AsyncOpenAI (SSAFY GMS 1순위 / Gemini API 폴백), PyMySQL    |
| **Database**      | MySQL 8.4 (InnoDB, `utf8mb4`), Recursive CTE (`WITH RECURSIVE`)                             |
| **Data Pipeline** | Python (pandas, scikit-learn TF-IDF), AI Hub 수학 지식체계·문제 / KMMLU / Orca-Math / MMMLU |

---

## 📂 레포지토리 구조

```text
resolve/
 ├── ai-server/                 # Python FastAPI AI 서버 (RAG 튜터 · Vision 채점 · 주간 리포트)
 ├── backend/                   # Spring Boot + MyBatis REST API 서버
 ├── frontend/                  # Vue 3 프론트엔드 웹 애플리케이션
 ├── data_pipeline/
 │    ├── jsontocsv1.ipynb      # 1차 전처리 파이프라인
 │    ├── fix_data_bugs.py      # 2차 전수 무결성 보정 및 도메인 재매핑
 │    ├── load_csv_to_mysql.py  # MySQL 8.4 CSV 일괄 적재 스크립트
 │    ├── sql/
 │    │    └── clean_math_problems.sql   # 3차 SQL 정제 스크립트 (v2.1, 최종 1,956문항)
 │    └── output_csv/           # 정제 마스터 CSV 3종 (개념 1,631 · 엣지 3,446 · 문제 1,976)
 └── docs/
      ├── data_pipeline_guide.md  # 데이터 파이프라인 & 기능 기획 공유서
      ├── db_design_guide.md      # ERD, 테이블 명세, 로컬 DB 세팅 가이드
      ├── api_spec.md             # 전체 REST API 명세서 (v1.4)
      └── schema.sql              # MySQL 8.4 DDL (13개 테이블)
```

---

## 👥 팀원 및 역할 분담

| 팀원       | 담당 영역                                                                                                                                                                                           |
| :--------- | :-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **최경환** | 데이터 전처리 파이프라인 & 지식 그래프 구축 · DB 설계 · FastAPI AI 서버(RAG 튜터/Vision 채점/주간 리포트) · 문제은행/3분 진단/개념 트레일/학습 기록/오답 클리닉/대시보드/AI 연동 Backend & Frontend |
| **김영효** | 회원·JWT 인증·팔로우 · 수학 질문방 커뮤니티(게시글/댓글) · 학습 습관 챌린지 Backend & Frontend · 공통 인프라(`http.js`, `MathContent`, `AppPagination`, 레이아웃)                                   |

---

## 🚀 로컬 실행 가이드

### 1. 데이터베이스 구축 (MySQL 8.4)

1. MySQL Workbench에서 `docs/schema.sql` 전체 실행 (`resolve_db` 및 13개 테이블 생성)
2. 마스터 CSV 3종 적재:
   ```bash
   pip install pandas pymysql cryptography
   cd data_pipeline
   python load_csv_to_mysql.py
   ```
3. 3차 SQL 정제 스크립트 실행: MySQL Workbench에서 `data_pipeline/sql/clean_math_problems.sql` 전체 실행  
   _(최종 검증: `math_concepts` 1,631건 / `math_concept_edges` 3,446건 / `math_problems` 1,956건)_

### 2. AI 서버 실행 (FastAPI · `http://localhost:8000`)

`ai-server/.env`에 DB 접속 정보 및 `GMS_API_KEY`(또는 `GEMINI_API_KEY`)를 설정한 뒤 실행합니다.

```bash
cd ai-server
pip install -r requirements.txt
uvicorn app.main:app --reload --port 8000
```

- Swagger UI: `http://localhost:8000/docs`

### 3. 백엔드 실행 (Spring Boot · `http://localhost:8080`)

`backend/src/main/resources/application.yml`(또는 로컬 프로파일)에 MySQL 계정·JWT 시크릿·AI 서버 URL(`http://localhost:8000`)을 설정한 뒤 실행합니다.

```bash
cd backend
./mvnw spring-boot:run
```

- Swagger UI: `http://localhost:8080/swagger-ui.html`

### 4. 프론트엔드 실행 (Vue 3 · `http://localhost:5173`)

`frontend/.env`에 `VITE_API_BASE_URL=http://localhost:8080`을 확인한 뒤 실행합니다.

```bash
cd frontend
npm install
npm run dev
```

---

## 📚 상세 문서

- [데이터 파이프라인 & 기능 기획 공유서 (`docs/data_pipeline_guide.md`)](docs/data_pipeline_guide.md)
- [DB 설계 명세서 & 로컬 세팅 가이드 (`docs/db_design_guide.md`)](docs/db_design_guide.md)
- [전체 REST API 명세서 (`docs/api_spec.md`)](docs/api_spec.md)
- [MySQL 8.4 DDL (`docs/schema.sql`)](docs/schema.sql)
