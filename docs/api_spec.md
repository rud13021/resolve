# 📡 Re:Solve 전체 REST API 명세서 (`v1.7`)

> **문서 목적**: Frontend(`Vue 3`), Backend(`Spring Boot + MyBatis`), AI Server(`Python FastAPI`) 간 실제 구현 기준 통신 계약서입니다.  
> **관련 문서**: `docs/db_design_guide.md` (`v2.5`), `docs/schema.sql`, `docs/data_pipeline_guide.md` (`v2.4`), `docs/ai_utilization_guide.md` (`v1.2`), `docs/design/community_image.md`

---

## ⚙️ 1. 서버 포트 및 공통 규칙

| 서버          | 기술 스택                                                                                               | 로컬 Base URL           | 담당                 |
| :------------ | :------------------------------------------------------------------------------------------------------ | :---------------------- | :------------------- |
| **Frontend**  | Vue 3 + Pinia + Vue Router + KaTeX + Toss Payments SDK v2 (Mobile-First)                                | `http://localhost:5173` | 김영효 / 최경환 분담 |
| **Backend**   | Spring Boot + MyBatis + JWT + Toss Payments REST API                                                    | `http://localhost:8080` | 김영효 / 최경환 분담 |
| **AI Server** | Python FastAPI (`v0.2.3` · 3중 폴백: GMS `gpt-5.4-mini`/`gemini-3.5-flash` → 공용 Gateway → Gemini API) | `http://localhost:8000` | 최경환               |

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

  // 실패 (400 / 401 / 402 / 403 / 404 / 409 / 413 / 429 / 500 / 502)
  { "success": false, "data": null, "message": "오류 사유 메시지" }

  // 실패 — 특정 입력 필드의 오류 (검증 실패 400 · 중복 409 등)
  { "success": false, "data": { "field": "email" }, "message": "이미 가입된 이메일입니다." }

  // 실패 — 같은 상태 코드의 다른 오류와 코드로 구분해야 하는 경우 (일부 오류만)
  { "success": false, "data": { "code": "WITHDRAWN_PASSWORD_ACCOUNT" }, "message": "이 이메일로 가입했다가 탈퇴한 계정이 있습니다. ..." }

  // 실패 — 코드에 사유를 덧붙이는 경우 (정지된 계정의 로그인 · 복구, 본인 확인이 끝난 뒤에만)
  { "success": false, "data": { "code": "SUSPENDED_ACCOUNT", "reason": "욕설 게시글 반복" }, "message": "이용이 정지된 계정입니다." }
  ```

  - `data.field`는 오류가 난 요청 필드 이름입니다. 프론트는 이 값으로 해당 입력란 아래에 메시지를 표시합니다.
  - `data.code`는 오류 코드 이름(`ErrorCode`)입니다. 메시지가 아니라 코드로 오류를 구분해야 하는 화면이 있는 오류만 내려 주며(`ErrorCode`의 네 번째 인자 `codeExposed = true`), 현재는 `WITHDRAWN_PASSWORD_ACCOUNT`, `WITHDRAWN_MEMBER`, `SUSPENDED_ACCOUNT`, `AI_QUOTA_EXCEEDED`, `CHALLENGE_HAS_CONTRIBUTIONS`, `ALREADY_LIKED`, `LIKE_NOT_FOUND`, `IMAGE_UPLOAD_LIMIT_EXCEEDED`입니다.
  - `data.reason`은 오류에 덧붙이는 사유입니다. 현재는 `SUSPENDED_ACCOUNT`의 정지 사유뿐이며, 로그인 · 계정 복구에서 비밀번호가 맞았거나 Google이 본인을 확인한 뒤에만 들어갑니다. JWT 필터가 내는 `SUSPENDED_ACCOUNT`에는 없습니다.
  - `field`, `code`, `reason`이 모두 없으면 `data`는 `null`입니다.
  - 백엔드에서 필드를 지정하는 방법: `@Valid` 검증 실패는 자동으로 들어가고, 그 밖에는 `ErrorCode`의 세 번째 인자 또는 `new BusinessException(errorCode, message, field)`로 지정합니다.

- **페이징 응답 포맷 (`PageResponse`)**:
  ```json
  { "content": [ ... ], "page": 0, "size": 20, "totalElements": 100, "totalPages": 5, "hasNext": true }
  ```
- **주의사항**: `math_problems.question_text`, `solution`, `aiFeedback` 및 일부 `conceptName`/`correctAnswer`에는 **LaTeX(`$...$`, `$$...$$`, `\[...\]`) 및 HTML `<table>`**이 포함됩니다.

---

## 👤 2. 회원 관리 & 팔로우 (`F1306 ~ F1311`) — 담당: 김영효

| 기능 ID | Method   | Endpoint                                 | 인증 | 설명                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                  |
| :------ | :------- | :--------------------------------------- | :--: | :-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| F1306   | `GET`    | `/api/auth/check-email`                  |  X   | 이메일 중복 확인 (`?email=`) → `{ available }`. 형식이 틀리면 `400`. ※ 가입 여부가 드러나는 API입니다 (가입 `409`도 동일). 호출 횟수 제한은 두지 않았습니다                                                                                                                                                                                                                                                                                                                                                           |
| F1306   | `GET`    | `/api/auth/check-login-id`               |  X   | 아이디 중복 확인 (`?loginId=`) → `{ available }`. 아이디 규칙에 맞지 않으면 `400` (`data.field = "loginId"`)                                                                                                                                                                                                                                                                                                                                                                                                          |
| F1306   | `GET`    | `/api/auth/check-nickname`               |  X   | 닉네임 중복 확인 (`?nickname=`) → `{ available }`. 예약어는 `false`, 2~20자가 아니면 `400`. 로그인 상태면 본인의 현재 닉네임은 `true`                                                                                                                                                                                                                                                                                                                                                                                 |
| F1306   | `POST`   | `/api/auth/email/send-code`              |  X   | 회원가입 인증번호 받기 (`email`) → `{ email, expiresIn: 300, resendIn: 60 }`. 입력한 이메일로 6자리 인증번호를 보냄. 이미 가입한 이메일 `409`(`data.field = "email"`), 1분 안에 다시 요청 `429`, 메일 설정 전 `503`, 발송 실패 `502`                                                                                                                                                                                                                                                                                  |
| F1306   | `POST`   | `/api/auth/email/verify-code`            |  X   | 회원가입 인증번호 확인 (`email`, `code`) → 성공 시 `data: null`. 틀림 · 만료 · 5회 초과 · 받은 적 없음은 `400`(`data.field = "code"`)                                                                                                                                                                                                                                                                                                                                                                                 |
| F1306   | `POST`   | `/api/auth/signup`                       |  X   | 회원가입 (`email`, `loginId`, `password`, `name`, `nickname`, `schoolLevel`, `grade`, `targetLevel`, `dailyGoalCount`, `termsAgreed`). 30분 안에 이메일 인증을 마친 이메일만 가입 가능, 아니면 `400`("이메일 인증을 완료해 주세요.", `data.field = "code"`)                                                                                                                                                                                                                                                           |
| F1310   | `POST`   | `/api/auth/login`                        |  X   | 로그인 (`identifier`, `password`) → JWT `accessToken` + 회원 요약 반환. `identifier`는 이메일 또는 아이디 (`@`가 있으면 이메일로 봄). 예전 형식인 `email` 필드도 받음. 비밀번호는 맞지만 탈퇴한 계정이면 `403` (로그인되지 않음)                                                                                                                                                                                                                                                                                      |
| F1310   | `POST`   | `/api/auth/restore/send-code`            |  X   | 탈퇴한 이메일 · 비밀번호 계정 복구 인증번호 받기 (`identifier`, `password` — 로그인과 같은 본문) → `{ email, expiresIn, resendIn }`. 가입한 이메일로 보내며 `email`은 가린 주소(예: `us***@gmail.com`). 아이디(이메일) · 비밀번호가 틀리면 `401`, 탈퇴하지 않은 계정 `409`, 1분 안에 다시 요청 `429`, 메일 설정 전 `503`                                                                                                                                                                                              |
| F1310   | `POST`   | `/api/auth/restore`                      |  X   | 탈퇴한 이메일 · 비밀번호 계정 복구 (`identifier`, `password`, `code`) → 인증번호를 확인한 뒤 계정을 다시 활성화하고 로그인과 같은 응답. 아이디(이메일) · 비밀번호가 틀리면 `401`, 인증번호 오류 `400`(`data.field = "code"`), 이미 활성인 계정이면 인증번호 확인 없이 그대로 로그인                                                                                                                                                                                                                                   |
| F1310   | `POST`   | `/api/auth/google`                       |  X   | Google 로그인 (`idToken` = Google 버튼이 돌려준 credential). 가입한 계정 → `{ registered: true, login: { accessToken, tokenType, expiresIn, member } }`, 처음 온 계정 → `{ registered: false, profile: { email, name } }`, 탈퇴한 계정 → `{ registered: false, withdrawn: true, profile }` (로그인되지 않음)                                                                                                                                                                                                          |
| F1306   | `POST`   | `/api/auth/google/signup`                |  X   | Google 계정으로 회원가입 (`idToken`, `name`, `nickname`, `schoolLevel`, `grade`, `targetLevel`, `dailyGoalCount`, `termsAgreed`) → `201`, 로그인과 같은 응답. 이메일은 `idToken`에서 가져오고 비밀번호는 없음                                                                                                                                                                                                                                                                                                         |
| F1310   | `POST`   | `/api/auth/google/restore/send-code`     |  X   | 탈퇴한 Google 계정 복구 인증번호 받기 (`idToken`) → `{ email, expiresIn, resendIn }`. 가입한 이메일로 보내며 `email`은 가린 주소. 가입한 적 없는 Google 계정 `404`, 탈퇴하지 않은 계정 `409`, 1분 안에 다시 요청 `429`, 메일 설정 전 `503`                                                                                                                                                                                                                                                                            |
| F1310   | `POST`   | `/api/auth/google/restore`               |  X   | 탈퇴한 Google 계정 복구 (`idToken`, `code`) → 인증번호를 확인한 뒤 계정을 다시 활성화하고 로그인과 같은 응답. 인증번호 오류 `400`(`data.field = "code"`), 가입한 적 없는 Google 계정 `404`, 이미 활성인 계정이면 인증번호 확인 없이 그대로 로그인                                                                                                                                                                                                                                                                     |
| F1310   | `POST`   | `/api/auth/logout`                       |  O   | 로그아웃 (클라이언트 토큰 폐기 / 서버 블랙리스트 선택)                                                                                                                                                                                                                                                                                                                                                                                                                                                                |
| F1307   | `GET`    | `/api/members/me`                        |  O   | 내 프로필 및 학습 목표 조회                                                                                                                                                                                                                                                                                                                                                                                                                                                                                           |
| F1307   | `GET`    | `/api/members/{memberId}`                | 선택 | 회원 공개 프로필 조회 → `{ memberId, nickname, schoolLevel, grade, targetLevel, followingCount, followerCount, followedByMe, followsMe, me }`. `followedByMe`: 내가 이 회원을 팔로우 중인지, `followsMe`: 이 회원이 나를 팔로우 중인지(둘 다 `true`면 맞팔로우). 비로그인 · 내 프로필이면 둘 다 `false`. 탈퇴했거나 없는 회원이면 `404`                                                                                                                                                                               |
| F1307   | `GET`    | `/api/members/search`                    | 선택 | 회원 검색 (`?keyword=&page=0&size=20`, `size` 최대 100) → `PageResponse<{ memberId, nickname, schoolLevel, grade, followerCount, followedByMe, followsMe }>`. 닉네임 부분 일치, 검색어는 앞뒤 공백을 뺀 2자 이상(아니면 `400`, `data.field = "keyword"`). `%` · `_`도 글자 그대로 찾음. 탈퇴 · 정지 회원은 나오지 않음. 정렬: 같은 닉네임 → 검색어로 시작 → 팔로워 많은 순                                                                                                                                            |
| F1308   | `PUT`    | `/api/members/me`                        |  O   | 내 정보 수정 (`nickname`, `schoolLevel`, `grade`, `targetLevel`, `dailyGoalCount`, 비밀번호 변경). 보낸 필드만 바꾸고 `null`(또는 보내지 않음)은 유지합니다. 선택 항목인 `grade` · `targetLevel`은 `""` 또는 공백만 보내면 값을 지우며(`NULL` 저장, 가입 때 비워 둔 것과 같음), 그 밖의 값은 앞뒤 공백을 빼고 저장합니다. 비밀번호만 바꾸는 요청(`currentPassword` · `newPassword`만 보냄)은 프로필을 바꾸지 않습니다.                                                                                                |
| F1308   | `PUT`    | `/api/members/me/login-id`               |  O   | 아이디 설정 (`loginId`) → 수정된 회원 정보. 아이디 없이 가입한 회원이 한 번만 정할 수 있음. 이미 아이디가 있으면 `409`, 다른 회원이 쓰는 아이디면 `409`, 규칙에 안 맞으면 `400` (모두 `data.field = "loginId"`), Google 가입 회원은 `400`                                                                                                                                                                                                                                                                             |
| F1309   | `DELETE` | `/api/members/me`                        |  O   | 회원 탈퇴 (Soft Delete: `member.status = 'INACTIVE'`). 탈퇴한 계정으로 다시 로그인하면 복구 흐름(F1310 `restore`)으로 이어지며, 가입한 이메일로 받은 인증번호를 확인하면 계정과 글 · 댓글이 다시 연결됩니다.                                                                                                                                                                                                                                                                                                          |
| F1311   | `POST`   | `/api/members/{targetId}/follow`         |  O   | 특정 회원 팔로우 추가                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 |
| F1311   | `DELETE` | `/api/members/{targetId}/follow`         |  O   | 팔로우 취소                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                           |
| F1311   | `GET`    | `/api/members/me/follows`                |  O   | 내 팔로워 / 팔로잉 목록 조회 (`?type=following\|follower&keyword=&page=0&size=20`, `size` 최대 100) → `{ type, followingCount, followerCount, members: PageResponse<{ memberId, nickname, schoolLevel, grade, followedByMe, followsMe, followedAt }> }`. 최근 팔로우 순, 탈퇴 회원 제외. `keyword`: 닉네임 부분 일치 검색 — `followingCount` · `followerCount`는 검색과 상관없는 전체 수, `members.totalElements`는 검색 결과 수. `followsMe`: 그 회원이 나를 팔로우 중인지 (`followedByMe`와 함께 `true`면 맞팔로우) |
| F1311   | `GET`    | `/api/members/{memberId}/follows`        |  X   | 다른 회원의 팔로워 / 팔로잉 목록 조회 (쿼리 · 응답은 위와 같음, `keyword` 포함). 비로그인도 조회 가능하며 각 회원의 `followedByMe` · `followsMe`는 **로그인한 나** 기준(비로그인이면 `false`). 대상 회원이 없거나 탈퇴했으면 `404`                                                                                                                                                                                                                                                                                    |
| F1311   | `DELETE` | `/api/members/me/followers/{followerId}` |  O   | 팔로워 삭제 — 나를 팔로우한 회원을 내 팔로워에서 뺌. 팔로우 관계가 없으면 `404` (`FOLLOW_NOT_FOUND`)                                                                                                                                                                                                                                                                                                                                                                                                                  |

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

| 기능 ID | Method   | Endpoint                            | 인증 | 설명                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |
| :------ | :------- | :---------------------------------- | :--: | :--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| F1302   | `GET`    | `/api/study-logs`                   |  O   | 내 학습 세션 목록 조회 (`?fromDate=YYYY-MM-DD&toDate=YYYY-MM-DD`) — 대시보드 16주 학습 잔디 집계에도 공용 활용                                                                                                                                                                                                                                                                                                                                                                     |
| F1302   | `GET`    | `/api/study-logs/{logId}`           |  O   | 특정 학습 세션 상세 + 소속 문제 풀이 목록 조회                                                                                                                                                                                                                                                                                                                                                                                                                                     |
| F1301   | `POST`   | `/api/study-logs`                   |  O   | 일일 학습 세션 생성 (`studyDate`, `title`, `memo`) → `{ logId }`                                                                                                                                                                                                                                                                                                                                                                                                                   |
| F1303   | `PUT`    | `/api/study-logs/{logId}`           |  O   | 학습 세션 수정 (`studyDate`, `title`, `memo` 모두 수정 허용)                                                                                                                                                                                                                                                                                                                                                                                                                       |
| F1304   | `DELETE` | `/api/study-logs/{logId}`           |  O   | 학습 세션 삭제 (`CASCADE`로 하위 풀이 내역 함께 삭제)                                                                                                                                                                                                                                                                                                                                                                                                                              |
| F1301   | `POST`   | `/api/study-logs/submit`            |  O   | **문제 답안 제출 & 자동 채점**<br>Body: `{ "logId": null, "problemId": 2, "submittedAnswer": "④", "solvedSeconds": 45, "addToWrongNote": true }`<br>• `logId` 생략 시 오늘 날짜 **일반 학습 세션** 자동 생성·연결 (`3분 개념 진단` 세션과 분리 유지)<br>• **오답일 때만** 오답노트 자동 등록 (`addToWrongNote=false`이면 미등록)<br>• 진행 중인 관련 챌린지 달성 수치(`current_count`/`progress_rate`) 자동 증가 — 이번 제출로 반영된 챌린지는 응답 `challengeUpdates`에 담김 (§5) |
| F1301   | `POST`   | `/api/study-logs/diagnostic-submit` |  O   | **3분 개념 진단 일괄 제출**<br>Body: `{ "items": [{ "problemId": 1, "submittedAnswer": "②", "solvedSeconds": 30 }, ...] }`<br>→ 5문항 일괄 채점, 독립 진단 세션 생성, 영역별 정답률 및 `weakestCategory` 반환                                                                                                                                                                                                                                                                      |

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

| 기능 ID | Method | Endpoint                          | 인증 | 설명                                                                                                                                           |
| :------ | :----- | :-------------------------------- | :--: | :--------------------------------------------------------------------------------------------------------------------------------------------- |
| F1305   | `GET`  | `/api/dashboard/overview`         |  O   | **대시보드 통합 조회**: 요약 · 영역 밸런스(정답률 vs Vision 점수 & 진단 태그) · 취약 개념 TOP 5(뿌리 선수 개념 포함) · 최근 7일 추이 일괄 반환 |
| F1305   | `GET`  | `/api/dashboard/summary`          |  O   | 누적 풀이/정답률, 오늘 목표 달성률, 연속 학습일(Streak), 미극복/극복 오답 수, Vision 평균 부분점수                                             |
| F1305   | `GET`  | `/api/dashboard/category-balance` |  O   | 수학 영역별 밸런스 및 진단 태그 (`개념 이해 양호 · 계산 실수 교정 우선` 등)                                                                    |
| F1305   | `GET`  | `/api/dashboard/weak-concepts`    |  O   | 반복 오답 개념 TOP 5 및 각 개념의 뿌리 선수 개념 요약                                                                                          |

> **대시보드 학습 잔디 & 45종 성취 뱃지 집계**: 프론트엔드 대시보드(`DashboardView.vue`)는 `GET /api/dashboard/overview`, `GET /api/study-logs?fromDate=&toDate=`, `GET /api/trails`, `GET /api/ai/coaching-logs?coachingType=RAG_TUTOR`, `GET /api/ai/reports/weekly`, `GET /api/payments/membership`, `GET /api/challenges?joined=true&myStatus=COMPLETED` 실데이터와 수학 아케이드 로컬 기록(`arcadeStorage.js`)을 조합해 최근 16주 학습 잔디와 **45종 성취·영역·챌린지·아케이드·`Re:Solve PRO` 뱃지** 및 학습자 칭호를 실시간 산출합니다.

---

## 🏆 5. 학습 습관 챌린지 (`F1312 ~ F1313`) — 담당: 김영효

| 기능 ID | Method   | Endpoint                                 | 인증 | 설명                                                                                                                                                                                                                                                                                                                                                                            |
| :------ | :------- | :--------------------------------------- | :--: | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| F1312   | `POST`   | `/api/challenges`                        |  O   | 챌린지 개설 (`title`, `description`, `category`, `targetCount`, `imageUrl`, `startDate`, `endDate`)                                                                                                                                                                                                                                                                             |
| F1312   | `GET`    | `/api/challenges`                        |  X   | 챌린지 목록 조회 (`?status=ongoing\|upcoming\|ended&category=...`)                                                                                                                                                                                                                                                                                                              |
| F1312   | `GET`    | `/api/challenges/{challengeId}`          |  X   | 챌린지 상세 및 참여자 랭킹/달성률 목록 조회                                                                                                                                                                                                                                                                                                                                     |
| F1312   | `DELETE` | `/api/challenges/{challengeId}`          |  O   | 챌린지 삭제 (개설자 본인만 가능)                                                                                                                                                                                                                                                                                                                                                |
| F1313   | `POST`   | `/api/challenges/{challengeId}/join`     |  O   | 챌린지 참여 신청                                                                                                                                                                                                                                                                                                                                                                |
| F1313   | `PATCH`  | `/api/challenges/{challengeId}/progress` |  O   | 챌린지 달성 수치 갱신 (`currentCount` 증가, `progressRate` 자동 계산, 목표 도달 시 `COMPLETED`). **요청 본문 없음 — 서버가 내 풀이 기록으로 다시 계산(멱등, 값은 줄지 않음)** → `{ challengeId, currentCount, targetCount, progressRate, status, displayStatus, completedAt, addedCount, newlyCompleted, tier, newTier }`. 참여하지 않았으면 `404`, 취소(`DROPPED`)했으면 `409` |
| F1313   | `DELETE` | `/api/challenges/{challengeId}/leave`    |  O   | 챌린지 참여 취소                                                                                                                                                                                                                                                                                                                                                                |

> **목표 유형 (`goalType`)**: 생략하면 `SOLVE_COUNT`.
>
> | goalType        | 인정 조건                                                                                      | 같은 것을 두 번 세지 않는 단위 |
> | --------------- | ---------------------------------------------------------------------------------------------- | ------------------------------ |
> | `SOLVE_COUNT`   | 대상 영역 문제 제출                                                                            | 문제                           |
> | `CORRECT_COUNT` | 대상 영역 문제 정답 제출                                                                       | 문제                           |
> | `STUDY_DAYS`    | 그날(KST) 서로 다른 문제 `dailyMin`개 이상 제출                                                | 날짜                           |
> | `WRONG_RESOLVE` | 오답노트 쌍둥이 극복 성공                                                                      | 오답                           |
> | `STREAK_SOLVE`  | 그날(KST) 서로 다른 문제 `dailyMin`개 이상 제출한 날이 **하루도 빠지지 않고 이어진 최장 일수** | 날짜                           |
>
> - 개설 추가 필드: `goalType`, `dailyMin`(`STUDY_DAYS` · `STREAK_SOLVE`만, 기본 1, 1 ~ 20), `maxParticipants`(생략 시 제한 없음). 응답 `201` `{ challengeId }`, 개설자는 자동으로 참여합니다.
> - `category`는 대상 영역 필터입니다. 생략 · 빈 값 · `"전체"`는 전체 영역입니다.
> - 집계 기간은 `max(startDate, 참여 · 재참여 시점)` ~ `endDate`(KST)이며, 참여를 취소한 동안의 풀이는 세지 않습니다.
> - `currentCount`는 `targetCount`를 넘지 않고, 도달하면 `COMPLETED`가 됩니다. 저장 상태는 `IN_PROGRESS` / `COMPLETED` / `DROPPED`이며, 기간이 끝났는데 `IN_PROGRESS`이면 응답의 `displayStatus`가 `FAILED`입니다.
> - 목록 추가 파라미터: `goalType`, `joined=true`(내가 참여한 챌린지, 로그인 필요), `myStatus=COMPLETED`, `page`, `size`. 공식 챌린지가 먼저 나옵니다.
> - 참여(`join`)는 `200` `{ participantId, status, currentCount, progressRate, rejoined }`입니다. 참여 취소(`leave`)는 진행도를 남기며(`{ status: "DROPPED", currentCount, progressRate }`), 종료 전이면 다시 참여할 수 있습니다(정원 재확인). 완주한 챌린지는 취소할 수 없습니다.
> - 삭제(`DELETE`)는 개설자만 할 수 있고, 다른 참여자의 기록이 있으면 `409` + `data.code = "CHALLENGE_HAS_CONTRIBUTIONS"`입니다.
> - 상한: 종료 전 챌린지는 3개까지 열 수 있고, 동시에 10개까지 참여할 수 있습니다(`409`). 기간은 최대 90일, 목표는 500(`WRONG_RESOLVE` 200, `STUDY_DAYS` · `STREAK_SOLVE`는 기간 일수)까지입니다.
> - **연속형 (`STREAK_SOLVE`)** (설계 §14-4): `currentCount`는 기간 안 최장 연속 일수라 끊겨도 줄지 않습니다. 상세 `myParticipation`에 `currentStreak`(오늘 또는 어제부터 거꾸로 이어진 일수, 오늘 아직 안 했다고 끊지 않음) · `bestStreak` · `streakAlive`(진행 중이고 이어지는 중)가 붙습니다. 다른 유형은 세 필드가 `null`입니다. 하루가 통째로 비면(참여 취소 기간 포함) 연속이 끊깁니다.
> - F1301 제출 · 쌍둥이 극복 인증 응답에 `challengeUpdates`(이번 요청으로 반영된 챌린지 목록: `challengeId`, `title`, `goalType`, `currentCount`, `targetCount`, `progressRate`, `newlyCompleted`, `tier`, `newTier`)가 추가됩니다.
> - **등급** (설계 §14-3): 목표 대비 브론즈 25% · 실버 50% · 골드 75% · 마스터 100%(= 완주). 기준값은 `CEIL(목표 × 비율)`(최소 1)이고, 앞 단계와 같으면 높은 단계만 남습니다. 등급은 내려가지 않습니다. 목록 · 상세에 `tierThresholds: [{ tier, count }]`, 내 참여에 `tier`(브론즈 전이면 `null`), 상세 내 참여에 `tierHistory: [{ tier, reachedAt }]`(`reachedAt` `null` = 이전 기록), 랭킹 행에 `tier`가 붙습니다. `challengeUpdates[]` · PATCH 응답의 `newTier`는 이번 요청으로 처음 닿은 가장 높은 등급입니다(없으면 `null`).
> - **공식 챌린지 AI 크레딧 보상 (`ChallengeAiCreditRewardPolicy`)**: 어뷰징 방지를 위해 **공식 챌린지(`is_official = 1`)에 한정**하여 `GOLD` 도달 시 **+1 크레딧**, 완주(`COMPLETED`) 시 **+2 크레딧**(총 +3)을 같은 트랜잭션에서 `member_membership.ai_credits`에 자동 적립합니다. 일반 유저 개설 챌린지는 성취 뱃지만 지급합니다.

---

## 💬 6. 수학 질문방 & 풀이 공유 커뮤니티 (`F1314 ~ F1315`) — 담당: 김영효

| 기능 ID | Method   | Endpoint                           | 인증 | 설명                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                  |
| :------ | :------- | :--------------------------------- | :--: | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| F1314   | `GET`    | `/api/boards`                      |  X   | 게시글 목록 조회 (`?boardType=QUESTION\|SOLUTION\|FREE&problemId=...&keyword=...&following=true&sort=latest\|likes&page=0&size=20`). `following=true`면 내가 팔로우한 (활성) 회원의 글만 — 로그인 필요(비로그인이면 `401`), 다른 조건과 함께 사용 가능. `sort`: `latest`(기본, 최신순) · `likes`(좋아요 많은 순, 같으면 최신순) — 공지는 어느 정렬이든 맨 위, 그 밖의 값은 `400`(`data.field = "sort"`). 각 글에 `likeCount`(탈퇴 회원의 좋아요 제외)                                                                                                                                 |
| F1314   | `GET`    | `/api/boards/{boardId}`            |  X   | 게시글 상세 조회 (조회수 +1, 태그된 `problemId` 요약 정보 및 댓글 목록 포함). `writerFollowedByMe`: 내가 작성자를 팔로우 중인지 (비로그인 · 내 글 · 탈퇴한 작성자면 `false`). `likeCount`(탈퇴 회원 제외) · `likedByMe`(내가 좋아요를 눌렀는지, 비로그인이면 `false`)                                                                                                                                                                                                                                                                                                                 |
| F1314   | `POST`   | `/api/boards`                      |  O   | 게시글 작성 (`boardType`, `problemId`(선택), `title`, `content`). 본문의 이미지 표기는 아래 "이미지" 규칙으로 검사해 이 글에 연결 (`400 TOO_MANY_IMAGES` · `400 INVALID_IMAGE_REFERENCE`, `data.field = "content"`)                                                                                                                                                                                                                                                                                                                                                                   |
| F1314   | `PUT`    | `/api/boards/{boardId}`            |  O   | 게시글 수정 (작성자 본인). 이미지 검사는 작성과 같고, 본문에서 빠진 이미지는 연결이 끊겨 24시간 뒤 정리                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |
| F1314   | `DELETE` | `/api/boards/{boardId}`            |  O   | 게시글 삭제 (작성자 본인). 글 · 댓글 이미지는 바로 보기 불가(`404`)가 되고 정리 작업이 파일까지 지움                                                                                                                                                                                                                                                                                                                                                                                                                                                                                  |
| F1314   | `POST`   | `/api/boards/{boardId}/like`       |  O   | 게시글 좋아요 → `{ liked: true, likeCount }` (`likeCount`는 저장 후 다시 센 값, 탈퇴 회원 제외). 내 글에도 누를 수 있음. 이미 눌렀으면 `409 ALREADY_LIKED`(동시 요청도 `409`, `data.code = "ALREADY_LIKED"`), 숨긴 글 · 없는 글은 `404 BOARD_NOT_FOUND`                                                                                                                                                                                                                                                                                                                               |
| F1314   | `DELETE` | `/api/boards/{boardId}/like`       |  O   | 게시글 좋아요 취소 → `{ liked: false, likeCount }`. 누르지 않았으면 `404 LIKE_NOT_FOUND`(`data.code = "LIKE_NOT_FOUND"`), 숨긴 글 · 없는 글은 `404 BOARD_NOT_FOUND`                                                                                                                                                                                                                                                                                                                                                                                                                   |
| F1314   | `GET`    | `/api/members/me/likes`            |  O   | 내가 좋아요한 글 (`?page=0&size=20`) → `PageResponse<게시글 목록 항목>`. 좋아요한 최근순, 관리자가 숨긴 글 제외                                                                                                                                                                                                                                                                                                                                                                                                                                                                       |
| F1315   | `GET`    | `/api/boards/{boardId}/comments`   |  X   | 특정 게시글의 댓글 목록 조회 (작성 순) → `[{ commentId, boardId, content, writer, writerFollowedByMe, createdAt, updatedAt, hidden }]`. `writerFollowedByMe`: 로그인한 내가 댓글 작성자를 팔로우 중인지 (비로그인 · 내 댓글 · 탈퇴한 작성자면 `false`). 게시글 상세의 `comments`도 같은 형태                                                                                                                                                                                                                                                                                          |
| F1315   | `POST`   | `/api/boards/{boardId}/comments`   |  O   | 댓글 작성 (`content`). 이미지는 댓글당 2장, 검사 규칙은 게시글과 같음                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 |
| F1315   | `PUT`    | `/api/comments/{commentId}`        |  O   | 댓글 수정 (작성자 본인)                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |
| F1315   | `DELETE` | `/api/comments/{commentId}`        |  O   | 댓글 삭제 (작성자 본인)                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |
| F1314   | `POST`   | `/api/community/images`            |  O   | 글 · 댓글 이미지 업로드 (`multipart/form-data`, 파트 이름 `image`) → `201` `{ imageId, url, width, height }`. JPG · PNG · WEBP(파일 시그니처로 판별, Content-Type 은 보지 않음), 최대 10MB(`413 PAYLOAD_TOO_LARGE`), 한 변 12,000px · 4,000만 화소 이하. 서버가 사진 방향을 맞추고 위치 정보 등 메타데이터를 지운 뒤 긴 변 2048px 이하로 다시 저장(투명도가 있으면 PNG, 없으면 JPEG). 형식 · 손상 · 크기 초과는 `400 INVALID_IMAGE_FILE`, 회원당 24시간 50장 · 글에 안 붙인 이미지 30장 초과는 `429 IMAGE_UPLOAD_LIMIT_EXCEEDED`(`data.code`). 정지 · 탈퇴 회원은 글 작성과 같이 거절 |
| F1314   | `GET`    | `/api/community/images/{fileName}` |  X   | 이미지 보기 (`fileName` = 32자리 소문자 hex + `.jpg`/`.png`). 이미지 바이트를 그대로 응답(`Content-Type: image/jpeg\|image/png`, `Cache-Control: max-age=3600, public`, `X-Content-Type-Options: nosniff`). 업로드 직후(아직 글에 안 붙음) · 공개 글/댓글의 이미지만 보이고, 숨긴 글 · 숨긴 댓글 · 지워진 글의 이미지와 잘못된 이름은 `404 IMAGE_NOT_FOUND`                                                                                                                                                                                                                           |

> **관리자 숨김 · 공지 (8-2)**: 게시글 목록은 관리자가 숨긴 글을 빼고 공지(`is_notice = 1`)를 먼저, 그다음 최신순으로 보여 주며 `commentCount`는 숨긴 댓글을 세지 않습니다. 숨긴 글의 상세 · 댓글 목록 · 댓글 작성 · 수정은 `404`이고, 작성자의 삭제만 됩니다(8-2 표 참고). 댓글에는 `hidden` 필드가 있고, 숨긴 댓글은 `content: "관리자에 의해 숨겨진 댓글입니다."`, `hidden: true`로 내려갑니다.
>
> **좋아요 (F1314)**: 좋아요 수는 `board`에 칸을 두지 않고 조회할 때 `board_like`에서 셉니다(목록 · 상세 · 좋아요 응답 모두 같은 식). 한 회원은 한 글에 한 번만(`uk_board_like`) 누를 수 있고, 탈퇴한 회원의 좋아요는 기록은 남지만 수에서 빠집니다. 정지 · 탈퇴 회원은 게시글 · 댓글 작성과 같이 거절됩니다. 예: `POST /api/boards/1/like` → `{ "success": true, "data": { "liked": true, "likeCount": 4 }, "message": "요청이 처리되었습니다." }`
>
> **이미지 (F1314 ~ F1315, `docs/design/community_image.md`)**: 업로드 응답의 `url`을 본문에 `![설명](/api/community/images/{fileName})` 으로 넣습니다(설명 100자 이내, 줄바꿈 · `]` 불가). 이 모양이 아닌 표기(외부 주소 등)는 검사하지 않고 화면에도 글자 그대로 보입니다. 글 · 댓글을 저장할 때 본문에 쓰인 이미지만 그 글 · 댓글에 연결되며, 같은 이미지를 두 번 쓰면 1장으로 셉니다.
>
> - 개수 초과(게시글 10장 · 댓글 2장) → `400 TOO_MANY_IMAGES` (`"이미지는 게시글에 10장까지 넣을 수 있어요."`, `data.field = "content"`)
> - 없는 이미지 · 다른 회원이 올린 이미지 · 다른 글/댓글에 이미 붙은 이미지 · 지워진 글의 이미지 → `400 INVALID_IMAGE_REFERENCE` (`data.field = "content"`) — 글 · 댓글도 저장되지 않음
> - 업로드만 하고 쓰지 않은 이미지와 수정으로 빠진 이미지는 24시간 뒤, 지워진 글 · 댓글의 이미지는 다음 정리 때(매시 15분) 파일까지 지워집니다.
> - 예: `POST /api/community/images` → `{ "success": true, "data": { "imageId": 31, "url": "/api/community/images/3f2a9c0e5b7d41a8a2c4e6f8091b3d5c.jpg", "width": 1600, "height": 1200 }, "message": "이미지를 올렸어요." }`
> - 설정(`application.yml` `app.upload.*`): 저장 폴더 `dir`(기본 `${UPLOAD_DIR:./uploads}`, git 제외), 장수 · 횟수 제한, 긴 변 `max-long-edge`, 임시 보관 `temp-retention-hours`, 정리 주기 `cleanup-cron`, 기록 없는 파일 점검 `orphan-file-scan`(기본 `false`). DB 는 `docs/migrations/009_community_image.sql`.
>
> **작성자 필드**: 게시글 · 댓글의 `writer`는 `{ memberId, nickname, withdrawn }`입니다. 탈퇴한 회원(`status = 'INACTIVE'`)이면 `withdrawn: true`, `nickname`은 표시용 `"탈퇴한 회원"`(관리자가 정지한 회원은 탈퇴가 아니므로 닉네임 그대로) — 탈퇴 여부는 닉네임이 아니라 `withdrawn`으로 판단합니다.

---

## 🤖 7. AI 심화 기능 (`F1316 ~ F1317`) — 담당: 최경환

### 7-1. Spring Boot 외부 API (프론트엔드가 호출 → FastAPI 연동 + DB 저장)

| Method | Endpoint                             | 인증 | 설명 및 DB 저장 대상                                                                                                                                                                                                                                                                                                                                                                                                     |
| :----- | :----------------------------------- | :--: | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `POST` | `/api/ai/tutor`                      |  O   | **선수 개념 역추적 RAG 튜터 진단**<br>Body: `{ "problemId": 2, "detailId": 9, "submittedAnswer": "3", "studentQuestion": "..." }`<br>→ AI 쿼터 확인(`402 AI_QUOTA_EXCEEDED`) → FastAPI 호출 후 `ai_coaching_log` (`RAG_TUTOR`) 저장 및 쿼터 1회 차감                                                                                                                                                                     |
| `POST` | `/api/ai/vision-grade`               |  O   | **손글씨 풀이 노트 Vision 채점 & 단계별 첨삭** (`multipart/form-data`)<br>Form/Query: `problemId`, `image`(서버 ≤10MB · **웹 손글씨·수식 연습장**의 격자 제거 순백 PNG 직결 전송 또는 모바일 25MB 촬영본을 2000px 이하로 자동 리사이즈/회전/압축 후 전송), `detailId`(선택), `submittedAnswer`(선택)<br>→ AI 쿼터 확인 → FastAPI 호출 후 `ai_coaching_log` (`VISION_GRADING`, `partialScore` 포함) 저장 및 쿼터 1회 차감 |
| `GET`  | `/api/ai/coaching-logs`              |  O   | 내 AI 튜터·Vision 채점 이력 페이징 목록 (`?problemId=&coachingType=RAG_TUTOR\|VISION_GRADING&page=0&size=20`)                                                                                                                                                                                                                                                                                                            |
| `GET`  | `/api/ai/coaching-logs/{coachingId}` |  O   | AI 코칭·Vision 채점 이력 단건 상세 조회                                                                                                                                                                                                                                                                                                                                                                                  |
| `POST` | `/api/ai/reports/weekly`             |  O   | **AI 주간 메타인지 리포트 생성** (`{ "days": 7 }`, 1~30일) → AI 쿼터 확인 → `ai_weekly_report` 저장(`UPSERT`) 및 쿼터 1회 차감                                                                                                                                                                                                                                                                                           |
| `GET`  | `/api/ai/reports/weekly`             |  O   | 내 주간 메타인지 리포트 아카이브 목록 조회                                                                                                                                                                                                                                                                                                                                                                               |
| `GET`  | `/api/ai/reports/weekly/{reportId}`  |  O   | 주간 메타인지 리포트 단건 상세 조회                                                                                                                                                                                                                                                                                                                                                                                      |

### 7-2. Python FastAPI 내부 API (`http://localhost:8000`, `v0.2.3`)

| Method | FastAPI Endpoint                 | Content-Type          | Request                                                                    | Response 핵심 필드                                                                                                                             |
| :----- | :------------------------------- | :-------------------- | :------------------------------------------------------------------------- | :--------------------------------------------------------------------------------------------------------------------------------------------- |
| `GET`  | `/health`                        | -                     | -                                                                          | `status`, `service`, `version` (`0.2.3`)                                                                                                       |
| `GET`  | `/api/ai/recommend/{problem_id}` | -                     | Path: `problem_id`                                                         | `core_concept`, `prerequisite_tree[]`, `twin_problems[]`, `stepping_stone_problems[]`                                                          |
| `POST` | `/api/ai/tutor/diagnose`         | `application/json`    | `{ "problem_id": 2, "submitted_answer": "3", "student_question": "..." }`  | `used_model`, `traced_concept_ids[]`, `prerequisite_tree[]`, `ai_feedback`                                                                     |
| `POST` | `/api/ai/vision/grade`           | `multipart/form-data` | Form: `problem_id`, `image`(jpg/png/webp, ≤10MB), `submitted_answer`(선택) | `used_model`, `traced_concept_ids[]`, `ocr_extracted_text`, `is_correct`, `partial_score`, `error_step`, `ai_feedback`                         |
| `POST` | `/api/ai/report/weekly`          | `application/json`    | `{ "member_id": 1, "days": 7 }`                                            | `used_model`, `week_start_date`, `week_end_date`, `weak_category`, `root_concept_id`, `root_concept_name`, `summary_json`, `ai_report_content` |

> **AI 모델 · 3중 자동 폴백 & 품질 가드레일 (`v0.2.3`)**:
>
> - **1순위 SSAFY GMS 텍스트 (`gpt-5.4-mini`)**: OpenAI Chat Completions 경로(추론 모델 파라미터 호환 처리)로 동작하며, 독립 검산 우선 · 정답 억지 끼워맞춤 금지 · 결손 문항 정직 안내 · 대학수학 무관 개념 배제 가드레일을 적용합니다. (`gpt-5-mini` Deprecated 대응 교체 완료)
> - **1순위 SSAFY GMS Vision (`gemini-3.5-flash`)**: `httpx` 기반 GMS Gemini `generateContent` REST 경로 + `temperature=0.0`으로 고정하여, 모범 해설 복사 금지 · 첨자/숫자 정밀 OCR · 줄 단위 독립 검산 · JSON/LaTeX 이스케이프 자동 복구를 수행합니다.
> - **2순위 SSAFY 공용 Gemini Gateway (`gateway/gemini-web`)**: 1순위 GMS 실패 시 `httpx` 커스텀 `User-Agent`로 네이티브 REST API(`/v1/generate`, `/v1/generate/vision`)를 호출해 텍스트·Vision 모두 무중단 폴백합니다.
> - **3순위 개인 Gemini API (`gemini-flash-latest`)**: 1·2순위 모두 불가 시 OpenAI 호환 엔드포인트로 최종 폴백합니다.

---

## 🛡️ 8. 관리자 기능 (`F1318 ~ F1321`) — 담당: 김영효

> **접근 권한**: 이 장의 API는 모두 `/api/admin/**` 경로이며 `member.role = 'ROLE_ADMIN'`인 회원만 호출할 수 있습니다(`SecurityConfig`의 `hasRole("ADMIN")`). 토큰이 없으면 `401`, 일반 회원이면 `403`입니다. 관리자도 일반 회원 기능은 그대로 사용합니다.
>
> **관리자 지정**: 관리자 가입 · 승격 API는 따로 두지 않습니다. 첫 관리자는 SQL(`UPDATE member SET role = 'ROLE_ADMIN' WHERE member_id = ?`) 또는 마이그레이션으로만 지정합니다.
>
> **우선순위**: `MVP`는 먼저 구현하고, `선택`은 일정이 남으면 구현합니다.

### 8-1. 회원 관리 (`F1318`)

| 기능 ID | 우선순위 | Method  | Endpoint                                 |  인증  | 설명                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                         |
| :------ | :------: | :------ | :--------------------------------------- | :----: | :--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| F1318   |   MVP    | `GET`   | `/api/admin/members`                     | 관리자 | 회원 목록 조회 (`?keyword=&status=ACTIVE\|INACTIVE\|SUSPENDED&provider=LOCAL\|GOOGLE&role=ROLE_USER\|ROLE_ADMIN&page=0&size=20`) → `PageResponse<{ memberId, email, loginId, nickname, name, provider, role, status, createdAt }>`. `keyword`는 이메일 · 아이디 · 닉네임 부분 일치. 최신 가입순. `status` · `provider` · `role`에 정해진 값이 아닌 값을 보내면 `400`, `size`는 최대 100                                                                                                                                                                                                                                      |
| F1318   |   MVP    | `GET`   | `/api/admin/members/{memberId}`          | 관리자 | 회원 상세 조회 → 목록 필드 + `schoolLevel`, `grade`, `targetLevel`, `dailyGoalCount`, `updatedAt`, `boardCount`, `commentCount`(둘 다 숨긴 것 포함), `solvedCount`(문제 풀이 기록 `study_log_detail` 수), 정지 정보(`suspendedReason`, `suspendedAt`, `suspendedBy` — 정지 중일 때만 값, 아니면 `null`). 없는 회원 `404`                                                                                                                                                                                                                                                                                                     |
| F1318   |   MVP    | `PATCH` | `/api/admin/members/{memberId}/status`   | 관리자 | 회원 정지 / 해제 (`{ "status": "SUSPENDED", "reason": "욕설 게시글 반복" }` 또는 `{ "status": "ACTIVE" }`) → 수정된 회원 상세. 정지 시 `reason` 필수(앞뒤 공백 제외 1~200자, 없거나 200자 초과면 `400`, `data.field = "reason"`). 해제 시 `reason`은 무시. `INACTIVE`(탈퇴) 등 다른 상태로는 바꿀 수 없음 `400`(`data.field = "status"`). 탈퇴한 회원은 정지 · 해제 모두 `409`. 이미 같은 상태면 바꾸지 않고(정지 사유도 처음 것 유지) 그대로 `200`. 정지하면 `suspended_reason` · `suspended_at` · `suspended_by`(처리한 관리자 ID)를 기록하고, 해제하면 비웁니다. 조회와 변경 사이에 대상이 탈퇴하거나 관리자가 되면 `409` |
| F1318   |   선택   | `PATCH` | `/api/admin/members/{memberId}/role`     | 관리자 | 권한 변경 (`{ "role": "ROLE_ADMIN" \| "ROLE_USER" }`) → 수정된 회원 상세. JWT 필터가 요청마다 DB의 `role`로 권한을 만들므로 바뀐 권한은 **기존 토큰에도 바로** 적용됨                                                                                                                                                                                                                                                                                                                                                                                                                                                        |
| F1318   |   선택   | `PATCH` | `/api/admin/members/{memberId}/nickname` | 관리자 | 부적절한 닉네임 강제 초기화 → `member_{memberId}` 형식의 임의 닉네임으로 교체(중복 시 뒤에 숫자 추가) 후 수정된 회원 상세 반환                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |

> **정지(`SUSPENDED`) 규칙**:
>
> - `member.status`에 `SUSPENDED`를 추가합니다. 탈퇴(`INACTIVE`)와는 별개 상태이며, 정지된 회원은 **계정 복구 API(`/api/auth/restore`, `/api/auth/google/restore`)로 스스로 풀 수 없습니다** (`403`).
> - 로그인(`/api/auth/login`, `/api/auth/google`)은 `403` + `data.code = "SUSPENDED_ACCOUNT"`("이용이 정지된 계정입니다.")로 거절하고, `data.reason`에 정지 사유를 담습니다(`{ "code": "SUSPENDED_ACCOUNT", "reason": "욕설 게시글 반복" }`). 비밀번호가 틀리면 사유 없이 일반 로그인 실패와 같은 `401`입니다. 탈퇴 계정의 `403`은 `data.code = "WITHDRAWN_MEMBER"`이므로, 프론트는 이 코드일 때만 복구할지 묻습니다.
> - 계정 복구 인증번호 받기(`/api/auth/restore/send-code`, `/api/auth/google/restore/send-code`)와 복구도 같은 `403`(사유 포함)으로 거절합니다(메일을 보내지 않음). Google 로그인 · 가입에서 같은 이메일의 정지된 이메일 계정이 있으면 탈퇴 안내가 아니라 "이미 가입된 계정"(`409`)으로 안내합니다.
> - 이미 발급된 토큰도 바로 막기 위해, JWT 필터가 인증된 요청마다 회원 상태를 확인해 `SUSPENDED`면 `403` + `data.code = "SUSPENDED_ACCOUNT"`로 답합니다. 토큰을 붙여 보낸 요청이면 로그인 없이 볼 수 있는 API(게시글 목록 등)도 같은 `403`이므로, 프론트(`http.js`)는 이 코드를 받으면 저장된 토큰을 지우고 로그인 화면(`?reason=suspended`)으로 보냅니다. 이 응답에는 `reason`이 없습니다.
> - 같은 조회로 역할도 확인합니다: 권한은 토큰의 `role` 클레임이 아니라 **DB의 `role`**로 만들므로, 관리자 권한을 회수하면 기존 토큰으로도 `/api/admin/**`가 바로 `403`입니다. 회원이 없거나 탈퇴(`INACTIVE`)한 토큰은 인증하지 않은 요청으로 처리해, 로그인이 필요한 API는 `401`("유효하지 않거나 만료된 토큰입니다.")이고 공개 GET은 비로그인으로 응답합니다.
> - 정지된 회원의 글 · 댓글은 닉네임 그대로 보이며(필요하면 8-2에서 개별로 숨김), 공개 프로필 조회 · 팔로우 목록 · 팔로우 대상에서도 빠지지 않습니다.
> - 탈퇴 · 복구용 상태 변경 쿼리는 정지된 회원을 바꾸지 않으므로, 정지 해제는 이 API로만 할 수 있습니다.
>
> **관리자 보호 규칙** (위반 시 `403`):
>
> - 자기 자신의 상태 · 권한은 바꿀 수 없습니다 (마지막 관리자 소실 방지).
> - 다른 관리자(`ROLE_ADMIN`)의 상태는 바꿀 수 없습니다. 관리자 간 조치는 DB에서 직접 처리합니다.
> - 서비스 검증과 별개로, 상태 변경 쿼리에도 `role = 'ROLE_USER' AND status <> 'INACTIVE'` 조건을 둡니다.
> - 회원 영구 삭제(hard delete) API는 두지 않습니다. 학습 기록 FK 연쇄 삭제를 막기 위해 정지로만 처리합니다.
> - 비밀번호 · 비밀번호 해시는 어떤 관리자 응답에도 포함하지 않으며, 관리자가 비밀번호를 바꾸는 API도 없습니다.

### 8-2. 커뮤니티 관리 (`F1319`)

| 기능 ID | 우선순위 | Method   | Endpoint                                 |  인증  | 설명                                                                                                                                                                                                                                                                                                                                                     |
| :------ | :------: | :------- | :--------------------------------------- | :----: | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| F1319   |   MVP    | `GET`    | `/api/admin/boards`                      | 관리자 | 게시글 목록 조회 — **숨김 글 포함** (`?boardType=QUESTION\|SOLUTION\|FREE&hidden=true\|false&memberId=&keyword=&page=0&size=20`) → `PageResponse<{ boardId, boardType, title, writer, viewCount, commentCount, hidden, notice, createdAt }>`. 최신순(공지를 위로 올리지 않음), `commentCount`는 숨긴 댓글 포함. `hidden` 생략 시 전체, `size`는 최대 100 |
| F1319   |   MVP    | `PATCH`  | `/api/admin/boards/{boardId}/hidden`     | 관리자 | 게시글 숨김 / 숨김 해제 (`{ "hidden": true }`) → `{ boardId, hidden }`. 숨긴 글은 일반 목록 · 상세(`/api/boards`, `/api/boards/{boardId}`)에서 보이지 않음(상세 `404`). 작성자와 관계없이 처리. `hidden`이 없으면 `400`(`data.field = "hidden"`), 없는 글 `404`. 숨김은 글 수정이 아니므로 `updatedAt`은 바뀌지 않음                                     |
| F1319   |   MVP    | `DELETE` | `/api/admin/boards/{boardId}`            | 관리자 | 게시글 강제 삭제 (댓글 함께 삭제, 복구 불가). 없는 글 `404`                                                                                                                                                                                                                                                                                              |
| F1319   |   MVP    | `PATCH`  | `/api/admin/comments/{commentId}/hidden` | 관리자 | 댓글 숨김 / 숨김 해제 (`{ "hidden": true }`) → `{ commentId, hidden }`. 숨긴 댓글은 일반 댓글 목록에 `content: "관리자에 의해 숨겨진 댓글입니다."`, `hidden: true`로 내려가며 게시글 목록의 `commentCount`에서 빠짐. 없는 댓글 `404`                                                                                                                     |
| F1319   |   MVP    | `DELETE` | `/api/admin/comments/{commentId}`        | 관리자 | 댓글 강제 삭제 (복구 불가). 없는 댓글 `404`                                                                                                                                                                                                                                                                                                              |
| F1319   |   선택   | `POST`   | `/api/admin/boards/notice`               | 관리자 | 공지글 작성 (`boardType`, `title`, `content`) → `201`, 작성된 게시글. `notice = true`로 저장되어 게시글 목록 첫 페이지 상단에 고정                                                                                                                                                                                                                       |
| F1319   |   선택   | `PATCH`  | `/api/admin/boards/{boardId}/notice`     | 관리자 | 기존 게시글 공지 고정 / 해제 (`{ "notice": true }`) → `{ boardId, notice }`                                                                                                                                                                                                                                                                              |

> **구현 상태**: 8-1 · 8-2의 `MVP` 항목은 구현됨(`domain/admin`, `docs/migrations/004_admin.sql`). `선택` 항목은 미구현입니다.
>
> **숨긴 글 · 댓글과 일반 API** (관리자 API는 아래와 관계없이 모두 가능):
>
> | 대상                         | 숨긴 글                                                    | 숨긴 댓글                                        |
> | ---------------------------- | ---------------------------------------------------------- | ------------------------------------------------ |
> | 상세 · 댓글 목록 · 댓글 작성 | `404` `BOARD_NOT_FOUND`                                    | 목록에 안내 문구로 표시                          |
> | 작성자 수정                  | `404` `BOARD_NOT_FOUND` (숨긴 글에 달린 댓글 수정도 `404`) | `403` "관리자가 숨긴 댓글은 수정할 수 없습니다." |
> | 작성자 삭제                  | 허용 (숨긴 글에 달린 댓글 삭제도 허용)                     | 허용                                             |
>
> 관리자는 다른 회원 명의로 글 · 댓글을 **작성 · 수정할 수 없습니다**. 관리자 조치는 숨김 · 삭제 · 공지 지정뿐입니다. 숨김 처리를 우선 쓰고, 삭제는 복구가 필요 없을 때만 씁니다.

### 8-3. 문제 · 챌린지 관리 (`F1320`)

| 기능 ID | 우선순위 | Method   | Endpoint                                 |  인증  | 설명                                                                                                                                                                                                                                       |
| :------ | :------: | :------- | :--------------------------------------- | :----: | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| F1320   |   선택   | `GET`    | `/api/admin/problems`                    | 관리자 | 문제 목록 조회 — **비활성 문제 포함** (`?school=&grade=&category=&difficulty=&conceptId=&active=true\|false&keyword=&page=0&size=20`) → `PageResponse<{ problemId, problemCode, school, grade, category, difficulty, conceptId, active }>` |
| F1320   |   선택   | `GET`    | `/api/admin/problems/{problemId}`        | 관리자 | 문제 상세 조회 (`questionText`, `choices`, `answer`, `solution` 포함)                                                                                                                                                                      |
| F1320   |   선택   | `PATCH`  | `/api/admin/problems/{problemId}/active` | 관리자 | 문제 활성 / 비활성 (`{ "active": false }`) → `{ problemId, active }`. 비활성 문제는 문제 은행 · 진단 · 트레일 · AI 추천 출제에서 제외되며, 기존 풀이 기록은 유지                                                                           |
| F1320   |   선택   | `PUT`    | `/api/admin/problems/{problemId}`        | 관리자 | 문제 내용 수정 (`questionText`, `choices`, `answer`, `solution`) → 수정된 문제 상세. 보낸 필드만 변경. `problemCode` · `conceptId`는 변경 불가                                                                                             |
| F1320   |   선택   | `POST`   | `/api/admin/challenges`                  | 관리자 | 공식 챌린지 개설 (본문은 `POST /api/challenges`와 동일) → `201`. `official = true`로 저장되어 목록 상단에 표시                                                                                                                             |
| F1320   |   선택   | `PUT`    | `/api/admin/challenges/{challengeId}`    | 관리자 | 챌린지 수정 (개설자와 관계없이)                                                                                                                                                                                                            |
| F1320   |   선택   | `DELETE` | `/api/admin/challenges/{challengeId}`    | 관리자 | 챌린지 강제 삭제 (참여 기록 함께 삭제)                                                                                                                                                                                                     |

### 8-4. 통계 · 모니터링 (`F1321`, 읽기 전용)

| 기능 ID | 우선순위 | Method | Endpoint                   |  인증  | 설명                                                                                                                                                                        |
| :------ | :------: | :----- | :------------------------- | :----: | :-------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| F1321   |   선택   | `GET`  | `/api/admin/stats/summary` | 관리자 | 서비스 요약 통계 (`?days=7`, 1~90) → `{ totalMembers, activeMembers, suspendedMembers, newMembers, daily: [{ date, newMembers, activeMembers, solvedCount, boardCount }] }` |
| F1321   |   선택   | `GET`  | `/api/admin/stats/ai`      | 관리자 | AI 사용 현황 (`?days=7`, 1~90) → `{ totalCalls, byType: { RAG_TUTOR, VISION_GRADING, WEEKLY_REPORT }, daily: [{ date, calls }] }`                                           |

> 통계 API는 **집계 값만** 반환합니다. 관리자도 다른 회원의 개별 풀이 기록 · AI 코칭 원문 · 주간 리포트 본문은 조회할 수 없습니다(개인정보 보호).

### 8-5. 필요한 DB 변경 (구현 시 `docs/migrations/004_admin.sql`로 추가)

| 테이블          | 변경                                                                                                                        | 용도                  |
| :-------------- | :-------------------------------------------------------------------------------------------------------------------------- | :-------------------- |
| `member`        | `status`에 `SUSPENDED` 추가, `suspended_reason VARCHAR(200) NULL`, `suspended_at DATETIME NULL`, `suspended_by BIGINT NULL` | 회원 정지 · 처리 이력 |
| `board`         | `is_hidden TINYINT(1) NOT NULL DEFAULT 0`, `is_notice TINYINT(1) NOT NULL DEFAULT 0`                                        | 게시글 숨김 · 공지    |
| `comment`       | `is_hidden TINYINT(1) NOT NULL DEFAULT 0`                                                                                   | 댓글 숨김             |
| `math_problems` | `is_active TINYINT(1) NOT NULL DEFAULT 1`                                                                                   | 문제 비활성화 (선택)  |
| `challenge`     | `is_official TINYINT(1) NOT NULL DEFAULT 0`                                                                                 | 공식 챌린지 (선택)    |

> 기존 일반 API 영향: 게시글 목록 · 상세는 `is_hidden = 0`만 조회하고 공지(`is_notice = 1`)를 먼저 정렬합니다. 문제 조회 · 출제 API는 `is_active = 1`만 대상으로 합니다. 로그인 · 복구 · JWT 필터는 `SUSPENDED`를 거절합니다.

---

## 💳 9. 결제 · PRO 멤버십 · AI 크레딧 (`토스페이먼츠 SDK v2`) — 담당: 최경환

> **적용 마이그레이션**: `docs/migrations/005_payment.sql` (`member_membership`, `payment_order` 독립 테이블 2개 — 기존 `member` 테이블 무변경)  
> **환경 설정**: 프론트 `VITE_TOSS_CLIENT_KEY` (`test_ck_...` / 배포 시 `live_ck_...`), 백엔드 `app.toss.secret-key` (`TOSS_SECRET_KEY` 환경변수 또는 `application-secret.yml`)

| Method | Endpoint                                | 인증 | 설명                                                                                                                                                                                                                                 |
| :----- | :-------------------------------------- | :--: | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `GET`  | `/api/payments/plans`                   |  X   | 학생 맞춤 결제 상품 5종 목록 조회 (`PASS_7D` 2,900원 · `PRO_30D` 5,900원 · `PRO_90D` 13,900원 · `CREDIT_15` 1,900원 · `CREDIT_50` 4,900원/55크레딧)                                                                                  |
| `GET`  | `/api/payments/membership`              |  O   | 내 멤버십 현황 조회 → `{ planType, proActive, proExpiresAt, remainingProDays, dailyFreeLimit: 5, dailyFreeUsed, dailyFreeRemaining, aiCredits, canUseAi }`                                                                           |
| `POST` | `/api/payments/prepare`                 |  O   | **1단계 주문 준비**: Body `{ "planCode": "PRO_30D" }` → 서버 공식 가격으로 `orderId` 발급 및 `payment_order(READY)` 저장 → `{ orderId, orderName, planCode, amount, customerKey, customerEmail, customerName }`                      |
| `POST` | `/api/payments/confirm`                 |  O   | **2단계 최종 승인**: Body `{ "paymentKey", "orderId", "amount" }` → `FOR UPDATE` 행 락 및 서버 금액 위변조 검증 → 토스 승인 API(`Idempotency-Key`) → `DONE` 갱신 + PRO 일수/크레딧 즉시 지급 (동일 `paymentKey` 재요청 시 멱등 응답) |
| `GET`  | `/api/payments/orders`                  |  O   | 내 결제·환불 내역 페이징 조회 (`?page=0&size=20`, `READY` 제외) — 매출전표 URL(`receiptUrl`) 및 취소 가능 여부(`cancelable`) 포함                                                                                                    |
| `POST` | `/api/payments/orders/{orderId}/cancel` |  O   | **3단계 결제 취소(환불)**: Body `{ "cancelReason": "..." }` (선택) → 토스 결제 취소 API 호출 + `CANCELED` 갱신 + 지급된 PRO 기간/크레딧 안전 회수 (크레딧 일부 사용 시 `400 PAYMENT_CANCEL_NOT_ALLOWED`)                             |

> **AI 무료 쿼터 · 차감 및 보상 규칙**:
>
> - 모든 로그인 회원은 매일 **한국시간(KST) 00시 기준 무료 AI 코칭 5회**(AI 튜터 · 손글씨 Vision 채점 · AI 주간 리포트 공용)를 제공받습니다.
> - 차감 우선순위: **PRO 무제한 통과 → 오늘 무료 5회 차감 → 영구 크레딧 1개 차감 → 모두 소진 시 `402` + `data.code = "AI_QUOTA_EXCEEDED"`** (프론트 업그레이드 모달 자동 팝업).
> - AI 서버 오류(`502`) 등으로 응답 생성이 실패한 경우에는 쿼터를 차감하지 않습니다.
> - **공식 챌린지 보상 연동 (`PaymentService.grantAiCredits`)**: 공식 챌린지(`is_official = 1`)에서 `GOLD` 도달(+1) 또는 완주(+2) 시 영구 크레딧(`member_membership.ai_credits`)이 같은 트랜잭션으로 적립됩니다.
