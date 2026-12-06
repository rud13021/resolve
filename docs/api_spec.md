# 📡 Re:Solve 전체 REST API 명세서 (`v1.0`)

> **문서 목적**: Frontend(`Vue 3`), Backend(`Spring Boot + MyBatis`), AI Server(`Python FastAPI`) 간 통신 계약서입니다.  
> **관련 문서**: `docs/db_design_guide.md`, `docs/schema.sql`

---

## ⚙️ 1. 서버 포트 및 공통 규칙

| 서버 | 기술 스택 | 로컬 Base URL | 담당 |
| :--- | :--- | :--- | :--- |
| **Frontend** | Vue 3 + Pinia + Vue Router | `http://localhost:5173` | 김영효 / 최경환 분담 |
| **Backend** | Spring Boot + MyBatis + JWT | `http://localhost:8080` | 김영효 / 최경환 분담 |
| **AI Server** | Python FastAPI (GMS + Gemini 폴백) | `http://localhost:8000` | 최경환 (1차 구현 완료) |

### 공통 규칙
* **인증 헤더**: 로그인 이후 모든 인증 필요 API는 HTTP 헤더에 JWT 토큰을 포함합니다.
  * `Authorization: Bearer <accessToken>`
* **프론트 → AI 호출 원칙**: 프론트엔드는 **항상 Spring Boot(`8080`)만 호출**합니다. Spring Boot가 FastAPI(`8000`)를 호출해 결과를 받아 `ai_coaching_log` / `ai_weekly_report` 테이블에 저장한 뒤 프론트로 반환합니다.
* **공통 JSON 응답 포맷** (Spring Boot 권장):
  ```json
  // 성공
  { "success": true, "data": { ... }, "message": "요청이 처리되었습니다." }

  // 실패 (400 / 401 / 403 / 404 / 500)
  { "success": false, "data": null, "message": "오류 사유 메시지" }
  ```
* **주의사항**: `math_problems.question_text`, `solution`, `ai_feedback`에는 **LaTeX(`$...$`, `$$...$$`) 및 HTML `<table>`**이 포함되어 있습니다.

---

## 👤 2. 회원 관리 & 팔로우 (`F1306 ~ F1311`) — 담당: 김영효

| 기능 ID | Method | Endpoint | 인증 | 설명 |
| :--- | :--- | :--- | :---: | :--- |
| F1306 | `POST` | `/api/auth/signup` | X | 회원가입 (`email`, `password`, `name`, `nickname`, `schoolLevel`, `grade`, `targetLevel`, `dailyGoalCount`) |
| F1310 | `POST` | `/api/auth/login` | X | 로그인 (`email`, `password`) → JWT `accessToken` + 회원 요약 반환 |
| F1310 | `POST` | `/api/auth/logout` | O | 로그아웃 (클라이언트 토큰 폐기 / 서버 블랙리스트 선택) |
| F1307 | `GET` | `/api/members/me` | O | 내 프로필 및 학습 목표 조회 |
| F1308 | `PUT` | `/api/members/me` | O | 내 정보 수정 (`nickname`, `schoolLevel`, `grade`, `targetLevel`, `dailyGoalCount`, 비밀번호 변경) |
| F1309 | `DELETE` | `/api/members/me` | O | 회원 탈퇴 (Soft Delete: `member.status = 'INACTIVE'`) |
| F1311 | `POST` | `/api/members/{targetId}/follow` | O | 특정 회원 팔로우 추가 |
| F1311 | `DELETE` | `/api/members/{targetId}/follow` | O | 팔로우 취소 |
| F1311 | `GET` | `/api/members/me/follows` | O | 내 팔로워 / 팔로잉 목록 조회 (`?type=following|follower`) |

> **검증 규칙**: 비밀번호(`password`, `newPassword`)는 8~64자 · UTF-8 72바이트 이하(한글 1자 = 3바이트) · 공백만 / 앞뒤 공백 불가(NBSP 등 유니코드 공백 포함) → 위반 시 `400`. 빈 비밀번호는 가입 시 "비밀번호를 입력해 주세요.", 수정 시 `newPassword: ""`는 "새 비밀번호를 입력해 주세요." (`400`). `newPassword`를 보내면 반드시 변경을 시도하고, `currentPassword`만 보내면 "새 비밀번호를 입력해 주세요." (`400`). 닉네임 `탈퇴한 회원`은 예약어로 가입 · 수정 불가 (`400`) — 공백 · 보이지 않는 문자(U+200B~U+200D, U+FEFF)를 지운 값으로 비교하므로 `탈퇴한회원` 같은 변형도 막습니다.

---

## 📚 3. 문제 은행 & 선수 개념 트리 — 담당: 최경환

| Method | Endpoint | 인증 | 설명 |
| :--- | :--- | :---: | :--- |
| `GET` | `/api/problems` | X | 문제 목록 필터 조회 + 페이징<br>Query: `?school=중학교&grade=1학년&category=확률과 통계&difficulty=중&problemType=객관식&keyword=...&page=0&size=20` |
| `GET` | `/api/problems/{problemId}` | X | 문제 상세 조회 (`question_text`, `choices`, 매핑된 핵심 `concept` 정보 포함 — 정답/해설은 제출 전 숨김 옵션 지원) |
| `GET` | `/api/problems/{problemId}/concepts` | X | 해당 문제의 핵심 개념(`depth=0`) 및 선수 개념 트리(`depth=1~3`, `WITH RECURSIVE` 조회) |
| `GET` | `/api/problems/{problemId}/recommend` | O | **쌍둥이 문제**(동일 `concept_id`) & **징검다리 문제**(선수 개념 쉬운 문항) 추천 (FastAPI 또는 Spring Boot 직접 조회) |
| `GET` | `/api/concepts/{conceptId}` | X | 단일 수학 개념 상세 설명(`description`, `semester`, `chapter`) 및 직계 선수/후속 개념 조회 |

---

## 📝 4. 일일 학습 기록, 자동 채점 & 오답노트 (`F1301 ~ F1305`) — 담당: 최경환

### 4-1. 학습 기록 & 오답노트 CRUD (`F1301 ~ F1304`)

| 기능 ID | Method | Endpoint | 인증 | 설명 |
| :--- | :--- | :--- | :---: | :--- |
| F1301 | `POST` | `/api/study-logs` | O | 일일 학습 세션 생성 (`studyDate`, `title`, `memo`) → `logId` 반환 |
| F1302 | `GET` | `/api/study-logs` | O | 내 학습 세션 목록 조회 (`?from=2026-11-01&to=2026-12-01`) |
| F1302 | `GET` | `/api/study-logs/{logId}` | O | 특정 학습 세션 상세 + 포함된 문제 풀이 목록(`study_log_detail`) 조회 |
| F1303 | `PUT` | `/api/study-logs/{logId}` | O | 학습 세션 제목·회고 메모 수정 |
| F1304 | `DELETE` | `/api/study-logs/{logId}` | O | 학습 세션 삭제 (`CASCADE`로 하위 풀이 내역 함께 삭제) |
| F1301 | `POST` | `/api/study-logs/{logId}/submit` | O | **문제 풀이 제출 & 자동 채점**<br>Body: `{ "problemId": 2, "submittedAnswer": "③", "solvedSeconds": 120 }`<br>→ 정답 여부(`isCorrect`) 판정, 오답 시 `is_wrong_note = 1` 자동 등록 및 모범 해설 반환 |
| F1302 | `GET` | `/api/wrong-notes` | O | 내 오답노트 목록 조회 (`?category=...&isResolved=false&wrongReason=개념부족`) — 문제 + 핵심 개념 `JOIN` 반환 |
| F1303 | `PATCH` | `/api/wrong-notes/{detailId}` | O | 오답노트 수정 (`wrongReason`: `개념부족`/`계산실수`/`문제오독`/`시간부족`, `wrongMemo`, `isResolved` 극복 체크) |
| F1304 | `DELETE` | `/api/wrong-notes/{detailId}` | O | 오답노트 해제 (`is_wrong_note = 0` 처리 또는 기록 삭제) |

### 4-2. 영역별 취약점 분석 대시보드 (`F1305`)

| 기능 ID | Method | Endpoint | 인증 | 설명 |
| :--- | :--- | :--- | :---: | :--- |
| F1305 | `GET` | `/api/dashboard/summary` | O | 내 누적/최근 N일(`?days=7`) 총 풀이 수, 전체 정답률, 일일 목표 달성률, 연속 학습일 |
| F1305 | `GET` | `/api/dashboard/categories` | O | **수학 영역별 밸런스 차트 데이터** (영역별 풀이 수, 정답 수, 오답 수, 정답률 `%`) |
| F1305 | `GET` | `/api/dashboard/weak-concepts` | O | 반복 오답 개념 TOP 5 + 각 개념의 뿌리 선수 개념 요약 |

---

## 🏆 5. 학습 습관 챌린지 (`F1312 ~ F1313`) — 담당: 김영효

| 기능 ID | Method | Endpoint | 인증 | 설명 |
| :--- | :--- | :--- | :---: | :--- |
| F1312 | `POST` | `/api/challenges` | O | 챌린지 개설 (`title`, `description`, `category`, `targetCount`, `imageUrl`, `startDate`, `endDate`) |
| F1312 | `GET` | `/api/challenges` | X | 챌린지 목록 조회 (`?status=ongoing|upcoming|ended&category=...`) |
| F1312 | `GET` | `/api/challenges/{challengeId}` | X | 챌린지 상세 및 참여자 랭킹/달성률 목록 조회 |
| F1312 | `DELETE` | `/api/challenges/{challengeId}` | O | 챌린지 삭제 (개설자 본인만 가능) |
| F1313 | `POST` | `/api/challenges/{challengeId}/join` | O | 챌린지 참여 신청 |
| F1313 | `PATCH` | `/api/challenges/{challengeId}/progress` | O | 챌린지 달성 수치 갱신 (`currentCount` 증가, `progressRate` 자동 계산, 목표 도달 시 `COMPLETED`) |
| F1313 | `DELETE` | `/api/challenges/{challengeId}/leave` | O | 챌린지 참여 취소 (`DROPPED` 또는 삭제) |

---

## 💬 6. 수학 질문방 & 풀이 공유 커뮤니티 (`F1314 ~ F1315`) — 담당: 김영효

| 기능 ID | Method | Endpoint | 인증 | 설명 |
| :--- | :--- | :--- | :---: | :--- |
| F1314 | `GET` | `/api/boards` | X | 게시글 목록 조회 (`?boardType=QUESTION|SOLUTION|FREE&problemId=...&keyword=...&page=0&size=20`) |
| F1314 | `GET` | `/api/boards/{boardId}` | X | 게시글 상세 조회 (조회수 +1, 태그된 `problemId` 요약 정보 및 댓글 목록 포함) |
| F1314 | `POST` | `/api/boards` | O | 게시글 작성 (`boardType`, `problemId`(선택), `title`, `content`) |
| F1314 | `PUT` | `/api/boards/{boardId}` | O | 게시글 수정 (작성자 본인) |
| F1314 | `DELETE` | `/api/boards/{boardId}` | O | 게시글 삭제 (작성자 본인) |
| F1315 | `GET` | `/api/boards/{boardId}/comments` | X | 특정 게시글의 댓글 목록 조회 |
| F1315 | `POST` | `/api/boards/{boardId}/comments` | O | 댓글 작성 (`content`) |
| F1315 | `PUT` | `/api/comments/{commentId}` | O | 댓글 수정 (작성자 본인) |
| F1315 | `DELETE` | `/api/comments/{commentId}` | O | 댓글 삭제 (작성자 본인) |

> **작성자 필드**: 게시글 · 댓글의 `writer`는 `{ memberId, nickname, withdrawn }`입니다. 탈퇴한 회원이면 `withdrawn: true`, `nickname`은 표시용 `"탈퇴한 회원"` — 탈퇴 여부는 닉네임이 아니라 `withdrawn`으로 판단합니다.

---

## 🤖 7. AI 심화 기능 (`F1316 ~ F1317`) — 담당: 최경환

### 7-1. Spring Boot 외부 API (프론트엔드가 호출 → FastAPI 연동 + DB 저장)

| Method | Endpoint | 인증 | 설명 및 DB 저장 대상 |
| :--- | :--- | :---: | :--- |
| `POST` | `/api/ai/tutor/diagnose` | O | 선수 개념 역추적 RAG 튜터 요청 → FastAPI 호출 후 `ai_coaching_log` (`coaching_type='RAG_TUTOR'`) 저장 및 반환 |
| `POST` | `/api/ai/vision/grade` | O | 손글씨 풀이 사진 업로드(`multipart/form-data`) → FastAPI 호출 후 `ai_coaching_log` (`coaching_type='VISION_GRADING'`) 저장 및 반환 |
| `GET` | `/api/ai/coaching-logs` | O | 내 AI 튜터·Vision 채점 이력 목록 조회 (`?problemId=...&coachingType=...`) |
| `POST` | `/api/ai/reports/weekly` | O | 주간 메타인지 리포트 생성 요청 → FastAPI 호출 후 `ai_weekly_report` 저장(`UPSERT`) 및 반환 |
| `GET` | `/api/ai/reports/weekly` | O | 내 과거 주간 메타인지 리포트 목록/최신 리포트 조회 |

### 7-2. Python FastAPI 내부 API (`http://localhost:8000` — 구현 및 검증 완료)

| Method | FastAPI Endpoint | Content-Type | Request | Response 핵심 필드 |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/health` | - | - | `status`, `service`, `version` |
| `GET` | `/api/ai/recommend/{problem_id}` | - | Path: `problem_id` | `core_concept`, `prerequisite_tree[]`, `twin_problems[]`, `stepping_stone_problems[]` |
| `POST` | `/api/ai/tutor/diagnose` | `application/json` | `{ "problem_id": 2, "submitted_answer": "①", "student_question": "..." }` | `used_model`, `traced_concept_ids[]`, `prerequisite_tree[]`, `ai_feedback` |
| `POST` | `/api/ai/vision/grade` | `multipart/form-data` | Form: `problem_id`, `image`(jpg/png/webp, ≤10MB), `submitted_answer`(선택) | `used_model`, `traced_concept_ids[]`, `ocr_extracted_text`, `is_correct`, `partial_score`, `error_step`, `ai_feedback` |
| `POST` | `/api/ai/report/weekly` | `application/json` | `{ "member_id": 1, "days": 7 }` | `used_model`, `week_start_date`, `week_end_date`, `weak_category`, `root_concept_id`, `root_concept_name`, `summary_json`, `ai_report_content` |