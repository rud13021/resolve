# 🧭 Re:Solve Use-Case Diagram & 유스케이스 명세서

> **문서 목적**: Re:Solve 플랫폼의 액터(Actor)별 기능 범위와 핵심 학습·AI·결제·관리 흐름을 시각적으로 정의합니다.  
> **렌더링 안내**: 아래 Mermaid 다이어그램은 GitLab / GitHub 마크다운 뷰어에서 자동으로 시각화됩니다.

---

## 1. 액터(Actor) 정의

| 액터 | 구분 | 설명 |
| :--- | :---: | :--- |
| **비회원 (Guest)** | 주 액터 | 로그인 전 사용자. 문제은행 탐색, 3분 진단 체험, 커뮤니티/챌린지 열람, 요금제 확인, 회원가입·로그인 수행 |
| **일반 회원 (Basic)** | 주 액터 | 로그인한 학습자. 전체 학습 루프 무료 이용 + 매일 KST 무료 AI 코칭 5회 및 크레딧 사용, 커뮤니티·팔로우·챌린지 참여 |
| **PRO 회원** | 주 액터 | 기간제 PRO 패스 활성 회원(일반 회원 기능 상속). AI 튜터·Vision 채점·주간 리포트 무제한 이용 및 PRO 배지·스페셜 뱃지 보유 |
| **관리자 (Admin)** | 주 액터 | `ROLE_ADMIN` 권한 운영자. 회원 상태 정지/해제, 커뮤니티 게시글·댓글 숨김 및 강제 삭제 수행 |
| **AI Server (FastAPI)** | 보조 액터 | GMS `gpt-5-mini` / `gemini-3.5-flash` 호출 및 RAG 튜터·Vision 채점·주간 리포트 생성 담당 |
| **Toss Payments** | 보조 액터 | 테스트/실결제 결제창 제공, 서버 결제 승인(`/confirm`), 매출전표 발급, 결제 취소(`/cancel`) 담당 |
| **외부 인증/미디어** | 보조 액터 | Google OAuth(소셜 로그인), SMTP(이메일 인증번호), YouTube Data API v3(개념 추천 영상) |

---

## 2. 전체 시스템 Use-Case Diagram

```mermaid
flowchart LR
    %% 주 액터
    Guest(["👤 비회원"])
    Member(["🎓 일반 회원<br/>(Basic)"])
    Pro(["✦ PRO 회원"])
    Admin(["🛡️ 관리자"])

    %% 보조 액터
    AI(["🤖 FastAPI AI Server<br/>(gpt-5-mini / gemini-3.5-flash)"])
    Toss(["💳 Toss Payments"])
    Ext(["🌐 Google OAuth / SMTP /<br/>YouTube API"])

    subgraph ReSolve["Re:Solve 수학 성장 플랫폼"]
        direction TB

        subgraph AuthPkg["회원 · 인증 · 소셜"]
            UC_Auth["회원가입 · 이메일 인증 ·<br/>Google 로그인 · 계정 복구"]
            UC_Profile["프로필/목표 관리 ·<br/>학습 메이트 팔로우"]
        end

        subgraph StudyPkg["진단 · 트레일 · 문제은행 · 오답 클리닉"]
            UC_Diag["3분 빠른 개념 진단<br/>(5문항 일괄 채점)"]
            UC_Bank["문제은행 검색 · 자동 채점"]
            UC_Trail["단계별 개념 트레일 ·<br/>지식 그래프 · 개념 영상"]
            UC_Wrong["오답 처방전 · 쌍둥이 졸업 ·<br/>오답 시험지 PDF 인쇄"]
            UC_Dash["입체 대시보드<br/>(16주 잔디 · 38종 뱃지 · 일지)"]
        end

        subgraph AiPkg["AI 심화 코칭 (일일 무료 5회 / PRO 무제한)"]
            UC_Tutor["선수 개념 역추적<br/>AI RAG 튜터"]
            UC_Vision["웹 손글씨 연습장 /<br/>사진 Vision 과정 채점"]
            UC_Report["AI 주간 메타인지<br/>학습 리포트 생성"]
        end

        subgraph CommPkg["커뮤니티 · 챌린지"]
            UC_Board["수학 질문방 게시글/댓글<br/>(문제 태그 · 팔로잉 피드)"]
            UC_Chal["학습 습관 챌린지<br/>개설 · 참여 · 진행률 연동"]
        end

        subgraph PayPkg["결제 · 멤버십"]
            UC_Pay["PRO 패스 / 크레딧 결제 ·<br/>영수증 조회 · 결제 취소"]
        end

        subgraph AdminPkg["운영 관리"]
            UC_AdminMem["회원 조회 · 정지/해제"]
            UC_AdminBoard["게시글/댓글 숨김 · 강제 삭제"]
        end
    end

    %% 상속 관계
    Pro -.->|상속| Member

    %% 비회원 연결
    Guest --> UC_Auth
    Guest --> UC_Bank
    Guest --> UC_Diag
    Guest --> UC_Board

    %% 회원 연결
    Member --> UC_Profile
    Member --> UC_Diag
    Member --> UC_Bank
    Member --> UC_Trail
    Member --> UC_Wrong
    Member --> UC_Dash
    Member --> UC_Tutor
    Member --> UC_Vision
    Member --> UC_Report
    Member --> UC_Board
    Member --> UC_Chal
    Member --> UC_Pay

    %% PRO 회원 특화 강조
    Pro --> UC_Tutor
    Pro --> UC_Vision
    Pro --> UC_Report

    %% 관리자 연결
    Admin --> UC_AdminMem
    Admin --> UC_AdminBoard

    %% 외부 시스템 연결
    UC_Auth --> Ext
    UC_Trail --> Ext
    UC_Tutor --> AI
    UC_Vision --> AI
    UC_Report --> AI
    UC_Pay --> Toss
```

---

## 3. 핵심 유스케이스 명세서

### UC-01. 3분 빠른 개념 진단 → 단계별 개념 트레일 연계

| 항목 | 내용 |
| :--- | :--- |
| **액터** | 비회원(체험), 일반/PRO 회원 |
| **사전 조건** | 문제은행에 학교급별 문항이 적재되어 있음 |
| **기본 흐름** | 1. 사용자가 `3분 진단` 메뉴 진입 후 학교급 선택(로그인 시 기본 학교급 자동 적용)<br>2. 서버가 영역별 5문항 추출(`GET /api/problems/diagnostic`)<br>3. 사용자가 5문항 답안 작성 후 일괄 제출(`POST /api/study-logs/diagnostic-submit`)<br>4. 서버가 자동 채점, 독립 진단 세션 저장, 오답 자동 등록, 영역별 정답률 및 최취약 영역 산출<br>5. 사용자가 진단 결과에서 추천 개념 트레일 및 개념 영상으로 즉시 이동 |
| **대안 흐름** | 비회원은 로그인 유도 후 결과 저장 또는 문제은행 탐색으로 이동 |

### UC-02. 웹 손글씨 · 수식 연습장 → Vision AI 과정 채점

| 항목 | 내용 |
| :--- | :--- |
| **액터** | 일반/PRO 회원, FastAPI AI Server(`gemini-3.5-flash`) |
| **사전 조건** | 로그인 상태이며 AI 쿼터 잔여(PRO 무제한 / 일일 무료 잔여 / 크레딧 보유) |
| **기본 흐름** | 1. 문제 풀이 화면에서 `✏️ 웹 연습장` 또는 `손글씨 Vision 채점` 탭 선택<br>2. 사용자가 마우스·터치·펜으로 필기하거나 수식 기호 키패드로 줄 단위 식 입력 (또는 공책 사진 촬영·회전)<br>3. `Vision 채점 요청` 클릭 시 연습장 격자를 제거한 순백 고해상도 PNG 생성 후 `POST /api/ai/vision-grade` 전송<br>4. 백엔드가 쿼터 확인 → FastAPI Vision 채점 호출 → `ai_coaching_log` 저장 → 쿼터 1회 차감<br>5. 화면에 OCR 원문, 부분점수(0~100), 최초 오류 단계, LaTeX 줄 단위 첨삭 표시 및 이력 갱신 |
| **예외 흐름** | • AI 쿼터 0회 시 `402 AI_QUOTA_EXCEEDED` 반환 → 업그레이드 모달 자동 팝업<br>• AI 서버 오류(`502`) 시 오류 안내 노출 및 **쿼터 미차감** |

### UC-03. 오답 클리닉 처방전 · 쌍둥이 극복 졸업 & 시험지 PDF

| 항목 | 내용 |
| :--- | :--- |
| **액터** | 일반/PRO 회원 |
| **사전 조건** | 문제 풀이 또는 3분 진단에서 오답노트에 등록된 문항이 존재함 |
| **기본 흐름** | 1. `오답 클리닉`에서 미극복 오답 선택(`GET /api/wrong-notes/{detailId}`)<br>2. 원문제 보기(내 오답/정답 표시) 확인 후 오답 원인 태그·회고 메모 저장(`PATCH`)<br>3. 인터랙티브 지식 그래프에서 빨간불(WEAK) 선수 개념 확인 및 개념 영상 시청 · 징검다리 문제 워밍업<br>4. 동일 개념 쌍둥이 문제를 접이식 웹 연습장으로 계산해 제출(`POST /verify`)<br>5. 정답 시 원 오답이 자동 `극복 완료` 처리되며 대시보드 극복 카운트 및 성취 뱃지 반영<br>6. 필요 시 오답 목록에서 문항을 다중 체크해 A4 1·2단 시험지 및 해설지 PDF 출력 |

### UC-04. AI 무료 한도 도달 → 토스페이먼츠 결제 및 PRO 전환

| 항목 | 내용 |
| :--- | :--- |
| **액터** | 일반 회원, Toss Payments |
| **사전 조건** | 로그인 상태, 당일 무료 5회 및 보유 크레딧 모두 소진 |
| **기본 흐름** | 1. 사용자가 AI 튜터·Vision 채점·주간 리포트 요청 시 `UpgradeModal` 팝업<br>2. 요금제 페이지(`/pricing`)에서 상품(예: `PRO_30D` 5,900원) 선택<br>3. 백엔드 `POST /api/payments/prepare`가 서버 공식 가격으로 `orderId` 발급 및 `READY` 저장<br>4. 토스페이먼츠 SDK v2 결제창에서 카드/간편결제 승인 후 `/payments/success` 리다이렉트<br>5. 백엔드 `POST /api/payments/confirm`이 `FOR UPDATE` 락 + 금액 위변조 검증 + 토스 승인 API(`Idempotency-Key`) 호출 후 `DONE` 갱신 및 PRO 30일 지급<br>6. 헤더 `✦ PRO D-30` 배지 점등, 대시보드 `Re:Solve PRO` 뱃지 해금, 즉시 AI 무제한 이용 가능 |
| **대안 흐름** | `결제 내역 · 영수증 · 환불` 탭에서 결제 취소 시 토스 취소 API 호출 후 `CANCELED` 처리 및 지급 기간/크레딧 회수 (일부 사용한 크레딧 상품은 `400` 차단) |

### UC-05. 관리자 커뮤니티 숨김 및 회원 정지

| 항목 | 내용 |
| :--- | :--- |
| **액터** | 관리자 (`ROLE_ADMIN`) |
| **사전 조건** | 관리자 권한 계정으로 로그인됨 |
| **기본 흐름** | 1. 관리자 페이지(`/admin/boards`)에서 숨김 포함 전체 게시글 조회(`GET /api/admin/boards`)<br>2. 부적절한 게시글/댓글 숨김(`PATCH .../hidden`) 또는 강제 삭제(`DELETE`) 실행 → 일반 목록·상세에서 즉시 차단(`404` / 안내 문구 치환)<br>3. 필요 시 위반 회원 정지(`PATCH /api/admin/members/{id}/status`, 사유 필수) → JWT 필터가 기존 발급 토큰 요청까지 즉시 `403 SUSPENDED_ACCOUNT`로 차단 |
| **예외 흐름** | 자기 자신 또는 다른 `ROLE_ADMIN` 계정 상태 변경 시도 시 `403` 차단 |