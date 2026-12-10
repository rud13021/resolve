# 📡 Re:Solve 전체 REST API 명세서 (`v1.3`)

> **문서 목적**: Frontend(`Vue 3`), Backend(`Spring Boot + MyBatis`), AI Server(`Python FastAPI`) 간 실제 구현 기준 통신 계약서입니다.  
> **관련 문서**: `docs/db_design_guide.md`, `docs/schema.sql`, `docs/data_pipeline_guide.md` (`v2.3`)

---

## ⚙️ 1. 서버 포트 및 공통 규칙

| 서버          | 기술 스택                                                                       | 로컬 Base URL           | 담당                 |
| :------------ | :------------------------------------------------------------------------------ | :---------------------- | :------------------- |
| **Frontend**  | Vue 3 + Pinia + Vue Router + KaTeX (Mobile-First)                               | `http://localhost:5173` | 김영효 / 최경환 분담 |
| **Backend**   | Spring Boot + MyBatis + JWT                                                     | `http://localhost:8080` | 김영효 / 최경환 분담 |
| **AI Server** | Python FastAPI (`v0.2.2` · GMS `gpt-5-mini` / `gemini-3.5-flash` + Gemini 폴백) | `http://localhost:8000` | 최경환               |

### 공통 규칙

- **인증 헤더**: 로그인 이후 모든 인증 필요 API는 HTTP 헤더에 JWT 토큰을 포함합니다.
  - `Authorization: Bearer <accessToken>`
- **프론트 → AI 호출 원칙**: 프론트엔드는 **항상 Spring Boot(`8080`)만 호출**합니다. Spring Boot가 `RestClient`로 FastAPI(`8000`)를 호출해 결과를 `ai_coaching_log` / `ai_weekly_report` 테이블에 저장한 뒤 반환합니다.
- **개발 환경 모바일 접속 & 프록시 (`vite.config.js`, `http.js`)**:
  - `vite dev` 환경에서는 Axios `baseURL`을 상대 경로(`''`)로 두고 Vite `/api` 프록시(`Origin: http://localhost:5173` 보정)를 통해 Spring Boot(`8080`)로 전달합니다.
  - 같은 Wi-Fi의 내부 IP(`http://192.168.x.x:5173`) 또는 외부망(강의실)에서 `cloudflared tunnel --url http://localhost:5173` HTTPS 임시 터널(`allowedHosts: true`)로 스마트폰 로그인 및 카메라 촬영 테스트가 가능합니다.
- **공통 JSON 응답 포맷**:

  ```json
  // 성공
  { "success": true, "data": { ... }, "message": "요청이 처리되었습니다." }

  // 실패 (400 / 401 / 403 / 404 / 409 / 413 / 500 / 502)
  { "success": false, "data": null, "message": "오류 사유 메시지" }

  // 실패 — 특정 입력 필드의 오류 (검증 실패 400 · 중복 409 등)
  { "success": false, "data": { "field": "email" }, "message": "이미 가입된 이메일입니다." }

  // 실패 — 같은 상태 코드의 다른 오류와 코드로 구분해야 하는 경우 (일부 오류만)
  { "success": false, "data": { "code": "WITHDRAWN_PASSWORD_ACCOUNT" }, "message": "이 이메일로 가입했다가 탈퇴한 계정이 있습니다. ..." }
  ```

  - `data.field`는 오류가 난 요청 필드 이름입니다. 프론트는 이 값으로 해당 입력란 아래에 메시지를 표시합니다.
  - `data.code`는 오류 코드 이름(`ErrorCode`)입니다. 메시지가 아니라 코드로 오류를 구분해야 하는 화면이 있는 오류만 내려 주며(`ErrorCode`의 네 번째 인자 `codeExposed = true`), 현재는 `WITHDRAWN_PASSWORD_ACCOUNT`뿐입니다.
  - `field`와 `code`가 모두 없으면 `data`는 `null`입니다.
  - 백엔드에서 필드를 지정하는 방법: `@Valid` 검증 실패는 자동으로 들어가고, 그 밖에는 `ErrorCode`의 세 번째 인자 또는 `new BusinessException(errorCode, message, field)`로 지정합니다.

- **페이징 응답 포맷 (`PageResponse`)**:
  ```json
  { "content": [ ... ], "page": 0, "size": 20, "totalElements": 100, "totalPages": 5, "hasNext": true }
  ```
- **주의사항**: `math_problems.question_text`, `solution`, `aiFeedback` 및 일부 `conceptName`/`correctAnswer`에는 **LaTeX(`$...$`, `$$...$$`, `\[...\]`) 및 HTML `<table>`**이 포함됩니다.

---

## 👤 2. 회원 관리 & 팔로우 (`F1306 ~ F1311`) — 담당: 김영효

| 기능 ID | Method   | Endpoint                             | 인증 | 설명                                                                                                                                                                                                                                                                                                                     |
| :------ | :------- | :----------------------------------- | :--: | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| F1306   | `GET`    | `/api/auth/check-email`              |  X   | 이메일 중복 확인 (`?email=`) → `{ available }`. 형식이 틀리면 `400`. ※ 가입 여부가 드러나는 API입니다 (가입 `409`도 동일). 호출 횟수 제한은 두지 않았습니다                                                                                                                                                              |
| F1306   | `GET`    | `/api/auth/check-login-id`           |  X   | 아이디 중복 확인 (`?loginId=`) → `{ available }`. 아이디 규칙에 맞지 않으면 `400` (`data.field = "loginId"`)                                                                                                                                                                                                             |
| F1306   | `GET`    | `/api/auth/check-nickname`           |  X   | 닉네임 중복 확인 (`?nickname=`) → `{ available }`. 예약어는 `false`, 2~20자가 아니면 `400`. 로그인 상태면 본인의 현재 닉네임은 `true`                                                                                                                                                                                    |
| F1306   | `POST`   | `/api/auth/email/send-code`          |  X   | 회원가입 인증번호 받기 (`email`) → `{ email, expiresIn: 300, resendIn: 60 }`. 입력한 이메일로 6자리 인증번호를 보냄. 이미 가입한 이메일 `409`(`data.field = "email"`), 1분 안에 다시 요청 `429`, 메일 설정 전 `503`, 발송 실패 `502`                                                                                     |
| F1306   | `POST`   | `/api/auth/email/verify-code`        |  X   | 회원가입 인증번호 확인 (`email`, `code`) → 성공 시 `data: null`. 틀림 · 만료 · 5회 초과 · 받은 적 없음은 `400`(`data.field = "code"`)                                                                                                                                                                                    |
| F1306   | `POST`   | `/api/auth/signup`                   |  X   | 회원가입 (`email`, `loginId`, `password`, `name`, `nickname`, `schoolLevel`, `grade`, `targetLevel`, `dailyGoalCount`, `termsAgreed`). 30분 안에 이메일 인증을 마친 이메일만 가입 가능, 아니면 `400`("이메일 인증을 완료해 주세요.", `data.field = "code"`)                                                              |
| F1310   | `POST`   | `/api/auth/login`                    |  X   | 로그인 (`identifier`, `password`) → JWT `accessToken` + 회원 요약 반환. `identifier`는 이메일 또는 아이디 (`@`가 있으면 이메일로 봄). 예전 형식인 `email` 필드도 받음. 비밀번호는 맞지만 탈퇴한 계정이면 `403` (로그인되지 않음)                                                                                         |
| F1310   | `POST`   | `/api/auth/restore/send-code`        |  X   | 탈퇴한 이메일 · 비밀번호 계정 복구 인증번호 받기 (`identifier`, `password` — 로그인과 같은 본문) → `{ email, expiresIn, resendIn }`. 가입한 이메일로 보내며 `email`은 가린 주소(예: `us***@gmail.com`). 아이디(이메일) · 비밀번호가 틀리면 `401`, 탈퇴하지 않은 계정 `409`, 1분 안에 다시 요청 `429`, 메일 설정 전 `503` |
| F1310   | `POST`   | `/api/auth/restore`                  |  X   | 탈퇴한 이메일 · 비밀번호 계정 복구 (`identifier`, `password`, `code`) → 인증번호를 확인한 뒤 계정을 다시 활성화하고 로그인과 같은 응답. 아이디(이메일) · 비밀번호가 틀리면 `401`, 인증번호 오류 `400`(`data.field = "code"`), 이미 활성인 계정이면 인증번호 확인 없이 그대로 로그인                                      |
| F1310   | `POST`   | `/api/auth/google`                   |  X   | Google 로그인 (`idToken` = Google 버튼이 돌려준 credential). 가입한 계정 → `{ registered: true, login: { accessToken, tokenType, expiresIn, member } }`, 처음 온 계정 → `{ registered: false, profile: { email, name } }`, 탈퇴한 계정 → `{ registered: false, withdrawn: true, profile }` (로그인되지 않음)             |
| F1306   | `POST`   | `/api/auth/google/signup`            |  X   | Google 계정으로 회원가입 (`idToken`, `name`, `nickname`, `schoolLevel`, `grade`, `targetLevel`, `dailyGoalCount`, `termsAgreed`) → `201`, 로그인과 같은 응답. 이메일은 `idToken`에서 가져오고 비밀번호는 없음                                                                                                            |
| F1310   | `POST`   | `/api/auth/google/restore/send-code` |  X   | 탈퇴한 Google 계정 복구 인증번호 받기 (`idToken`) → `{ email, expiresIn, resendIn }`. 가입한 이메일로 보내며 `email`은 가린 주소. 가입한 적 없는 Google 계정 `404`, 탈퇴하지 않은 계정 `409`, 1분 안에 다시 요청 `429`, 메일 설정 전 `503`                                                                               |
| F1310   | `POST`   | `/api/auth/google/restore`           |  X   | 탈퇴한 Google 계정 복구 (`idToken`, `code`) → 인증번호를 확인한 뒤 계정을 다시 활성화하고 로그인과 같은 응답. 인증번호 오류 `400`(`data.field = "code"`), 가입한 적 없는 Google 계정 `404`, 이미 활성인 계정이면 인증번호 확인 없이 그대로 로그인                                                                        |
| F1310   | `POST`   | `/api/auth/logout`                   |  O   | 로그아웃 (클라이언트 토큰 폐기 / 서버 블랙리스트 선택)                                                                                                                                                                                                                                                                   |
| F1307   | `GET`    | `/api/members/me`                    |  O   | 내 프로필 및 학습 목표 조회                                                                                                                                                                                                                                                                                              |
| F1307   | `GET`    | `/api/members/{memberId}`            | 선택 | 회원 공개 프로필 조회 (팔로우 수 · 내 팔로우 여부 포함)                                                                                                                                                                                                                                                                  |
| F1308   | `PUT`    | `/api/members/me`                    |  O   | 내 정보 수정 (`nickname`, `schoolLevel`, `grade`, `targetLevel`, `dailyGoalCount`, 비밀번호 변경)                                                                                                                                                                                                                        |
| F1308   | `PUT`    | `/api/members/me/login-id`           |  O   | 아이디 설정 (`loginId`) → 수정된 회원 정보. 아이디 없이 가입한 회원이 한 번만 정할 수 있음. 이미 아이디가 있으면 `409`, 다른 회원이 쓰는 아이디면 `409`, 규칙에 안 맞으면 `400` (모두 `data.field = "loginId"`), Google 가입 회원은 `400`                                                                                |
| F1309   | `DELETE` | `/api/members/me`                    |  O   | 회원 탈퇴 (Soft Delete: `member.status = 'INACTIVE'`)                                                                                                                                                                                                                                                                    |
| F1311   | `POST`   | `/api/members/{targetId}/follow`     |  O   | 특정 회원 팔로우 추가                                                                                                                                                                                                                                                                                                    |
| F1311   | `DELETE` | `/api/members/{targetId}/follow`     |  O   | 팔로우 취소                                                                                                                                                                                                                                                                                                              |
| F1311   | `GET`    | `/api/members/me/follows`            |  O   | 내 팔로워 / 팔로잉 목록 조회 (`?type=following\|follower&page=0&size=20`, `size` 최대 100) → `{ type, followingCount, followerCount, members: PageResponse<{ memberId, nickname, schoolLevel, grade, followedByMe, followedAt }> }`. 최근 팔로우 순, 탈퇴 회원 제외 |
| F1311   | `GET`    | `/api/members/{memberId}/follows`    |  X   | 다른 회원의 팔로워 / 팔로잉 목록 조회 (쿼리 · 응답은 위와 같음). 비로그인도 조회 가능하며 각 회원의 `followedByMe`는 **로그인한 나** 기준(비로그인이면 `false`). 대상 회원이 없거나 탈퇴했으면 `404` |
| F1311   | `DELETE` | `/api/members/me/followers/{followerId}` |  O   | 팔로워 삭제 — 나를 팔로우한 회원을 내 팔로워에서 뺌. 팔로우 관계가 없으면 `404` (`FOLLOW_NOT_FOUND`) |

> **아이디(`loginId`)**: 이메일 대신 로그인에 쓸 수 있는 값입니다. 규칙은 영문 소문자로 시작, 영문 소문자 · 숫자 · 밑줄(`_`), 4~20자 (`^[a-z][a-z0-9_]{3,19}$`)이며 이메일 · 비밀번호 가입에서는 필수입니다. 중복이면 가입이 `409`(`data.field = "loginId"`)로 실패합니다. 로그인할 때는 대문자로 입력해도 소문자로 바꿔 찾습니다. Google로 가입한 회원과 아이디 도입 전에 가입한 회원은 아이디가 없습니다(`member.loginId = null`). 아이디 도입 전에 가입한 회원은 이메일로 로그인한 뒤 `PUT /api/members/me/login-id`로 한 번만 아이디를 정할 수 있고, Google 가입 회원은 비밀번호가 없어 아이디를 정할 수 없습니다. 한 번 정한 아이디는 바꿀 수 없습니다. 로그인 실패는 이메일 · 아이디 어느 쪽이든 같은 `401` 메시지("아이디(이메일) 또는 비밀번호가 일치하지 않습니다.")로 답합니다.
>
> **탈퇴한 계정 복구**: 탈퇴는 상태만 `INACTIVE`로 바꾸므로, 복구하면 상태만 `ACTIVE`로 되돌려 닉네임 · 학습 기록 · 글 · 팔로우가 그대로 돌아옵니다. 이메일 · 비밀번호 계정은 로그인(`POST /api/auth/login`)에서 비밀번호까지 맞았을 때만 `403`("탈퇴한 계정입니다. 계정을 복구하면 다시 이용할 수 있습니다.")으로 알려 주고(비밀번호가 틀리면 일반 로그인 실패와 같은 `401`), 사용자가 동의하면 `POST /api/auth/restore/send-code`로 가입한 이메일에 인증번호를 보내고, 그 번호와 함께 `POST /api/auth/restore`를 호출합니다. Google 계정도 같은 방식으로 아래의 `withdrawn: true` → `POST /api/auth/google/restore`를 씁니다. 탈퇴한 계정의 이메일 · 아이디 · 닉네임은 계속 사용 중으로 남아 새로 가입할 수 없습니다(복구만 가능). 복구에 대기 기간 · 횟수 제한은 없습니다.
>
> **이메일 인증번호**: 회원가입(이메일 · 비밀번호)과 탈퇴 계정 복구(이메일 · 비밀번호, Google 모두) 때 6자리 숫자 인증번호를 메일로 보냅니다. 유효 5분, 같은 이메일 · 용도로는 1분에 한 번만 보낼 수 있고(`429`, 메시지에 남은 초), 새로 받으면 이전 번호는 무효입니다. 5회 틀리면 그 번호는 무효가 되어 다시 받아야 합니다. 서버는 번호 원문을 저장하지 않고 SHA-256 해시만 `email_verification` 테이블에 저장합니다. 회원가입 인증은 확인 후 30분 동안 유효하며, 가입이 끝나면 지웁니다. Google 가입(Google이 이메일을 확인해 줌)과 이 기능 도입 전에 가입한 회원은 인증하지 않습니다. 메일은 `spring.mail.*`(SMTP)로 보내며, `spring.mail.host`를 설정하지 않으면 인증번호 API가 `503`으로 답합니다.
>
> **Google 로그인**: 백엔드가 Google 공개키로 ID 토큰의 서명 · 발급자 · 대상(`app.google.client-id`) · 만료를 검증합니다. 회원은 Google 계정 고유 ID(`member.provider = 'GOOGLE'`, `provider_id`)로 찾습니다. 오류: 토큰 검증 실패 `401`, 클라이언트 ID 미설정 `503`, Google 공개키 조회 실패 `502`, Google이 이메일을 확인하지 않은 계정 `400`, 같은 이메일로 이미 이메일 · 비밀번호 가입한 계정 `409`(자동 연결하지 않음), 같은 이메일의 탈퇴한 이메일 · 비밀번호 계정 `409` + `data.code = "WITHDRAWN_PASSWORD_ACCOUNT"`("이 이메일로 가입했다가 탈퇴한 계정이 있습니다. 이메일과 비밀번호로 로그인하면 계정을 복구할 수 있습니다." — Google이 이메일 소유를 확인해 준 경우라 탈퇴 사실을 알려 줌, 로그인 · 가입 모두 같음). 프론트는 이 오류면 "이메일로 로그인해서 복구하기" 버튼으로 이메일을 채운 로그인 화면으로 보내고, 로그인의 `403` → 복구 흐름을 그대로 씁니다. 탈퇴한 Google 계정은 오류가 아니라 `withdrawn: true`로 답하며, 사용자가 복구에 동의하면 `POST /api/auth/google/restore/send-code`로 가입한 이메일에 인증번호를 보내고 `POST /api/auth/google/restore`로 다시 활성화합니다(상태만 `ACTIVE`로 되돌리므로 닉네임 · 학습 기록 · 글 · 팔로우가 그대로 돌아옴). Google로 가입한 회원은 비밀번호가 없어 `/api/auth/login`은 `401`, 비밀번호 변경은 `400`입니다. 회원 응답(`member`)의 `provider`는 `LOCAL` 또는 `GOOGLE`입니다.
>
> **검증 규칙**: 비밀번호(`password`, `newPassword`)는 8~64자 · UTF-8 72바이트 이하(한글 1자 = 3바이트) · 공백만 / 앞뒤 공백 불가(NBSP 등 유니코드 공백 포함) → 위반 시 `400`. 72바이트를 넘으면 "비밀번호가 너무 깁니다. 한글·이모지를 줄이거나 더 짧게 입력해 주세요." 빈 비밀번호는 가입 시 "비밀번호를 입력해 주세요.", 수정 시 `newPassword: ""`는 "새 비밀번호를 입력해 주세요." (`400`). `newPassword`를 보내면 반드시 변경을 시도하고, `currentPassword`만 보내면 "새 비밀번호를 입력해 주세요." (`400`). 닉네임 `탈퇴한 회원`은 예약어로 가입 · 수정 불가 (`400`) — 공백 · 보이지 않는 문자(U+200B~U+200D, U+FEFF)를 지운 값으로 비교하므로 `탈퇴한회원` 같은 변형도 막습니다. 가입 시 `termsAgreed`(이용약관 · 개인정보 수집 동의)는 `true`여야 하며, 없거나 `false`면 `400` — 동의 여부만 검증하고 저장하지는 않습니다. `grade`는 30자 이하 문자열이며 화면 선택지는 `1학년`~`4학년`, `졸업/기타`입니다.

---

## 📚 3. 문제 은행, 3분 진단 & 개념 트레일 — 담당: 최경환

### 3-1. 문제 은행 · 구멍 지도 · 3분 진단

| Method | Endpoint                              | 인증 | 설명                                                                                                                                     |
| :----- | :------------------------------------ | :--: | :--------------------------------------------------------------------------------------------------------------------------------------- |
| `GET`  | `/api/problems`                       |  X   | 문제 목록 필터 조회 + 페이징<br>Query: `?school=&grade=&category=&difficulty=&problemType=&conceptId=&keyword=&page=0&size=20`           |
| `GET`  | `/api/problems/filters`               |  X   | 문제 필터 선택지 메타데이터 (`schools`, `categories`, `difficulties`, `problemTypes`)                                                    |
| `GET`  | `/api/problems/diagnostic`            | 선택 | **3분 빠른 개념 진단 (5문항)**: `?school=` 또는 로그인 회원 학교급 기준으로 영역별 5문항 추출                                            |
| `GET`  | `/api/problems/{problemId}`           |  X   | 문제 상세 조회 (`?includeAnswer=false` 기본 — 제출 전 정답/모범 해설 숨김)                                                               |
| `GET`  | `/api/problems/{problemId}/concepts`  | 선택 | **선수 개념 구멍 지도**: 핵심 개념(`depth=0`)~선수 개념(`depth=1~3`) 트리 + 로그인 시 회원의 개념별 풀이/정답 수 및 `masteryStatus` 반환 |
| `GET`  | `/api/problems/{problemId}/recommend` | 선택 | **쌍둥이 문제**(동일 `concept_id`) & **징검다리 문제**(선수 개념 쉬운 문항) 추천                                                         |

### 3-2. 코드트리식 단계별 개념 트레일

| Method | Endpoint                        | 인증 | 설명                                                                                                                                                  |
| :----- | :------------------------------ | :--: | :---------------------------------------------------------------------------------------------------------------------------------------------------- |
| `GET`  | `/api/trails`                   |  O   | 영역별 개념 트레일 목록 (`?school=` 선택) — 정복률(`progressRate`), 추천 여부(`recommended`), 다음 도전 개념(`nextConceptId`, `nextConceptName`) 포함 |
| `GET`  | `/api/trails/detail`            |  O   | **특정 영역 개념 트레일 로드맵 상세 (권장)**: Query `?category=&school=` — 슬래시(`/`) 포함 영역명(`고등심화(대수/미적분)` 등)도 안전하게 조회        |
| `GET`  | `/api/trails/{category}`        |  O   | 특정 영역 개념 트레일 로드맵 상세 (Path 방식, `?school=` 선택)                                                                                        |
| `GET`  | `/api/trails/nodes/{conceptId}` |  O   | 개념 노드 상세 (`?school=` 선택) — 개념 설명, 직계 선수/후속 개념, 난이도(`하→중→상`)순 연습 문제 및 내 풀이/정답 완료 여부 반환                      |

---

## 📝 4. 일일 학습 기록, 자동 채점, 오답 클리닉 & 대시보드 (`F1301 ~ F1305`) — 담당: 최경환

### 4-1. 학습 기록 · 자동 채점 (`F1301 ~ F1304`)

| 기능 ID | Method   | Endpoint                            | 인증 | 설명                                                                                                                                                                                                                                                                                                                                                                                                             |
| :------ | :------- | :---------------------------------- | :--: | :--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| F1302   | `GET`    | `/api/study-logs`                   |  O   | 내 학습 세션 목록 조회 (`?fromDate=YYYY-MM-DD&toDate=YYYY-MM-DD`)                                                                                                                                                                                                                                                                                                                                                |
| F1302   | `GET`    | `/api/study-logs/{logId}`           |  O   | 특정 학습 세션 상세 + 소속 문제 풀이 목록 조회                                                                                                                                                                                                                                                                                                                                                                   |
| F1301   | `POST`   | `/api/study-logs`                   |  O   | 일일 학습 세션 생성 (`studyDate`, `title`, `memo`) → `{ logId }`                                                                                                                                                                                                                                                                                                                                                 |
| F1303   | `PUT`    | `/api/study-logs/{logId}`           |  O   | 학습 세션 수정 (`studyDate`, `title`, `memo` 모두 수정 허용)                                                                                                                                                                                                                                                                                                                                                     |
| F1304   | `DELETE` | `/api/study-logs/{logId}`           |  O   | 학습 세션 삭제 (`CASCADE`로 하위 풀이 내역 함께 삭제)                                                                                                                                                                                                                                                                                                                                                            |
| F1301   | `POST`   | `/api/study-logs/submit`            |  O   | **문제 답안 제출 & 자동 채점**<br>Body: `{ "logId": null, "problemId": 2, "submittedAnswer": "④", "solvedSeconds": 45, "addToWrongNote": true }`<br>• `logId` 생략 시 오늘 날짜 **일반 학습 세션** 자동 생성·연결 (`3분 개념 진단` 세션과 분리 유지)<br>• **오답일 때만** 오답노트 자동 등록 (`addToWrongNote=false`이면 미등록)<br>• 진행 중인 관련 챌린지 달성 수치(`current_count`/`progress_rate`) 자동 증가 |
| F1301   | `POST`   | `/api/study-logs/diagnostic-submit` |  O   | **3분 개념 진단 일괄 제출**<br>Body: `{ "items": [{ "problemId": 1, "submittedAnswer": "②", "solvedSeconds": 30 }, ...] }`<br>→ 5문항 일괄 채점, 독립 진단 세션 생성, 영역별 정답률 및 `weakestCategory` 반환                                                                                                                                                                                                    |

> **자동 채점 정규화 규칙 (`AnswerGrader`)**:
>
> - 객관식 원문자(`①~⑤`) 정답에 숫자(`1~5`, `1번~5번`) 입력 허용
> - LaTeX 구분자(`$`, `\(...\)`), 공백 명령(`\quad`, `\,` 등), `\text{...}` 래퍼 자동 제거 및 `\frac{a}{b}` ↔ `a/b` ↔ 소수 수치 동치 판정
> - 연립방정식 해 순서 무관 비교 (`x=2, y=1` ↔ `y=1, x=2`)
> - 수학적 동의어 인정 (`부정` ↔ `해는 무수히 많다.` / `불능` ↔ `해는 없다.`)

### 4-2. 오답 클리닉 & 쌍둥이 극복 졸업 인증 (`F1302 ~ F1304`)

| 기능 ID | Method   | Endpoint                             | 인증 | 설명                                                                                                                                                                                 |
| :------ | :------- | :----------------------------------- | :--: | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| F1302   | `GET`    | `/api/wrong-notes`                   |  O   | 내 오답노트 목록 조회 (`?resolved=false&wrongReason=개념부족&category=...&page=0&size=20`)                                                                                           |
| F1302   | `GET`    | `/api/wrong-notes/{detailId}`        |  O   | **오답 클리닉 처방전 상세**: 오답 정보 + 선수 개념 구멍 지도 + 징검다리 문제 + 쌍둥이 문제 통합 반환                                                                                 |
| F1303   | `PATCH`  | `/api/wrong-notes/{detailId}`        |  O   | 오답 원인(`개념부족`/`계산실수`/`문제오독`/`시간부족`), 메모(`wrongMemo`), 극복 여부(`resolved`) 수정                                                                                |
| F1304   | `DELETE` | `/api/wrong-notes/{detailId}`        |  O   | 오답노트 제외 (`is_wrong_note = 0` 처리)                                                                                                                                             |
| F1303   | `POST`   | `/api/wrong-notes/{detailId}/verify` |  O   | **쌍둥이 문제 극복 졸업 인증**<br>Body: `{ "twinProblemId": 4, "submittedAnswer": "2", "solvedSeconds": 60 }`<br>→ 동일 개념 쌍둥이 문제 정답 시 원 오답 자동 `resolved = true` 전환 |

### 4-3. 입체 대시보드 (`F1305`)

| 기능 ID | Method | Endpoint                       | 인증 | 설명                                                                                                                                           |
| :------ | :----- | :----------------------------- | :--: | :--------------------------------------------------------------------------------------------------------------------------------------------- |
| F1305   | `GET`  | `/api/dashboard/overview`      |  O   | **대시보드 통합 조회**: 요약 · 영역 밸런스(정답률 vs Vision 점수 & 진단 태그) · 취약 개념 TOP 5(뿌리 선수 개념 포함) · 최근 7일 추이 일괄 반환 |
| F1305   | `GET`  | `/api/dashboard/summary`       |  O   | 누적 풀이/정답률, 오늘 목표 달성률, 연속 학습일(Streak), 미극복/극복 오답 수, Vision 평균 부분점수                                             |
| F1305   | `GET`  | `/api/dashboard/categories`    |  O   | 수학 영역별 밸런스 및 진단 태그 (`개념 이해 양호 · 계산 실수 교정 우선` 등)                                                                    |
| F1305   | `GET`  | `/api/dashboard/weak-concepts` |  O   | 반복 오답 개념 TOP 5 및 각 개념의 뿌리 선수 개념 요약                                                                                          |

---

## 🏆 5. 학습 습관 챌린지 (`F1312 ~ F1313`) — 담당: 김영효

| 기능 ID | Method   | Endpoint                                 | 인증 | 설명                                                                                                |
| :------ | :------- | :--------------------------------------- | :--: | :-------------------------------------------------------------------------------------------------- |
| F1312   | `POST`   | `/api/challenges`                        |  O   | 챌린지 개설 (`title`, `description`, `category`, `targetCount`, `imageUrl`, `startDate`, `endDate`) |
| F1312   | `GET`    | `/api/challenges`                        |  X   | 챌린지 목록 조회 (`?status=ongoing\|upcoming\|ended&category=...`)                                  |
| F1312   | `GET`    | `/api/challenges/{challengeId}`          |  X   | 챌린지 상세 및 참여자 랭킹/달성률 목록 조회                                                         |
| F1312   | `DELETE` | `/api/challenges/{challengeId}`          |  O   | 챌린지 삭제 (개설자 본인만 가능)                                                                    |
| F1313   | `POST`   | `/api/challenges/{challengeId}/join`     |  O   | 챌린지 참여 신청                                                                                    |
| F1313   | `PATCH`  | `/api/challenges/{challengeId}/progress` |  O   | 챌린지 달성 수치 갱신 (`currentCount` 증가, `progressRate` 자동 계산, 목표 도달 시 `COMPLETED`)     |
| F1313   | `DELETE` | `/api/challenges/{challengeId}/leave`    |  O   | 챌린지 참여 취소                                                                                    |

---

## 💬 6. 수학 질문방 & 풀이 공유 커뮤니티 (`F1314 ~ F1315`) — 담당: 김영효

| 기능 ID | Method   | Endpoint                         | 인증 | 설명                                                                                              |
| :------ | :------- | :------------------------------- | :--: | :------------------------------------------------------------------------------------------------ |
| F1314   | `GET`    | `/api/boards`                    |  X   | 게시글 목록 조회 (`?boardType=QUESTION\|SOLUTION\|FREE&problemId=...&keyword=...&following=true&page=0&size=20`). `following=true`면 내가 팔로우한 (활성) 회원의 글만 — 로그인 필요(비로그인이면 `401`), 다른 조건과 함께 사용 가능 |
| F1314   | `GET`    | `/api/boards/{boardId}`          |  X   | 게시글 상세 조회 (조회수 +1, 태그된 `problemId` 요약 정보 및 댓글 목록 포함). `writerFollowedByMe`: 내가 작성자를 팔로우 중인지 (비로그인 · 내 글 · 탈퇴한 작성자면 `false`) |
| F1314   | `POST`   | `/api/boards`                    |  O   | 게시글 작성 (`boardType`, `problemId`(선택), `title`, `content`)                                  |
| F1314   | `PUT`    | `/api/boards/{boardId}`          |  O   | 게시글 수정 (작성자 본인)                                                                         |
| F1314   | `DELETE` | `/api/boards/{boardId}`          |  O   | 게시글 삭제 (작성자 본인)                                                                         |
| F1315   | `GET`    | `/api/boards/{boardId}/comments` |  X   | 특정 게시글의 댓글 목록 조회                                                                      |
| F1315   | `POST`   | `/api/boards/{boardId}/comments` |  O   | 댓글 작성 (`content`)                                                                             |
| F1315   | `PUT`    | `/api/comments/{commentId}`      |  O   | 댓글 수정 (작성자 본인)                                                                           |
| F1315   | `DELETE` | `/api/comments/{commentId}`      |  O   | 댓글 삭제 (작성자 본인)                                                                           |

> **작성자 필드**: 게시글 · 댓글의 `writer`는 `{ memberId, nickname, withdrawn }`입니다. 탈퇴한 회원이면 `withdrawn: true`, `nickname`은 표시용 `"탈퇴한 회원"` — 탈퇴 여부는 닉네임이 아니라 `withdrawn`으로 판단합니다.

---

## 🤖 7. AI 심화 기능 (`F1316 ~ F1317`) — 담당: 최경환

### 7-1. Spring Boot 외부 API (프론트엔드가 호출 → FastAPI 연동 + DB 저장)

| Method | Endpoint                             | 인증 | 설명 및 DB 저장 대상                                                                                                                                                                                                                                                                                                                          |
| :----- | :----------------------------------- | :--: | :-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `POST` | `/api/ai/tutor`                      |  O   | **선수 개념 역추적 RAG 튜터 진단**<br>Body: `{ "problemId": 2, "detailId": 9, "submittedAnswer": "3", "studentQuestion": "..." }`<br>→ FastAPI 호출 후 `ai_coaching_log` (`RAG_TUTOR`) 저장 및 반환                                                                                                                                           |
| `POST` | `/api/ai/vision-grade`               |  O   | **손글씨 풀이 노트 Vision 채점 & 단계별 첨삭** (`multipart/form-data`)<br>Form/Query: `problemId`, `image`(서버 ≤10MB · 프론트에서 모바일 25MB 촬영본을 2000px 이하로 자동 리사이즈/회전/압축 후 전송), `detailId`(선택), `submittedAnswer`(선택)<br>→ FastAPI 호출 후 `ai_coaching_log` (`VISION_GRADING`, `partialScore` 포함) 저장 및 반환 |
| `GET`  | `/api/ai/coaching-logs`              |  O   | 내 AI 튜터·Vision 채점 이력 페이징 목록 (`?problemId=&coachingType=RAG_TUTOR\|VISION_GRADING&page=0&size=20`)                                                                                                                                                                                                                                 |
| `GET`  | `/api/ai/coaching-logs/{coachingId}` |  O   | AI 코칭·Vision 채점 이력 단건 상세 조회                                                                                                                                                                                                                                                                                                       |
| `POST` | `/api/ai/reports/weekly`             |  O   | **AI 주간 메타인지 리포트 생성** (`{ "days": 7 }`, 1~30일) → `ai_weekly_report` 저장(`UPSERT`) 및 반환                                                                                                                                                                                                                                        |
| `GET`  | `/api/ai/reports/weekly`             |  O   | 내 주간 메타인지 리포트 아카이브 목록 조회                                                                                                                                                                                                                                                                                                    |
| `GET`  | `/api/ai/reports/weekly/{reportId}`  |  O   | 주간 메타인지 리포트 단건 상세 조회                                                                                                                                                                                                                                                                                                           |

### 7-2. Python FastAPI 내부 API (`http://localhost:8000`, `v0.2.2`)

| Method | FastAPI Endpoint                 | Content-Type          | Request                                                                    | Response 핵심 필드                                                                                                                             |
| :----- | :------------------------------- | :-------------------- | :------------------------------------------------------------------------- | :--------------------------------------------------------------------------------------------------------------------------------------------- |
| `GET`  | `/health`                        | -                     | -                                                                          | `status`, `service`, `version` (`0.2.2`)                                                                                                       |
| `GET`  | `/api/ai/recommend/{problem_id}` | -                     | Path: `problem_id`                                                         | `core_concept`, `prerequisite_tree[]`, `twin_problems[]`, `stepping_stone_problems[]`                                                          |
| `POST` | `/api/ai/tutor/diagnose`         | `application/json`    | `{ "problem_id": 2, "submitted_answer": "3", "student_question": "..." }`  | `used_model`, `traced_concept_ids[]`, `prerequisite_tree[]`, `ai_feedback`                                                                     |
| `POST` | `/api/ai/vision/grade`           | `multipart/form-data` | Form: `problem_id`, `image`(jpg/png/webp, ≤10MB), `submitted_answer`(선택) | `used_model`, `traced_concept_ids[]`, `ocr_extracted_text`, `is_correct`, `partial_score`, `error_step`, `ai_feedback`                         |
| `POST` | `/api/ai/report/weekly`          | `application/json`    | `{ "member_id": 1, "days": 7 }`                                            | `used_model`, `week_start_date`, `week_end_date`, `weak_category`, `root_concept_id`, `root_concept_name`, `summary_json`, `ai_report_content` |

> **AI 모델 & 품질 가드레일 (`v0.2.2`)**:
>
> - **GMS 텍스트 (`gpt-5-mini`)**: OpenAI Chat Completions 경로(추론 모델 파라미터 호환 처리)로 동작하며, 독립 검산 우선 · 정답 억지 끼워맞춤 금지 · 결손 문항 정직 안내 · 대학수학 무관 개념 배제 가드레일을 적용합니다.
> - **GMS Vision (`gemini-3.5-flash`)**: `httpx` 기반 GMS Gemini `generateContent` REST 경로 + `temperature=0.0`으로 고정하여, 모범 해설 복사 금지 · 첨자/숫자 정밀 OCR · 줄 단위 독립 검산 · JSON/LaTeX 이스케이프 자동 복구를 수행합니다.
