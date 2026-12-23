# 📅 Re:Solve WBS & Gantt Chart (`v1.5`)

> **프로젝트명**: Re:Solve : 개념 역추적·AI 첨삭 수학 성장 플랫폼  
> **전체 수행 기간**: `2026-11-24` ~ `2026-12-24` (사전 데이터·아키텍처 구축 + 공식 관통 기간 `12/11 ~ 12/24`, 최종 발표 `12/24` 약 8분)  
> **팀 구성**: 최경환 (Data / AI / 학습 코어 / 아케이드 / 결제), 김영효 (Auth / MyPage / Social / Community / Challenge / Admin / AWS 배포)

---

## 1. Gantt Chart (GitLab Mermaid 자동 렌더링)

```mermaid
gantt
    title Re:Solve 프로젝트 전체 일정 (2026.11.24 ~ 2026.12.24)
    dateFormat  YYYY-MM-DD
    axisFormat  %m/%d

    section Phase 1. 기획 · 데이터 · DB
    기획 및 요구사항/ERD 설계           :done, p1_1, 2026-11-24, 3d
    이기종 4종 데이터셋 수집·통합       :done, p1_2, 2026-11-24, 4d
    2차 무결성 보정·TF-IDF 재매핑(v2.0) :done, p1_3, 2026-11-28, 4d
    MySQL 8.4 DDL 구축 및 CSV 적재      :done, p1_4, 2026-12-01, 2d

    section Phase 2. 백엔드 · AI 코어
    Spring Security · JWT · 회원/인증   :done, p2_1, 2026-12-02, 5d
    문제은행 · 진단 · 트레일 · 오답 API :done, p2_2, 2026-12-02, 5d
    FastAPI AI 서버(RAG/Vision/리포트)  :done, p2_3, 2026-12-04, 4d
    커뮤니티 · 팔로우 · 관리자 MVP API  :done, p2_4, 2026-12-06, 5d

    section Phase 3. 프론트엔드 · 정제 QA
    공통 레이아웃 · KaTeX · 인증/소셜 UI:done, p3_1, 2026-12-05, 5d
    진단 · 트레일 · 문제풀이 · 오답 UI  :done, p3_2, 2026-12-06, 4d
    실화면 QA 기반 3~5차 SQL 정제(v2.3) :done, p3_3, 2026-12-08, 3d
    모바일 퍼스트 UX · 지식그래프 · 영상:done, p3_4, 2026-12-09, 3d

    section Phase 4. 차별화 고도화 (공식 1주차)
    오답 시험지 PDF · 대시보드 잔디/뱃지:done, p4_1, 2026-12-10, 2d
    웹 손글씨 연습장 · 오답 처방전 개선 :done, p4_2, 2026-12-11, 1d
    토스페이먼츠 결제 · PRO · AI 5회쿼터:done, p4_3, 2026-12-11, 2d
    챌린지(5종·등급·연속) · 회원검색    :done, p4_4, 2026-12-13, 2d
    AI 3중 폴백 · 공식챌린지 크레딧보상 :done, p4_5, 2026-12-14, 2d
    수학 아케이드 5종 · 설계문서 6종    :done, p4_6, 2026-12-15, 2d

    section Phase 5. 기능 완성 · 통합 QA · 배포 (공식 2주차)
    챌린지 UX · 좋아요 · 수식툴바 · 이미지:done, p5_1, 2026-12-15, 5d
    AI gpt-5.4-mini · 수식 v2.4 · 아케이드:done, p5_2, 2026-12-20, 1d
    7차 전수 감사·개념 재매핑 정제(v2.5)  :done, p5_2b, 2026-12-21, 1d
    마이페이지 3탭 · 통합 관리자(010~012) :done, p5_2c, 2026-12-21, 1d
    AWS EC2·Docker·GitLab 배포 · QA       :done, p5_3, 2026-12-21, 2d
    비밀번호 찾기·코드리뷰 17건·CI/문서동기화:done, p5_4, 2026-12-23, 1d

    section Phase 6. 발표 준비 · 최종 제출
    발표 자료(8분 14장 PPTX) 제작       :done, p6_1, 2026-12-21, 2d
    리허설 · 시연 백업 녹화 · 최종 제출 :active, p6_2, 2026-12-22, 2d
    최종 프로젝트 발표 (D-Day)          :milestone, m1, 2026-12-24, 1d
```

---

## 2. 상세 WBS (Work Breakdown Structure)

| WBS 코드 | 단계 (Phase)    | 세부 작업명                                                                                                            | 주요 산출물                                                                       |  담당  |     기간      |  상태   |
| :------: | :-------------- | :--------------------------------------------------------------------------------------------------------------------- | :-------------------------------------------------------------------------------- | :----: | :-----------: | :-----: |
| **1.1**  | 기획 · 설계     | 서비스 기획, 요구사항 정의, ERD/API 명세 초안                                                                          | `requirements_spec.md`, `api_spec.md`, `db_design_guide.md`                       |  공동  | 11/24 ~ 11/26 |  완료   |
| **1.2**  | 데이터 구축     | AI Hub · KMMLU · Orca-Math · MMMLU 수집 및 통합                                                                        | `jsontocsv1.ipynb`, 1차 CSV (2,010문항)                                           | 최경환 | 11/24 ~ 11/27 |  완료   |
| **1.3**  | 데이터 보정     | HTML 표/수식 결손 제거, 2022 개정 영역 교정, 학년별 TF-IDF 재매핑                                                      | `fix_data_bugs.py`, `build_math_dataset.ipynb` (`v2.0`)                           | 최경환 | 11/28 ~ 12/01 |  완료   |
| **1.4**  | DB 구축         | MySQL 8.4 DDL(`schema.sql`) 작성 및 3NF 기준 CSV 일괄 적재                                                             | `docs/schema.sql`, `load_csv_to_mysql.py`                                         | 최경환 | 12/01 ~ 12/02 |  완료   |
| **2.1**  | 백엔드 인증     | Spring Security, JWT, 이메일 인증번호, Google OAuth, 탈퇴 복구                                                         | `domain/auth`, `domain/member`, 단위 테스트                                       | 김영효 | 12/02 ~ 12/06 |  완료   |
| **2.2**  | 백엔드 학습     | 문제은행, `WITH RECURSIVE` 구멍 지도, 3분 진단, 개념 트레일, 오답 클리닉, 대시보드                                     | `domain/problem`, `domain/trail`, `domain/study`, `domain/dashboard`              | 최경환 | 12/02 ~ 12/06 |  완료   |
| **2.3**  | AI 서버         | FastAPI 서버 구축 (RAG 튜터, Vision 채점 `gemini-3.5-flash`, 주간 리포트)                                              | `ai-server/` (`v0.2.2`), `domain/ai`                                              | 최경환 | 12/04 ~ 12/07 |  완료   |
| **2.4**  | 백엔드 소셜     | 커뮤니티 게시판/댓글, 팔로우/팔로잉 피드, 관리자 회원 정지·글/댓글 숨김 MVP                                            | `domain/board`, `domain/follow`, `domain/admin`, `004_admin.sql`                  | 김영효 | 12/06 ~ 12/10 |  완료   |
| **3.1**  | 프론트 공통     | 디자인 시스템, `http.js`, `MathContent`, 인증/프로필/커뮤니티/관리자 화면                                              | `AppHeader`, `Login/Signup/MyPage`, `Board/*`, `AdminBoardListView`               | 김영효 | 12/05 ~ 12/09 |  완료   |
| **3.2**  | 프론트 학습     | 3분 진단, 개념 트레일, 문제은행/풀이, 오답 클리닉, 대시보드, AI 로딩 UX                                                | `DiagnosticView`, `Trail/*`, `Problem/*`, `WrongNote/*`, `DashboardView`          | 최경환 | 12/06 ~ 12/09 |  완료   |
| **3.3**  | 데이터 정제     | 실화면·PDF QA 기반 3~5차 SQL 일괄 정제(위·아래첨자, 보기 복원, HTML 방어, 0건 검증)                                    | `clean_math_problems.sql` (`v2.3`, 최종 1,951문항)                                | 최경환 | 12/08 ~ 12/10 |  완료   |
| **3.4**  | UX 고도화       | 모바일 하단 5탭, 인터랙티브 지식 그래프, 칸아카데미·YouTube 개념 영상, 카카오톡 1:1 상담                               | `ConceptTreePanel`, `ConceptVideoPanel`, `KakaoChatButton`                        | 최경환 | 12/09 ~ 12/11 |  완료   |
| **4.1**  | 차별화 기능     | 나만의 오답 시험지 A4 PDF, 대시보드 4탭 · 16주 학습 잔디 · 성취 뱃지 시스템                                            | `WrongNoteExamModal`, `StudyHeatmapCard`, `AchievementBadgesCard`                 | 최경환 | 12/10 ~ 12/11 |  완료   |
| **4.2**  | 웹 연습장       | HTML5 Canvas 손글씨·수식 키패드 연습장(순백 PNG Vision 직결) & 오답 처방전 고도화                                      | `HandwritingPad.vue`, `ProblemSolveView`, `WrongNoteDetailView`                   | 최경환 |     12/11     |  완료   |
| **4.3**  | 결제 · BM       | 토스페이먼츠 SDK v2 결제/승인/환불, 독립 테이블 2종, AI 무료 5회(KST) 쿼터, PRO 배지·뱃지                              | `domain/payment`, `005_payment.sql`, `PricingView`, `UpgradeModal`                | 최경환 | 12/11 ~ 12/12 |  완료   |
| **4.4**  | 챌린지 · 소셜   | 챌린지 5종(`STREAK_SOLVE` 포함)·진행 원장·등급 사다리·출석 달력·토스트, 회원 검색·맞팔·댓글 팔로우                     | `domain/challenge`, `006`·`007` SQL, `challenge_design.md`, 테스트 338건          | 김영효 | 12/13 ~ 12/14 |  완료   |
| **4.5**  | AI 폴백 · 보상  | `ai-server` 3중 폴백(`gemini-gateway` 네이티브 연동 `v0.2.3`), 공식 챌린지 AI 크레딧 보상 연동                         | `llm_client.py`, `ChallengeAiCreditRewardPolicy`, `ChallengeRewardFlowTest`       | 최경환 | 12/14 ~ 12/15 |  완료   |
| **4.6**  | 아케이드 · 문서 | 개념 트레일 1:1 연계 수학 아케이드 5종 구현(45종 뱃지 연동), E2E 증빙 및 설계 문서 최신화                              | `views/arcade/*`, `components/arcade/*`, `docs/qa_e2e_report.md`, `README`        | 최경환 | 12/15 ~ 12/16 |  완료   |
| **5.1**  | 챌린지·커뮤니티 | 챌린지 §15 UX(학습 직행·추천 템플릿·배너·완주 공유), 게시글 좋아요(`008`), 수식 툴바·분할 미리보기, 이미지 첨부(`009`) | `008`·`009` SQL, `MathToolbar.vue`, `ImageAttachButton.vue`, `community_image.md` | 김영효 | 12/15 ~ 12/19 |  완료   |
| **5.2**  | QA · 정제 v2.4  | AI 1순위 `gpt-5.4-mini` 교체(Deprecated 대응), 6차 SQL 정제(`v2.4` 0건 통과), 아케이드 2종 고도화·연타 방지            | `config.py`, `clean_math_problems.sql (v2.4)`, `GeoTransform/SprintGame`          | 최경환 |     12/20     |  완료   |
| **5.2b** | 7차 정제 v2.5   | 실화면 전수 감사 기반 개념 오매핑 153건 재매핑, `ORCA_KR` 오역·`S3`/`KMMLU`/`MMMLU` 수식 보정, 결손 29건 삭제(최종 1,918문항 · 0건 통과) | `clean_math_problems.sql (v2.5)`, 문서·PPT 전면 동기화                            | 최경환 |     12/21     |  완료   |
| **5.2c** | 마이페이지·관리자| 마이페이지 3탭 개편(프로필·내 활동·계정)·탈퇴 비밀번호 본인 확인, 통합 관리자 콘솔(`F1318~F1336`: 신고·문제오류·공지 배너·금칙어·AI 호출 모니터링·활동 로그) | `010~012` SQL, `MyPageView` 3탭, 관리자 화면·API, `api_spec.md`                   | 김영효 |     12/21     |  완료   |
| **5.3**  | AWS 배포 · QA   | AWS 계정 생성 → EC2 인스턴스 → Docker 설치 → 프로젝트 배포 → GitLab 자동 배포(`deploy` 브랜치) 및 배포 환경 E2E 회귀 테스트 | 운영 배포 URL(`re-solve.duckdns.org`), Docker/GitLab CI 설정, 최종 QA 체크리스트  | 김영효(배포) / 공동(QA) | 12/21 ~ 12/22 |  완료   |
| **5.4**  | 최종 보강·리뷰  | 비밀번호 찾기·브랜드 R 로고, 코드 리뷰 핵심 17건(보안·결제·선차감 쿼터·경합·Vision LaTeX), CI `/api/site-notice` 헬스체크·Compose 검증, `StudyAndProblemReviewTest`(총 72개 테스트 통과), 현직 교과서 편집자 검수·전체 문서 동기화 | `ExternalHttp`, `AiQuotaReservation`, `StudyAndProblemReviewTest`, `.gitlab-ci.yml`, `docker-compose.yml`, 전체 문서·PPT 최신화 |  공동  |     12/23     |  완료   |
| **6.1**  | 발표 자료       | 최종 발표 자료(약 8분 분량 14장 PPTX) 제작 및 생성 스크립트 자동화, 시연 계정 및 대표 문제 세팅                         | `docs/ReSolve_Final_Presentation.pptx`, `docs/generate_presentation.py`, `demo_seed.sql` |  공동  | 12/21 ~ 12/23 |  완료   |
| **6.2**  | 리허설 · 제출   | 실서버 통합 오류 테스트, 8분 발표 리허설(타임체크), 라이브 시연 백업 영상 녹화, 최종 저장소 마감                        | 최종 발표 자료, 시연 백업 영상                                                    |  공동  | 12/22 ~ 12/23 | 진행 중 |
| **6.3**  | 최종 발표       | SSAFY 1학기 관통 프로젝트 최종 발표(약 8분) 및 질의응답                                                                 | 발표 완료                                                                         |  공동  |     12/24     |  예정   |