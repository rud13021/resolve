# 📚 [SSAFY 관통 프로젝트] Re:Solve 데이터 파이프라인 & 기능 기획 공유서

안녕하세요! 우리 팀의 AI 기반 수학 오답 진단 및 선수 개념 역추적 학습 플랫폼 **Re:Solve**의 데이터 전처리 파이프라인, 최종 데이터셋 스펙, 그리고 서비스 기능 기획안을 정리한 문서입니다.

조원분의 제안이었던 **`problem` ↔ `concept_id` 외래키(FK) 매핑**까지 모두 반영하여 데이터 구축을 완료했으며, 이 문서를 기준으로 DB 설계(`schema.sql`) 및 백엔드·프론트엔드·AI 서버 개발을 진행합니다.

---

## 📂 1. 프로젝트 레포지토리 구조 (`resolve/`)

무거운 AI Hub 원본 JSON 파일은 Git에서 제외하고, 아래 **최종 CSV 3종**만 `data_pipeline/output_csv/`에 포함하여 공유합니다.

```text
📁 resolve/                                  <-- GitLab 저장소 루트
 ├── 📄 .gitignore
 ├── 📄 README.md
 ├── 📁 data_pipeline/
 │    ├── 📄 jsontocsv1.ipynb                (전처리 전체 파이프라인 기록용)
 │    └── 📁 output_csv/
 │         ├── 📄 math_concepts.csv          (초·중·고 수학 개념 사전 - 1,631건)
 │         ├── 📄 math_concept_edges.csv     (선수 ↔ 후속 개념 연결 트리 - 3,446건)
 │         └── 📄 math_problems_clean_final.csv (통합 문제 은행 - 2,010건, concept_id 매핑 완료)
 ├── 📁 docs/
 │    └── 📄 data_pipeline_guide.md          (현재 문서)
 ├── 📁 backend/                             (Spring Boot + MyBatis)
 ├── 📁 frontend/                            (Vue 3)
 └── 📁 ai-server/                           (Python FastAPI + RAG + Vision)
```

---

## 🔗 2. 최종 데이터셋 스펙 및 테이블 연결 구조

### ① `math_concepts.csv` (1,631건)
* **설명**: 초등학교~고등학교 교육과정 핵심 수학 개념 사전
* **컬럼**: `concept_id` (PK), `name`, `semester`, `description`, `chapter`

### ② `math_concept_edges.csv` (3,446건)
* **설명**: 개념 간 선수(`from`) ↔ 후속(`to`) 지식 체계 연결 그래프
* **컬럼**: `from_concept_id` (FK), `from_name`, `to_concept_id` (FK), `to_name`

### ③ `math_problems_clean_final.csv` (2,010건)
* **설명**: 무결성 정제 및 `concept_id` 매핑이 완료된 중·고·대학 통합 문제 은행
* **문항 분포**:
  * **중학교 (853문항)**: 1~3학년 내신(585) + 방정식/수리추론 응용(268)
  * **고등학교 (956문항)**: 고1 공통수학(96) + 고2~3 수능/심화 대수·미적분·기하·확통(860)
  * **대학교 (201문항)**: 전공기초 미적분/선형대수(101) + 전공심화 현대대수(100)
  * **유형별**: 객관식 1,552문항 (정답 `①`~`⑤` 단일 문자 통일) / 주관식 458문항
* **컬럼**: `problem_code`, `school`, `grade`, `semester`, `category`, `problem_type`, `difficulty`, `achievement_standard`, `question_text`, `choices`, `answer`, `solution`, `concept_id` (FK), `concept_name`

### 🔑 RDB 참조 무결성 구조
* `math_problems.concept_id` (FK) $\rightarrow$ `math_concepts.concept_id` (PK)
* `math_concepts.concept_id` (PK) $\leftrightarrow$ `math_concept_edges.from_concept_id / to_concept_id` (FK)
* **기대 효과**:
  1. **Spring Boot 단독 조회**: AI 서버 호출 없이 SQL `JOIN`만으로 *"틀린 문제의 핵심 개념"*과 *"복습할 선수 개념"*을 즉시 화면에 표시 가능
  2. **RAG 정확도 극대화**: LLM 프롬프트에 매핑된 정확한 개념 설명(`description`)과 선수 개념 트리를 주입해 환각 없는 교육과정 기반 코칭 제공

---

## 🔄 3. 데이터 전처리 파이프라인 5단계 요약

1. **[Step 1] 수학 지식체계 추출**: AI Hub 수학 지식체계 JSON에서 1,631개 개념 노드와 3,446개 선수·후속 연결(Edge) 추출
2. **[Step 2] AI Hub 중·고등 문제 정제 (`S3_`)**: 외부 이미지(히스토그램 등)가 필수인 불량 문항 400여 개 및 VLM 이미지 캡션 노이즈 제거, 순수 텍스트·LaTeX 수식·HTML `<table>`로만 100% 렌더링되는 문항 선별
3. **[Step 3] Hugging Face `KMMLU` & `Orca-Math` 결합**: 고등 심화 객관식(KMMLU)과 중등 서술형 응용 주관식(Orca-Math) 결합 및 단위 지수(`cm3`, `m2` 등) 오추출 방지 정규식 적용
4. **[Step 4] OpenAI `MMMLU` (`KO_KR`) 대학 수학 & 고교 심화 보강**: 대학교 전공 수학(`college_mathematics`, `abstract_algebra`)과 고교 심화(`high_school_mathematics`, `high_school_statistics`) 추가 및 전 객관식 정답 `①`~`⑤` 단일 문자 표준화
5. **[Step 5] 문제별 `concept_id` 자동 매핑**: 원본 지식체계의 성취기준(`achievement`), 단원명, 개념 설명과 문제 텍스트 간 문자 N-gram TF-IDF 코사인 유사도 + 학제 필터링을 적용해 2,010개 전 문항에 최적 `concept_id` 매핑 완료

---

## 🛠️ 4. 서비스 기능 명세 (필수 스펙 + AI 심화 기능)

SSAFY 관통 프로젝트 기준 기획서('냠냠코치')의 필수 요구사항(F1301~F1317)을 수학 도메인으로 1:1 치환하고, 데이터셋 특화 AI 기능을 결합했습니다.

### ✅ [Part A] 필수 및 기본 기능 (Spring Boot + Vue 3)

| 기능 ID | 기존 기획서 명세 | Re:Solve 구현 내용 | 주요 테이블 |
| :--- | :--- | :--- | :--- |
| **회원 관리** | 회원가입 / 로그인 / 내 정보 수정 / 탈퇴 (`MEMBER_ID` 이메일 필수) | • 이메일(`MEMBER_ID`) 기반 JWT 인증<br>• 학교급(중/고/대학), 학년, 목표 수준 관리 | `MEMBER` |
| **F1301~F1304** | 식단 기록 CRUD | **일일 학습 & 오답노트 CRUD**<br>• 문제 풀이 제출, 자동 채점, 오답 메모 작성/수정/삭제 | `study_log`,<br>`study_log_detail`,<br>`math_problems` |
| **F1305** | 영양성분 분석 및 시각화 | **수학 영역별 밸런스 & 취약 개념 차트**<br>• 수와 연산 / 문자와 식 / 함수 / 기하 / 확률과 통계 / 대학수학 정답률 시각화 | `study_log_detail`,<br>`math_problems` |
| **F1306~F1310** | 챌린지 생성/참여/목록/상세/달성률 | **학습 습관 챌린지**<br>• 예: *"기하 오답 하루 3문제 격파"*, *"7일 연속 출석 풀이"* 달성률 추적 | `challenge`,<br>`challenge_participant` |
| **F1311~F1315** | 커뮤니티 게시판 및 댓글 CRUD | **수학 질문방 & 풀이 공유 커뮤니티**<br>• 문제 코드(`problem_code`) 태그 질문글 및 풀이 댓글 공유 | `board`,<br>`comment` |

### 🚀 [Part B] Re:Solve 핵심 AI 심화 기능 (FastAPI + RAG + Vision)

1. **🌲 선수 개념 역추적 AI 튜터 (RAG)**
   * 틀린 문제의 `concept_id`에서 `math_concept_edges`를 역추적하여 부족한 기초 개념을 진단하고, 해설이 없는 고난도/대학 문항(MMMLU/KMMLU)도 개념 설명을 참조해 실시간 단계별 LaTeX 해설을 생성합니다.
2. **📸 손글씨 풀이 노트 Vision 채점 & 과정 첨삭**
   * 학생이 공책에 푼 풀이 사진을 업로드하면 멀티모달 Vision API가 수식을 인식(OCR)해 모범 풀이와 줄 단위로 비교하고, *"어느 단계에서 부호/계산 실수가 났는지"* 피드백 및 부분점수를 제공합니다.
3. **🎯 오답 맞춤형 '쌍둥이 문제' & '징검다리 문제' 추천**
   * **쌍둥이 문제**: 방금 틀린 문제와 동일한 `concept_id`를 가진 다른 문항 추천
   * **징검다리 문제**: 고난도 오답 시 선수 개념(`from_concept_id`)에 매핑된 쉬운 문항부터 단계별 추천
4. **📊 AI 주간 메타인지 학습 리포트**
   * 최근 7일간의 `study_log`를 분석해 취약 단원과 반복 오답의 뿌리 개념을 진단하고 다음 주 학습 루틴을 처방합니다.