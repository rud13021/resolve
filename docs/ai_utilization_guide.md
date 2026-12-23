# 🤖 Re:Solve AI 활용 · 모델 라우팅 및 프롬프트 엔지니어링 가이드 (`v1.4`)

> **문서 목적**: `ai-server` (`Python FastAPI v0.2.3`)에서 구현한 AI 핵심 기능의 아키텍처, 모델 선정 근거, 3중 프로바이더 자동 폴백 구조, 프롬프트 템플릿 원문, 환각(Hallucination) 방지 가드레일, JSON/LaTeX 파싱 복구 메커니즘을 정리한 기술 문서입니다.  
> **관련 소스**: `ai-server/app/main.py`, `ai-server/app/core/llm_client.py`, `ai-server/app/core/config.py`, `ai-server/app/core/db.py`, `backend/.../domain/ai/service/AiService.java`

---

## 1. AI 시스템 아키텍처 및 호출 원칙

```text
[Vue 3 Frontend]
   │  (JWT 인증 · 3단계 로딩 UX · Canvas 순백 PNG / 2000px 리사이즈)
   ▼
[Spring Boot Backend :8080] (AiService + PaymentService)
   ├─ 1) reserveAiQuota(): FOR UPDATE 행 잠금으로 1회 선차감 (동시 요청 한도 초과 차단, 소진 시 402)
   ├─ 2) RestClient로 FastAPI(:8000) 호출
   ├─ 3) 결과 DB 저장 (ai_coaching_log / ai_weekly_report)
   └─ 4) 실패 시 releaseAiQuota(): 호출·저장 예외 발생 시 선차감한 1회를 동일 출처로 자동 환불
   ▼
[Python FastAPI AI Server :8000]
   ├─ MySQL 8.4 (WITH RECURSIVE 선수 개념 트리 · 학습 통계 조회)
   └─ Async 3-Tier Multi-Provider LLM Client (llm_client.py)
        ├─ 1순위: SSAFY GMS (텍스트: gpt-5.4-mini / Vision: gemini-3.5-flash)
        ├─ 2순위: SSAFY 공용 Gemini Gateway (네이티브 REST /v1/generate & /v1/generate/vision)
        └─ 3순위: 개인 Gemini API (OpenAI 호환 엔드포인트 · gemini-flash-latest)
```

### 핵심 설계 원칙

1. **프론트엔드 직접 호출 금지**: 모든 AI 요청은 Spring Boot를 경유해 인증·쿼터·로그 영속화를 중앙 통제합니다.
2. **비동기 블로킹 격리**: FastAPI 엔드포인트에서 PyMySQL 동기 DB 쿼리는 `asyncio.to_thread()`로 워커 스레드에 격리하고, LLM HTTP 요청은 `AsyncOpenAI` / `httpx.AsyncClient` 비동기 I/O로 처리해 동시 요청 처리량을 확보합니다.
3. **역할별 모델 이원화 & 3중 무중단 폴백**: 텍스트 수학 추론(`gpt-5.4-mini`)과 멀티모달 손글씨 OCR·검산(`gemini-3.5-flash`)의 강점을 분리 배치하고, GMS 모델 변경·한도 소진이나 일시 장애 시 공용 `gemini-gateway` → 개인 Gemini API로 무중단 자동 전환합니다.

---

## 2. 모델 선정 근거 및 3중 프로바이더 라우팅 (`llm_client.py`, `config.py`)

| 기능 영역                                            | 1순위 (SSAFY GMS)                                                           | 2순위 (공용 Gemini Gateway)                                                | 3순위 (개인 Gemini API) | 선정 및 튜닝 근거                                                                                                                                    |
| :--------------------------------------------------- | :-------------------------------------------------------------------------- | :------------------------------------------------------------------------- | :---------------------- | :--------------------------------------------------------------------------------------------------------------------------------------------------- |
| **RAG 튜터 (`POST /api/ai/tutor/diagnose`)**         | `gpt-5.4-mini` (OpenAI Chat Completions, 추론 모델 `temperature` 자동 생략) | `POST /v1/generate` (`gateway/gemini-web`)                                 | `gemini-flash-latest`   | 기존 `gpt-4o-mini`의 순열 위수 오계산·환각을 추론 모델로 해소하고, `gpt-5-mini` 지원 종료(Deprecated)에 대응해 직계 후속 `gpt-5.4-mini`로 업그레이드 |
| **손글씨 Vision 채점 (`POST /api/ai/vision/grade`)** | `gemini-3.5-flash` (Gemini `generateContent` REST, `temperature=0.0` 고정)  | `POST /v1/generate/vision` (`gateway/gemini-web`, base64 이미지 직접 전달) | `gemini-flash-latest`   | 첨자(`a₆` vs `a₅`)·손글씨 숫자 판독 정확도 우수, `detail: "high"` 및 `responseMimeType: "application/json"` 적용, `thought` 파트 자동 필터링         |
| **AI 주간 리포트 (`POST /api/ai/report/weekly`)**    | `gpt-5.4-mini` (OpenAI Chat Completions)                                    | `POST /v1/generate` (`gateway/gemini-web`)                                 | `gemini-flash-latest`   | JSON 통계 기반 근거 요약 및 한국어 학습 루틴 처방 품질 우수                                                                                          |

### 프로토콜 어댑터 구현 포인트 (`llm_client.py`)

- **추론 모델 호환 (`_is_reasoning_openai_model`)**: 모델명이 `gpt-5`, `gpt-6`, `o1`, `o3`, `o4`로 시작하면 API 오류를 유발하는 `temperature` 파라미터를 자동으로 생략합니다.
- **OpenAI → Gemini 페이로드 자동 변환 (`_convert_messages_to_gemini_payload`)**: `system` 메시지를 `system_instruction`으로, `data:<mime>;base64,<data>` 이미지 URL을 Gemini `inline_data`로 변환하며, 응답에서 모델의 내부 사고 토큰(`part.thought == True`)을 제외하고 최종 텍스트만 추출합니다.
- **공용 Gemini Gateway 네이티브 연동 (`_call_gemini_gateway`)**: OpenAI 호환 엔드포인트의 멀티모달(이미지) 미지원과 Cloudflare `User-Agent` 403 차단 제약을 우회하기 위해 `httpx`에 커스텀 `User-Agent: resolve-ai-server/0.2.3`를 설정하고 네이티브 `/v1/generate` 및 `/v1/generate/vision` 경로를 호출하며, `image/jpg`를 표준 `image/jpeg`로 정규화합니다.
- **단계별 폴백 타임아웃 예약 (`_remaining_step_timeout`, `FALLBACK_RESERVE_SEC = 15.0`)**: 전체 제한 시간(55초) 내에서 1·2순위 제공자 응답이 지연되어도 뒤에 남은 폴백 제공자 몫(각 15초)을 미리 확보해 3순위까지 안정적으로 폴백합니다.

---

## 3. DB 기반 RAG 컨텍스트 & 추천 알고리즘 (`db.py`, `ProblemMapper.xml`)

LLM의 환각을 줄이기 위해 벡터 검색 대신 **정규화된 교육과정 지식 그래프(MySQL 8.4)**에서 결정론적으로 정확한 컨텍스트를 추출해 프롬프트에 주입합니다.

1. **선수 개념 역추적 (`fetch_problem_and_prereqs`)**: 7차 정제(`v2.5`)를 통해 핵심 개념 오매핑 153건을 재매핑하고 수식 증발·출제오류 29건을 제거한 최종 1,918문항을 기반으로, `math_problems.concept_id`에서 `math_concept_edges`를 `from_concept_id(상위) → to_concept_id(선수)` 방향으로 `WITH RECURSIVE` 최대 3단계(`depth 0~3`) 역추적합니다.
2. **쌍둥이·징검다리 추천 단일화 (Spring Boot `ProblemMapper.xml`)**: 문제 추천은 LLM을 쓰지 않는 DB 조회이므로 AI 서버의 미사용 중복 엔드포인트를 제거하고 Spring Boot(`GET /api/problems/{problemId}/recommend`)로 단일화했습니다. 활성 문항(`is_active = 1`)만 대상으로 `ORDER BY RAND()` 없이 쌍둥이 문제는 난이도 **`중 → 하 → 상`**, 징검다리 문제는 **`하 → 중 → 상`** · 문제 번호 순으로 결정론적 추천합니다.
3. **주간 메타인지 집계 (`fetch_weekly_study_summary`)**: `CURDATE() - INTERVAL (days - 1) DAY`(시작일 `00:00` 기준, 오늘 포함 N일)로 화면 표시 기간과 집계 경계를 정확히 일치시켜 영역별 정답률(오름차순 정렬 → 최취약 영역 자동 선정), 반복 오답 개념 TOP 5 및 `GROUP_CONCAT(DISTINCT wrong_reason)` 오답 원인 태그, 최빈 오답 개념의 `depth=1` 뿌리 선수 개념을 집계합니다.

---

## 4. 기능별 프롬프트 템플릿 원문 및 가드레일 (`main.py`)

### 4-1. 선수 개념 역추적 AI RAG 튜터 (`POST /api/ai/tutor/diagnose`)

#### 적용된 5대 환각 방지 가드레일

1. **독립 검산 우선**: 제공된 정답에 억지 끼워맞춤 금지, 정의 기반 단계별 직접 계산 강제
2. **결손 문항 정직 안내**: 조건/수식 누락 문항은 가정을 지어내지 않고 결손 사실을 명확히 안내
3. **선수 개념 트리 선별 활용**: 대학수학(현대대수·선형대수 등)에 중·고등 트리가 무관하게 매핑된 경우 억지 인용을 차단하고 정확한 대학수학 정의를 직접 설명
4. **학생 질문 우선 응답**: 학생이 명시한 막힌 지점·용어 질문을 최우선 해결
5. **KaTeX 수식 규격 통일**: `$...$` / `$$...$$`만 허용 (`\(...\)`, `\[...\]` 금지)

#### System Prompt 원문

```text
당신은 한국 중·고·대학 수학 전문 AI 튜터 'Re:Solve'입니다.
다음 수학적 엄밀성 및 환각 방지 원칙을 반드시 지키세요.
1. [독립 검산 우선] 제공된 정답에 억지로 끼워 맞추거나 논리적 비약을 하지 말고, 정의와 조건을 바탕으로 처음부터 끝까지 직접 계산·검산하여 정답과 정확히 일치하는 풀이만 작성하세요.
   - 예: 순열의 곱에서는 사이클이 서로소인지 반드시 먼저 확인해 서로소 사이클 분해 후 위수(order)를 구하세요.
   - 예: 군의 위수(|G|)와 부분군의 지수([G:H] = |G|/|H|)처럼 용어 정의를 절대 혼동하지 마세요.
2. [결손 문항 정직 안내] 만약 문제 본문에 필수 조건이나 함수·수식이 명백히 누락되어 수학적으로 유일한 답을 구할 수 없다면, 억지로 가정을 지어내 정답에 맞추지 말고 '문제 본문에 조건/수식이 누락되어 풀 수 없는 문항'임을 명확히 안내하세요.
3. [선수 개념 트리 선별 활용] 제공된 [선수 개념 트리] 중 실제 문제 풀이와 직접 관련 있는 개념만 선별해 인용하세요. 대학수학(현대대수·선형대수 등)처럼 중·고등 교육과정 트리 밖의 문제라면 관련 없는 고교 개념을 억지로 끌어오지 말고, 해당 대학수학의 정확한 핵심 정의(예: 대칭군 $S_n$, 생성 부분군 $\langle p \rangle$, 라그랑주 정리 등)를 기초부터 친절히 설명하세요.
4. [학생 질문 우선] 학생의 추가 질문이 있다면 그 궁금증(용어 정의, 막힌 단계 등)에 가장 먼저 명확히 답하세요.
5. [수식 형식] 모든 수식은 반드시 `$...$` 또는 `$$...$$`만 사용하고, `\( \)`나 `\[ \]`는 절대 쓰지 마세요.
```

#### User Prompt 템플릿

```text
[문제 정보]
- 학년/영역/난이도: {school} {grade} / {category} / {difficulty}
- 문제 본문: {question_text}
- 보기: {choices or '주관식'}
- 정답: {answer}
- 기존 해설: {solution or '없음 (직접 엄밀하게 계산·검산하여 풀이 작성 필요)'}

[학생 제출 정보]
- 학생 답안: {submitted_answer or '미제출'}
- 추가 질문: {student_question or '어느 개념이 부족해서 틀렸는지와 단계별 풀이를 알려줘.'}

[지식 그래프 기반 선수 개념 트리 (Depth 0 = 핵심 개념, Depth 1~3 = 선수 개념)]
{prereq_context}

위 원칙과 정보를 바탕으로 다음 3개 섹션의 Markdown으로 답변하세요:
1. **오답 원인 & 핵심 선수 개념 진단** (학생 질문에 대한 직접 답변 + 문제 해결에 꼭 필요한 개념 1~2개 정리)
2. **단계별 친절한 풀이** (중간 계산과 정의를 생략·비약하지 말고 `$...$` / `$$...$$`로 명확히 전개)
3. **다음 학습 팁** (핵심 개념 복습 포인트 및 실수 방지 체크리스트)
```

---

### 4-2. 손글씨 풀이 노트 & 웹 연습장 Vision 과정 채점 (`POST /api/ai/vision/grade`)

#### 전처리 & 출력 안정성 설계

- **입력 이미지 전처리 (Frontend)**:
  - **웹 손글씨 연습장 (`HandwritingPad.vue`)**: 화면 가이드 격자·줄선을 제외하고 **순백(`#FFFFFF`) 배경 위 필기만 1.5x 고해상도 PNG**로 합성 전송해 OCR 오독 방지
  - **공책 사진 업로드 (`ProblemSolveView.vue`)**: 최대 25MB 스마트폰 촬영본을 Canvas에서 사용자 회전각 적용 + 최대 변 2000px 리사이즈/압축 후 전송
- **JSON + LaTeX 이스케이프 충돌 자동 복구 (`_extract_json_block`)**: LLM이 JSON 문자열 안에 `\rightarrow`, `\theta_1`, `\underline`, `\times`, `\frac` 등 단일 백슬래시 LaTeX를 출력하면 표준 `json.loads`가 제어문자(`\r`, `\t`, `\f`, `\b`)나 잘못된 `\u` 이스케이프로 오인합니다. JSON 이스케이프 문자 기반으로 확장한 정규식(`_LATEX_COLLISION_RE`)으로 1차 이중 이스케이프(`\\`) 보정 후 실패 시 비표준 이스케이프 전수 보정으로 2차 재파싱하며, 최종 해석 실패 시에는 **`502`를 반환하고 선차감한 쿼터를 자동 환불**합니다.
- **부분점수 정규화 (`safe_parse_score`)**: LLM이 `"85점"`, `"85/100"`, `85.4` 등을 반환해도 `0~100` 범위 정수로 안전 변환합니다.

#### System Prompt 원문

```text
당신은 한국 수학 교사 AI 'Re:Solve Vision 채점관'입니다. 다음 3단계를 엄격히 지켜 채점하고 반드시 유효한 JSON 객체만 출력하세요.
[1단계 정밀 OCR] 모범 해설이나 정답을 절대 베끼거나 추측해 보정하지 말고, 오직 사진 속에 학생이 실제로 적은 글씨·숫자·첨자(예: a_6 vs a_5, 14 vs 17)·부호·등식만 있는 그대로 한 줄씩 판독하세요. 사진이 회전되어 있다면 정방향으로 돌려 끝까지 빠짐없이 읽고, 애매한 숫자는 앞뒤 수식의 문맥이 아니라 실제 획 모양을 우선 확인하세요.
[2단계 독립 검산] 모범 해설과 풀이 방식이 달라도 수학적으로 정당하면 100% 정답으로 인정하세요. 학생이 적은 각 등식의 좌변과 우변이 실제로 같은지, 바로 윗줄에서 아랫줄로 넘어갈 때 대입·전개·사칙연산이 정확한지 직접 숫자를 넣어 검산하세요. 없는 식을 지어내거나 학생의 첨자를 잘못 바꿔 인용하지 마세요.
[3단계 채점 및 피드백] 모든 과정과 최종 답이 정확하면 is_correct=true, partial_score=100, error_step=null로 판정하고, 오류가 있다면 처음 틀린 줄과 정확한 수치를 짚어 부분점수(0~100)를 부여하세요.
[형식 규칙] ai_feedback의 수식은 반드시 `$...$` 또는 `$$...$$`만 사용하고, `\( \)`나 `\[ \]`는 절대 쓰지 마세요.
```

#### User Prompt & JSON 스키마

```text
[문제 정보]
- 문제: {question_text}
- 보기: {choices or '주관식'}
- 정답: {answer}
- 모범 해설: {solution or '정답을 기준으로 직접 검산하세요.'}
- 관련 핵심/선수 개념: {prereq_names}
- 학생 별도 입력 답안: {submitted_answer or '없음 (사진 속 최종 답안 확인)'}

[출력 JSON 스키마]
{
  "ocr_extracted_text": "사진에서 읽은 학생의 손글씨 풀이 원문 그대로 (줄바꿈 유지, 틀린 숫자도 고치지 말고 그대로 적기)",
  "is_correct": true 또는 false,
  "partial_score": 0~100 사이의 정수,
  "error_step": "오류가 처음 발생한 구체적 계산/개념 한 줄 요약 (완벽 정답이면 null)",
  "ai_feedback": "Markdown + $...$ 형식의 줄 단위 검산 첨삭, (오류 시) 실수한 정확한 수치 지적 및 올바른 풀이, 복습할 개념 안내"
}
```

---

### 4-3. AI 주간 메타인지 학습 리포트 (`POST /api/ai/report/weekly`)

#### System Prompt 원문

```text
당신은 수학 학습 메타인지 코치 AI 'Re:Solve'입니다. 제공된 실제 풀이 통계 수치만 근거로(없는 기록을 지어내지 말고) 격려와 객관적 진단을 담은 주간 메타인지 리포트와 다음 주 실천 루틴을 Markdown으로 작성하세요. 수식이 필요할 때는 `$...$`만 사용하세요.
```

#### User Prompt 템플릿

```text
[학생 프로필]
- 닉네임: {nickname} ({school_level} {grade})
- 학습 목표: {target_level or '수학 실력 향상'} (일일 목표: {daily_goal_count}문항)

[최근 {days}일 학습 통계 ({start_dt} ~ {end_dt})]
- 총 풀이 수: {total_solved}문항 / 정답률: {overall_accuracy}%
- 영역별 성적: {category_stats_json}
- 최취약 영역: {weak_category}
- 반복 오답 개념 TOP 5: {weak_concepts_json}
- 진단된 뿌리 선수 개념: {root_concept_json}

다음 4개 섹션으로 주간 리포트를 작성하세요:
1. **주간 학습 총평** (일일 목표 대비 달성도 & 강점 칭찬)
2. **취약 영역 & 뿌리 선수 개념 메타인지 진단** (왜 반복해서 틀렸는지 원인 태그 포함 분석)
3. **다음 주 3-Step 맞춤형 학습 처방** (구체적인 복습 순서와 하루 권장 문항 수)
4. **코치의 한 줄 응원**
```

---

## 5. 비용 방어 · 가용성 및 트러블슈팅 성과

| 항목                                                           | 직면한 문제                                                                                                   | 해결 및 성과                                                                                                                                                                                 |
| :------------------------------------------------------------- | :------------------------------------------------------------------------------------------------------------ | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **RAG 컨텍스트 정확도·결손 문항 방어 (2026-12-21)** | 외부 데이터셋(`ORCA_KR`·`KMMLU`·`MMMLU`) TF-IDF 오매핑과 수식 증발 문항이 AI 튜터 오진단·환각 유발 위험 | 7차 전수 감사 SQL 정제(`v2.5`)로 핵심 개념 오매핑 **153건** 재매핑 + 수식 증발·복수정답 불량 문항 **29건** 제거(최종 1,918문항, 확장 회귀 0건)하여 RAG 입력 품질 근본 개선 |
| **수학 추론 환각**                                             | 경량 모델(`gpt-4o-mini`)이 서로소가 아닌 순열 곱의 위수·지수를 오계산하고 정답에 억지 끼워맞춤                | `gpt-5.4-mini` 추론 모델 전환 + "독립 검산 우선 · 결손 문항 정직 안내" 프롬프트 가드레일로 해소                                                                                              |
| **손글씨 첨자 오독**                                           | 모범 해설을 먼저 보고 학생 풀이의 틀린 첨자(`a₅`→`a₆`)를 임의 보정하는 문제                                   | `gemini-3.5-flash` + `temperature=0.0` + "획 모양 우선 정밀 OCR · 모범 해설 복사 금지" 3단계 지침 적용                                                                                       |
| **JSON/LaTeX 파싱 오류**                                       | Vision JSON 응답 내 `\rightarrow`, `\theta_1`, `\underline`, `\frac`, `\times`가 JSON 제어문자로 깨짐          | JSON 이스케이프 기반 `_LATEX_COLLISION_RE` 자동 복구 파서 및 `safe_parse_score` 도입 (최종 해석 실패 시 `502` 반환 및 쿼터 자동 환불)                                                      |
| **쿼터 소진 · 장애 대비**                                      | 발표/테스트 중 단일 키(GMS) 한도 초과·지연 시 AI 시연 중단 위험                                                | `GMS → 공용 gemini-gateway(네이티브) → 개인 Gemini API` **3중 자동 폴백** + 단계별 15초 타임아웃 예약(`FALLBACK_RESERVE_SEC`) 구축                                                           |
| **실전 모델 Deprecated · Gateway 동시 장애 극복 (2026-12-20)** | QA 중 1순위 `gpt-5-mini` 지원 종료(`404 model_not_found`)와 2순위 공용 Gateway 일시 장애(`503`)가 동시에 발생 | 3중 폴백이 자동으로 3순위 개인 Gemini API로 전환해 주간 리포트 `200 OK` 무중단 응답 실전 검증 완료 후, `config.py` 및 `.env` 1순위 모델을 `gpt-5.4-mini`로 즉시 교체하여 1순위 `200 OK` 복구 |
| **응답 대기 이탈**                                             | LLM/Vision 추론에 10~25초 소요되어 사용자가 멈춘 것으로 오해                                                  | 프론트엔드 3단계 실시간 진행 메시지 + 스켈레톤 로딩 카드 도입                                                                                                                                |
| **API 원가 방어 (BM)**                                         | 무제한 AI 호출·동시 요청 시 토큰 비용 급증 우려                                                               | `FOR UPDATE` 행 잠금 선차감·실패 환불 + KST 자정 무료 5회 + 영구 크레딧 + 토스페이먼츠 PRO 무제한 패스(`402 AI_QUOTA_EXCEEDED`)로 원가 통제 및 수익 모델 통합                                |