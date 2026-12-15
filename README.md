# Re:Solve : 개념 역추적·AI 첨삭 수학 성장 플랫폼

> **틀린 문제의 뿌리 개념까지 찾아 실력으로 완성하는 지식 그래프·Vision AI 기반 수학 성장 플랫폼**  
> SSAFY 1학기 관통 프로젝트

---

## 📌 프로젝트 소개

**Re:Solve**는 단순히 틀린 문제만 모아두는 기존 오답노트의 한계를 넘어, **3분 진단 → 단계별 개념 트레일 → 인터랙티브 지식 그래프 역추적 & 개념 영상 학습 → 웹 손글씨 연습장 · 공책 사진 Vision 과정 첨삭 → 쌍둥이 극복 졸업 인증 → 나만의 오답 시험지 PDF → 입체 대시보드(16주 학습 잔디 · 42종 성취 뱃지) → 토스페이먼츠 PRO 멤버십 & AI 크레딧**까지 하나의 성장 루프로 연결하는 풀스택 AI 수학 학습 플랫폼입니다.

### 핵심 차별화 4단계 성장 루프

1. **3분 빠른 개념 진단**: 학교급(중·고·대학)별 핵심 5문항으로 현재 실력과 최취약 영역을 진단하고 맞춤형 개념 트레일로 즉시 안내합니다.
2. **단계별 개념 트레일 & 개념 영상 학습**: 수학 영역별 개념을 학년·학기순 로드맵으로 정렬하고, 개인 숙련도(`UNTRIED` / `WEAK` / `MASTERED`), 칸아카데미·유튜브 핵심 개념 영상, 난이도(`하 → 중 → 상`)순 연습 문제를 제공합니다.
3. **인터랙티브 지식 그래프 & AI RAG 튜터**: MySQL `WITH RECURSIVE`로 1,631개 개념·3,446개 선수 연결 지식 그래프를 깊이 3단계까지 역추적해 방향 그래프로 시각화하고, 교육과정 컨텍스트 기반의 단계별 LaTeX 해설을 제공합니다.
4. **웹 손글씨 연습장 · Vision 과정 채점, 쌍둥이 극복 인증 & 오답 시험지 PDF**: 화면의 **웹 손글씨·수식 입력 연습장**(마우스·터치·펜 필기 + 수학 기호 키패드, 전송 시 격자 제거 순백 고해상도 PNG 자동 변환) 또는 공책 풀이 사진 업로드(스마트폰 카메라 촬영 시 자동 회전·리사이즈)로 Vision AI가 수식을 OCR로 읽고 줄 단위 검산·부분점수(0~100)·오류 단계를 첨삭합니다. 동일 개념 쌍둥이 문제를 해결하면 자동 **극복 완료** 처리되며, 미극복 오답은 A4 시험지 PDF로 인쇄·소장할 수 있습니다.

---

## ✨ 주요 기능

| 영역                | 주요 기능                                                                                                                                                                                                                                                                                                                                                    |
| :------------------ | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **진단 · 트레일**   | 3분 빠른 개념 진단(5문항 일괄 채점·진단 이력 다시 보기), 영역별 단계별 개념 트레일 로드맵, 개념 노드별 직계 선수/후속 개념 탐색, 칸아카데미·유튜브 개념 영상                                                                                                                                                                                                 |
| **문제은행 · 풀이** | 중·고·대학 1,951문항 필터·검색, LaTeX 수식·HTML 표 안전 렌더링(`KaTeX` + `DOMPurify`), 자동 채점 정규화, 풀이 시간 측정, 쌍둥이·징검다리 문제 추천, **웹 손글씨·수식 입력 연습장**                                                                                                                                                                           |
| **지식 그래프**     | 뿌리 개념 → 핵심 개념 방향 인터랙티브 지식 그래프(드래그 패닝·확대/축소·구멍 개념 펄스 및 경로 강조·리스트 전환), 노드 클릭 시 설명·개념 영상 즉시 연동                                                                                                                                                                                                      |
| **오답 클리닉**     | 오답 자동 등록, 원문제 보기 내 오답·정답 하이라이트, 원인 태깅(`개념부족`/`계산실수`/`문제오독`/`시간부족`)·회고 메모, AI 튜터·손글씨 탭 직행, 쌍둥이 문제 접이식 웹 연습장 및 극복 졸업 인증, **나만의 오답 시험지 인쇄/PDF**(1·2단·뒷장 해설지)                                                                                                            |
| **AI 심화 코칭**    | 선수 개념 역추적 RAG 튜터(`gpt-5-mini`), 웹 연습장·공책 사진 손글씨 Vision OCR·줄 단위 검산·부분점수 채점(`gemini-3.5-flash`), AI 주간 메타인지 학습 리포트 (일일 무료 5회 KST 리셋 + 크레딧/PRO 무제한)                                                                                                                                                     |
| **입체 대시보드**   | **4개 세부 탭(`학습 요약 · 성취 뱃지 · AI 주간 리포트 · 내 학습 일지`)**, 누적/일일 목표 달성률, **최근 16주 학습 잔디(최장 스트릭 보존)**, **42종 성취·영역 마스터 뱃지(브론즈~마스터 승급 · `Re:Solve PRO` 스페셜 뱃지 · 학습 챌린지 완주 뱃지 & 학습자 칭호 Lv.1~6)**, 영역별 밸런스(정답률 vs Vision 점수 진단 태그), 취약 개념 TOP 5 뿌리 역추적, 최근 7일 추이, 학습 일지 CRUD |
| **결제 · 멤버십**   | **토스페이먼츠 SDK v2 연동**(학생 맞춤 PRO 7일/30일/90일 패스 & 영구 AI 크레딧 15/55회팩), 서버 금액 위변조 검증·`Idempotency-Key`·`FOR UPDATE` 락 승인, 헤더/대시보드 `PRO` 배지, 무료 5회 소진 시 업그레이드 모달(`402`), 결제 내역·영수증·결제 취소(혜택 회수)                                                                                            |
| **소셜 · 운영 UX**  | 이메일/아이디 로그인·이메일 인증·Google OAuth·탈퇴 계정 복구, 학습 메이트 팔로우(공개 프로필·팔로잉 피드·팔로워 관리), 수학 질문방 커뮤니티, 학습 습관 챌린지, 관리자 기능(회원 정지·게시글/댓글 숨김), **카카오톡 채널 1:1 상담**                                                                                                                           |

---

## 🏗️ 시스템 아키텍처 및 기술 스택

```text
[Vue 3 Frontend :5173]  ──(Axios + JWT)──▶  [Spring Boot Backend :8080]  ──(RestClient)──▶  [FastAPI AI Server :8000]
   (Mobile-First UI                             │             │                                (gpt-5-mini / gemini-3.5-flash)
    + Toss SDK v2)                              │             └──────────▶ [Toss Payments API]
                                                └──────────────▶ [MySQL 8.4 :3306] ◀─────────────┘
                                                                 (resolve_db · 15+ Tables)
```

| 계층              | 기술 스택                                                                                                                                           |
| :---------------- | :-------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Frontend**      | Vue 3 (Composition API), Vite, Pinia, Vue Router, Axios, KaTeX, DOMPurify, HTML5 Canvas (Pointer Events), Toss Payments SDK v2, YouTube Data API v3 |
| **Backend**       | Java 17+, Spring Boot, Gradle, MyBatis, Spring Security / JWT, Google OAuth, JavaMailSender, RestClient (FastAPI · Toss Payments), Swagger          |
| **AI Server**     | Python 3.11+, FastAPI (`v0.2.2`), Uvicorn, AsyncOpenAI / httpx (SSAFY GMS `gpt-5-mini` · `gemini-3.5-flash`)                                        |
| **Database**      | MySQL 8.4 (InnoDB, `utf8mb4`), Recursive CTE (`WITH RECURSIVE`), PyMySQL                                                                            |
| **Data Pipeline** | Python (pandas, scikit-learn TF-IDF), SQL 5차 정제(`v2.3`), AI Hub / KMMLU / Orca-Math / MMMLU                                                      |

---

## 📂 레포지토리 구조

```text
resolve/
 ├── ai-server/                 # Python FastAPI AI 서버 (v0.2.2 · RAG 튜터 · Vision 채점 · 주간 리포트)
 ├── backend/                   # Spring Boot + MyBatis REST API 서버 (Gradle)
 ├── frontend/                  # Vue 3 Mobile-First 프론트엔드 웹 애플리케이션
 ├── data_pipeline/
 │    ├── build_math_dataset.ipynb      # 원클릭 통합 전처리 노트북 (1~2차 수집·정제·TF-IDF 재매핑)
 │    ├── jsontocsv1.ipynb              # 초기 1차 전처리 실험 이력 보존본
 │    ├── fix_data_bugs.py              # 2차 전수 무결성 보정 스크립트
 │    ├── load_csv_to_mysql.py          # MySQL 8.4 3NF 기준 CSV 일괄 적재 스크립트
 │    ├── sql/
 │    │    └── clean_math_problems.sql  # 3~5차 SQL 일괄 정제 스크립트 (v2.3 멱등 실행, 최종 1,951문항)
 │    └── output_csv/                   # 정제 마스터 CSV 3종 (개념 1,631 · 엣지 3,446 · 문제 1,976)
 └── docs/
      ├── data_pipeline_guide.md        # 데이터 파이프라인 · 정제 히스토리 & 아키텍처 가이드 (v2.3)
      ├── db_design_guide.md            # ERD, 테이블 명세, 로컬 DB 세팅 가이드 (v2.3)
      ├── api_spec.md                   # 전체 REST API 명세서 (v1.5)
      ├── migrations/                   # 운영 DB 점진 반영 SQL (004_admin.sql, 005_payment.sql 등)
      └── schema.sql                    # MySQL 8.4 DDL (기본 13개 테이블)
```

---

## 👥 팀원 및 역할 분담

| 팀원       | 담당 영역                                                                                                                                                                                                                                                                                                                              |
| :--------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **최경환** | 데이터 수집·5차 정제 파이프라인 & 지식 그래프 구축 · DB 설계 · FastAPI AI 서버(RAG 튜터/Vision 채점/주간 리포트) · 문제은행/3분 진단/개념 트레일/학습 기록/웹 손글씨·수식 연습장/오답 클리닉(시험지 PDF)/인터랙티브 지식 그래프 & 개념 영상/입체 대시보드(학습 잔디·42종 뱃지)/토스페이먼츠 결제·PRO 멤버십·AI 쿼터/카카오톡 상담 연동 |
| **김영효** | 회원·JWT 인증(아이디/이메일 인증/Google 소셜 로그인/탈퇴 계정 복구)·팔로우(공개 프로필·팔로잉 피드) · 수학 질문방 커뮤니티(게시글/댓글) · 학습 습관 챌린지 · 관리자 기능(회원 정지·게시글/댓글 숨김) Backend & Frontend · 공통 인프라(`http.js`, `MathContent`, `AppPagination`, 레이아웃)                                             |

---

## 🚀 로컬 실행 가이드

### 1. 데이터베이스 구축 (MySQL 8.4)

1. MySQL Workbench에서 `docs/schema.sql` 전체 실행 (`resolve_db` 및 기본 테이블 생성)
2. 마스터 CSV 3종 일괄 적재:
   ```bash
   pip install pandas pymysql cryptography
   cd data_pipeline
   python load_csv_to_mysql.py
   ```
3. SQL 일괄 정제 및 추가 마이그레이션 실행:
   - MySQL Workbench에서 `data_pipeline/sql/clean_math_problems.sql` 전체 실행 _(최종 검증 `v2.3`: `math_concepts` 1,631건 / `math_concept_edges` 3,446건 / `math_problems` 1,951건)_
   - MySQL Workbench에서 `docs/migrations/005_payment.sql` 전체 실행 (결제·멤버십 테이블 2개 생성; 기존 DB 업데이트 시 `004_admin.sql`도 함께 실행)

### 2. AI 서버 실행 (FastAPI · `http://localhost:8000`)

`ai-server/.env`에 DB 접속 정보 및 `GMS_API_KEY`(또는 `GEMINI_API_KEY`)를 설정한 뒤 실행합니다.

```bash
cd ai-server
pip install -r requirements.txt
python -m uvicorn app.main:app --reload --port 8000
```

- Swagger UI: `http://localhost:8000/docs`

### 3. 백엔드 실행 (Spring Boot · `http://localhost:8080`)

`backend/src/main/resources/application-secret.yml`(Git 제외)에 MySQL 계정, JWT 시크릿, Google Client ID, SMTP 메일 설정, 토스페이먼츠 시크릿 키(`app.toss.secret-key`) 등을 입력한 뒤 실행합니다.

```bash
cd backend
./gradlew bootRun
```

- Swagger UI: `http://localhost:8080/swagger-ui.html`

### 4. 프론트엔드 실행 (Vue 3 · `http://localhost:5173`)

`frontend/.env.development`의 기본 설정(`VITE_KAKAO_CHANNEL_ID`, `VITE_TOSS_CLIENT_KEY` 등)을 확인하고, 개념 영상 인앱 자동 재생을 사용하려면 `frontend/.env.local`(Git 제외)에 `VITE_YOUTUBE_API_KEY`를 추가한 뒤 실행합니다.

```bash
cd frontend
npm install
npm run dev
```

---

## 💭 프로젝트 회고 및 느낀점

### 최경환

1. **"AI 성능보다 데이터 품질이 서비스의 신뢰도를 결정한다"**  
   처음에는 4개 이기종 데이터셋(AI Hub·KMMLU·Orca-Math·MMMLU)을 합쳐 2,010문항을 적재하면 끝날 줄 알았습니다. 하지만 실제 화면과 AI 튜터로 검수해 보니 수열의 `a22`가 제22항($a_{22}$)인지 제곱($a_2^2$)인지, `A(1. 0, -1)`이 소수인지 3차원 좌표 오타인지, 생성 부분군 `<p>`와 부등호 `x<b$`가 HTML 태그로 먹혀 문장이 증발하는 문제 등 수학 도메인 특유의 예외가 끊임없이 나왔습니다. 무작정 일괄 치환하는 대신 **`SELECT` 전수 탐지 → 직접 수학적 검산 → 멱등 SQL 보정(`v2.0 → v2.3`) → 0건 회귀 검증** 사이클을 반복하면서, 데이터 엔지니어링의 핵심은 화려한 스크립트가 아니라 예외를 끝까지 파고드는 검증 집요함이라는 것을 체감했습니다.

2. **"환각은 프롬프트 문장 몇 줄이 아니라 아키텍처와 가드레일로 줄여야 한다"**  
   초기 경량 모델이 순열 곱셈을 오계산하고 정답에 억지로 끼워 맞추거나, 손글씨 첨자를 잘못 읽는 현상을 겪으며 AI 기능의 완성도를 다시 고민하게 되었습니다. MySQL `WITH RECURSIVE`로 정확한 교육과정 선수 개념 트리를 추출해 RAG 컨텍스트로 주입하고, 텍스트 추론(`gpt-5-mini`)과 손글씨 Vision(`gemini-3.5-flash`)의 역할을 분리한 뒤 '독립 검산 우선·결손 문항 정직 안내·JSON/LaTeX 복구 파서'를 붙여 나가며 실서비스 수준의 AI 파이프라인 설계 감각을 익혔습니다.

3. **"개발자 편의가 아니라 실제 학생의 학습 동선 끝까지 고민하는 UX와 비즈니스 모델"**  
   문제를 푸는 순간에만 머물지 않고, 웹 연습장에 직접 풀이를 쓰거나 모바일에서 공책 풀이를 바로 찍어 올려 Vision 첨삭을 받는 경험, 빨간불이 뜬 구멍 개념을 그래프에서 눌러 칸아카데미·유튜브 강의(쇼츠 자동 차단 및 키워드 스코어링 적용)로 바로 보충하는 흐름, 미극복 오답을 A4 시험지 PDF로 출력해 다시 풀어보고 16주 학습 잔디와 38종 성취 뱃지로 성장을 확인하는 경험까지 연결했습니다. 여기에 LLM/Vision API 원가를 방어하면서도 학생이 부담 없이 쓸 수 있도록 일일 무료 5회 + 토스페이먼츠 기간제 PRO 패스/영구 크레딧 결제(금액 위변조 검증·멱등 승인·취소 회수)까지 완성하며 비로소 '기능 모음'이 아니라 '하나의 서비스'를 설계하는 시야를 얻었습니다.

4. **"문서 동기화와 명확한 계약이 2인 풀스택 협업의 속도를 만든다"**  
   Spring Boot, Vue 3, FastAPI, MySQL 4개 영역을 2명이 나눠 개발하면서도 충돌을 최소화할 수 있었던 이유는 `api_spec.md`, `db_design_guide.md`, `clean_math_problems.sql`, 독립 마이그레이션 SQL(`004_admin.sql`, `005_payment.sql`)을 변경 시점마다 최신 상태로 유지했기 때문입니다. 앞으로 어떤 팀 프로젝트나 실제 서비스를 만들더라도, 코드만큼이나 재현 가능한 데이터 파이프라인과 살아있는 문서를 남기는 개발자가 되고 싶습니다.

### 김영효

> _(작성 예정)_

---

## 📚 상세 문서

- [데이터 파이프라인 · 정제 히스토리 & 아키텍처 가이드 (`docs/data_pipeline_guide.md`)](docs/data_pipeline_guide.md)
- [DB 설계 명세서 & 로컬 세팅 가이드 (`docs/db_design_guide.md`)](docs/db_design_guide.md)
- [전체 REST API 명세서 (`docs/api_spec.md`)](docs/api_spec.md)
- [MySQL 8.4 DDL (`docs/schema.sql`)](docs/schema.sql)
