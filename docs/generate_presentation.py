"""
Re:Solve SSAFY 1학기 관통 프로젝트 최종 발표 자료(14장, 16:9 · 8분 발표 최적화) 자동 생성 스크립트
실행:
    pip install python-pptx
    python docs/generate_presentation.py
출력:
    docs/ReSolve_Final_Presentation.pptx
"""

from pathlib import Path
from pptx import Presentation
from pptx.dml.color import RGBColor
from pptx.enum.shapes import MSO_SHAPE
from pptx.enum.text import MSO_ANCHOR, PP_ALIGN
from pptx.util import Inches, Pt

# 브랜드 컬러 팔레트
C_BLUE = RGBColor(0x2F, 0x54, 0xEB)      # 핵심 학습 코발트 블루
C_VIOLET = RGBColor(0x6D, 0x28, 0xD9)    # AI / Vision / PRO 바이올렛
C_EMERALD = RGBColor(0x05, 0x96, 0x69)   # 정복 완료 / 통과
C_AMBER = RGBColor(0xD9, 0x77, 0x06)     # 취약 진단 / 경고
C_RED = RGBColor(0xDC, 0x26, 0x26)       # 페인포인트 / 오답
C_DARK = RGBColor(0x0F, 0x17, 0x2A)      # 제목 / 본문 진한 남색
C_SUB = RGBColor(0x47, 0x55, 0x69)       # 보조 텍스트
C_MUTED = RGBColor(0x94, 0xA3, 0xB8)     # 푸터 / 라벨
C_BG = RGBColor(0xF8, 0xFA, 0xFC)        # 슬라이드 밝은 배경
C_CARD = RGBColor(0xFF, 0xFF, 0xFF)      # 카드 흰색
C_BORDER = RGBColor(0xE2, 0xE8, 0xF0)    # 카드 테두리
C_SOFT_BLUE = RGBColor(0xEE, 0xF2, 0xFF)
C_SOFT_VIOLET = RGBColor(0xF5, 0xF3, 0xFF)
C_SOFT_GREEN = RGBColor(0xEC, 0xFD, 0xF5)
C_SOFT_AMBER = RGBColor(0xFF, 0xFB, 0xEB)

FONT_KR = "Malgun Gothic"


def new_prs():
    prs = Presentation()
    prs.slide_width = Inches(13.333)
    prs.slide_height = Inches(7.5)
    return prs


def set_bg(slide, color):
    bg = slide.background
    fill = bg.fill
    fill.solid()
    fill.fore_color.rgb = color


def add_rect(slide, x, y, w, h, fill_color, border_color=None, rounded=True):
    shape_type = MSO_SHAPE.ROUNDED_RECTANGLE if rounded else MSO_SHAPE.RECTANGLE
    s = slide.shapes.add_shape(shape_type, Inches(x), Inches(y), Inches(w), Inches(h))
    s.fill.solid()
    s.fill.fore_color.rgb = fill_color
    if border_color:
        s.line.color.rgb = border_color
        s.line.width = Pt(1.0)
    else:
        s.line.fill.background()
    return s


def add_text(slide, x, y, w, h, text, size=14, bold=False, color=C_DARK, align=PP_ALIGN.LEFT):
    tb = slide.shapes.add_textbox(Inches(x), Inches(y), Inches(w), Inches(h))
    tf = tb.text_frame
    tf.word_wrap = True
    tf.margin_left = Inches(0.05)
    tf.margin_right = Inches(0.05)
    tf.margin_top = Inches(0.04)
    tf.margin_bottom = Inches(0.04)
    p = tf.paragraphs[0]
    p.alignment = align
    run = p.add_run()
    run.text = text
    run.font.name = FONT_KR
    run.font.size = Pt(size)
    run.font.bold = bold
    run.font.color.rgb = color
    return tb


def add_bullets(slide, x, y, w, h, items, size=12.5, color=C_DARK, space_after=6):
    tb = slide.shapes.add_textbox(Inches(x), Inches(y), Inches(w), Inches(h))
    tf = tb.text_frame
    tf.word_wrap = True
    for idx, item in enumerate(items):
        p = tf.paragraphs[0] if idx == 0 else tf.add_paragraph()
        p.space_after = Pt(space_after)
        if isinstance(item, tuple):
            lead, body = item
            r1 = p.add_run()
            r1.text = f"• {lead}: "
            r1.font.name = FONT_KR
            r1.font.size = Pt(size)
            r1.font.bold = True
            r1.font.color.rgb = C_DARK
            r2 = p.add_run()
            r2.text = body
            r2.font.name = FONT_KR
            r2.font.size = Pt(size)
            r2.font.color.rgb = color
        else:
            r = p.add_run()
            r.text = f"• {item}"
            r.font.name = FONT_KR
            r.font.size = Pt(size)
            r.font.color.rgb = color
    return tb


def add_header(slide, kicker, title, subtitle, page_num, accent=C_BLUE):
    set_bg(slide, C_BG)
    # 상단 포인트 바
    add_rect(slide, 0, 0, 13.333, 0.1, accent, rounded=False)
    # Kicker pill
    pill = add_rect(slide, 0.6, 0.32, 3.0, 0.3, C_SOFT_BLUE if accent == C_BLUE else C_SOFT_VIOLET)
    tf = pill.text_frame
    tf.vertical_anchor = MSO_ANCHOR.MIDDLE
    p = tf.paragraphs[0]
    p.alignment = PP_ALIGN.CENTER
    r = p.add_run()
    r.text = kicker
    r.font.name = FONT_KR
    r.font.size = Pt(9.5)
    r.font.bold = True
    r.font.color.rgb = accent

    add_text(slide, 0.6, 0.68, 12.1, 0.55, title, size=24, bold=True, color=C_DARK)
    add_text(slide, 0.6, 1.2, 12.1, 0.35, subtitle, size=12.5, color=C_SUB)
    # 하단 푸터
    add_text(slide, 0.6, 7.08, 9.5, 0.3, "Re:Solve | 개념 역추적 · Vision AI 수학 성장 플랫폼 (SSAFY 1학기 관통 프로젝트)", size=9.5, color=C_MUTED)
    add_text(slide, 11.7, 7.08, 1.0, 0.3, f"{page_num} / 14", size=9.5, bold=True, color=C_MUTED, align=PP_ALIGN.RIGHT)


def add_card(slide, x, y, w, h, title, items, accent=C_BLUE, bg=C_CARD, title_size=14, body_size=11.5):
    add_rect(slide, x, y, w, h, bg, border_color=C_BORDER)
    add_rect(slide, x, y, w, 0.08, accent, rounded=False)
    add_text(slide, x + 0.18, y + 0.18, w - 0.36, 0.38, title, size=title_size, bold=True, color=accent)
    add_bullets(slide, x + 0.18, y + 0.6, w - 0.36, h - 0.72, items, size=body_size, color=C_SUB, space_after=5)


def add_table(slide, x, y, w, h, headers, rows, header_color=C_BLUE, font_size=10.5):
    table_shape = slide.shapes.add_table(len(rows) + 1, len(headers), Inches(x), Inches(y), Inches(w), Inches(h))
    table = table_shape.table
    for c_idx, head in enumerate(headers):
        cell = table.cell(0, c_idx)
        cell.fill.solid()
        cell.fill.fore_color.rgb = header_color
        cell.vertical_anchor = MSO_ANCHOR.MIDDLE
        p = cell.text_frame.paragraphs[0]
        p.alignment = PP_ALIGN.CENTER
        r = p.add_run()
        r.text = head
        r.font.name = FONT_KR
        r.font.size = Pt(font_size)
        r.font.bold = True
        r.font.color.rgb = C_CARD
    for r_idx, row in enumerate(rows):
        row_bg = C_CARD if r_idx % 2 == 0 else C_BG
        for c_idx, val in enumerate(row):
            cell = table.cell(r_idx + 1, c_idx)
            cell.fill.solid()
            cell.fill.fore_color.rgb = row_bg
            cell.vertical_anchor = MSO_ANCHOR.MIDDLE
            p = cell.text_frame.paragraphs[0]
            p.alignment = PP_ALIGN.LEFT
            r = p.add_run()
            r.text = str(val)
            r.font.name = FONT_KR
            r.font.size = Pt(font_size - 0.5)
            r.font.bold = (c_idx == 0)
            r.font.color.rgb = C_DARK if c_idx == 0 else C_SUB
    return table


def build_deck(output_path: Path):
    prs = new_prs()
    blank = prs.slide_layouts[6]

    # ── Slide 01: Cover ──
    s1 = prs.slides.add_slide(blank)
    set_bg(s1, C_DARK)
    add_rect(s1, 0, 0, 13.333, 0.16, C_BLUE, rounded=False)
    add_rect(s1, 0, 7.34, 13.333, 0.16, C_VIOLET, rounded=False)

    badge = add_rect(s1, 0.9, 1.25, 3.8, 0.42, C_BLUE)
    badge.text_frame.vertical_anchor = MSO_ANCHOR.MIDDLE
    p = badge.text_frame.paragraphs[0]
    p.alignment = PP_ALIGN.CENTER
    r = p.add_run()
    r.text = "SSAFY 1학기 관통 프로젝트 최종 발표"
    r.font.name = FONT_KR
    r.font.size = Pt(12)
    r.font.bold = True
    r.font.color.rgb = C_CARD

    add_text(s1, 0.9, 1.95, 11.5, 1.1, "Re:Solve", size=54, bold=True, color=C_CARD)
    add_text(
        s1, 0.9, 3.05, 11.5, 0.9,
        "틀린 문제의 뿌리 개념까지 찾아 실력으로 완성하는\n지식 그래프 · Vision AI 기반 수학 성장 플랫폼",
        size=22, bold=True, color=RGBColor(0xC7, 0xD2, 0xFE),
    )

    kpis = [
        ("1,918 문항", "중·고·대학 7차 정제·개념 153건 교정"),
        ("1,631 개념 · 3,446 엣지", "WITH RECURSIVE 지식 그래프"),
        ("3중 AI 폴백 v0.2.3", "GMS → Gateway → Gemini API"),
        ("26 Tables · 45종 뱃지", "학습·챌린지·커뮤니티·관리자·결제"),
    ]
    for i, (val, desc) in enumerate(kpis):
        x = 0.9 + i * 2.95
        add_rect(s1, x, 4.45, 2.75, 1.15, RGBColor(0x1E, 0x29, 0x3B), border_color=C_BLUE)
        add_text(s1, x + 0.15, 4.6, 2.45, 0.4, val, size=15.5, bold=True, color=C_CARD)
        add_text(s1, x + 0.15, 5.05, 2.45, 0.45, desc, size=10.2, color=RGBColor(0xCB, 0xD5, 0xE1))

    add_text(s1, 0.9, 6.2, 11.5, 0.5, "팀원: 최경환 (Data · AI · 학습 코어 · 아케이드 · 결제)  |  김영효 (Auth · MyPage · 커뮤니티 · 챌린지 · Admin · AWS 배포)", size=12.8, color=RGBColor(0xE2, 0xE8, 0xF0))
    add_text(s1, 0.9, 6.65, 11.5, 0.4, "발표일: 2026. 12. 24  |  발표 구성: 핵심 소개 + 라이브 시연 (약 8분)", size=11.5, color=C_MUTED)

    # ── Slide 02: Pain Points & Solution ──
    s2 = prs.slides.add_slide(blank)
    add_header(s2, "01 · PROBLEM & SOLUTION", "기획 배경: 왜 오답노트를 써도 수학 성적이 제자리일까?", "단순 정오답 기록과 환각 위험 AI 챗봇의 한계를 구조적으로 해결합니다.", 2)

    pains = [
        ("Pain Point 1 · 원인 없는 오답노트", C_RED, [
            ("현상", "틀린 문제와 해설만 복사해 두어, 정작 어느 선수 개념이 구멍 났는지 모름"),
            ("결과", "비슷한 유형을 시험에서 반복해서 틀림"),
            ("Re:Solve 해법", "1,631개 개념·3,446개 선수 연결 지식 그래프로 뿌리 개념까지 역추적 & 쌍둥이 졸업 인증"),
        ]),
        ("Pain Point 2 · AI 환각 & 과정 채점 부재", C_AMBER, [
            ("현상", "일반 LLM에 수학 문제를 물으면 오계산·정답 끼워맞춤 발생, 풀이 과정 첨삭 불가"),
            ("결과", "학생이 계산 실수인지 개념 부족인지 파악 불가"),
            ("Re:Solve 해법", "DB 기반 결정론적 RAG + 웹 손글씨 연습장/사진 Vision 줄 단위 독립 검산 & 부분점수"),
        ]),
        ("Pain Point 3 · 학습 지속성 & 원가 한계", C_VIOLET, [
            ("현상", "혼자 푸는 문제은행은 작심삼일로 끝나고, 무제한 AI 제공은 API 원가 폭발"),
            ("결과", "이탈률 증가 및 서비스 지속성 저하"),
            ("Re:Solve 해법", "트레일 연계 아케이드 5종 · 챌린지 5종(공식 크레딧 보상) · 무료 5회(KST)+토스 PRO BM 결합"),
        ]),
    ]
    for i, (t, col, items) in enumerate(pains):
        add_card(s2, 0.6 + i * 4.12, 1.8, 3.9, 4.9, t, items, accent=col, title_size=14.5, body_size=12)

    # ── Slide 03: Service Overview & 4-Step Loop ──
    s3 = prs.slides.add_slide(blank)
    add_header(s3, "02 · SERVICE OVERVIEW", "Re:Solve 4단계 자기주도 수학 성장 루프", "진단부터 워밍업, 과정 첨삭, 오답 졸업, 습관 형성과 운영 거버넌스까지 단일 루프로 완성했습니다.", 3)

    steps = [
        ("STEP 1 · 3분 빠른 진단", C_BLUE, [
            "학교급(중·고·대학) 맞춤 5문항",
            "영역별 정답률 · 최취약 영역 산출",
            "맞춤 개념 트레일 즉시 안내",
            "과거 진단 이력 재열람 지원",
        ]),
        ("STEP 2 · 트레일 · 아케이드", C_EMERALD, [
            "11개 영역 학년·학기순 로드맵",
            "트레일 1:1 연계 아케이드 5종",
            "칸아카데미·YouTube 개념 영상",
            "숙련도(미도전/보완/정복) 추적",
        ]),
        ("STEP 3 · 지식그래프 · AI", C_VIOLET, [
            "3단계 선수 개념 방향 그래프",
            "교육과정 RAG 튜터 (gpt-5.4-mini)",
            "웹 손글씨 연습장 · 사진 Vision 채점",
            "부분점수(0~100) · 최초 오류 단계",
        ]),
        ("STEP 4 · 오답졸업 · 보상", C_AMBER, [
            "징검다리 + 쌍둥이 극복 졸업 인증",
            "나만의 A4 오답 시험지·해설지 PDF",
            "챌린지 5종 · 공식 AI 크레딧 보상",
            "16주 잔디 · 45종 뱃지 · 주간 리포트",
        ]),
    ]
    for i, (t, col, items) in enumerate(steps):
        add_card(s3, 0.6 + i * 3.08, 1.85, 2.9, 3.55, t, items, accent=col, title_size=13.5, body_size=11.5)

    add_rect(s3, 0.6, 5.65, 12.13, 1.15, C_SOFT_BLUE, border_color=C_BLUE)
    add_text(s3, 0.85, 5.78, 11.6, 0.32, "커뮤니티 · 마이페이지 · 통합 관리자 콘솔로 실서비스 운영 완결", size=13.5, bold=True, color=C_BLUE)
    add_text(
        s3, 0.85, 6.13, 11.6, 0.58,
        "• 질문방(수식 툴바·분할 미리보기·이미지 첨부·좋아요·신고/금칙어)  • 마이페이지 3탭(프로필·내 활동·계정)  • 관리자 콘솔(회원/신고/문제오류/AI 모니터링/공지 배너)  • 카카오톡 1:1 상담",
        size=11.0, color=C_DARK,
    )

    # ── Slide 04: Architecture & Tech Stack ──
    s4 = prs.slides.add_slide(blank)
    add_header(s4, "03 · ARCHITECTURE & DEPLOY", "시스템 아키텍처 · 기술 스택 & AWS 자동 배포", "Spring Boot가 인증·쿼터·결제·관리자를 중앙 통제하고, AWS EC2 · Docker · GitLab CI/CD로 배포합니다.", 4)

    tiers = [
        ("Frontend (:5173)", C_BLUE, "Vue 3 · Vite · Pinia · KaTeX\nDOMPurify · HTML5 Canvas\nToss SDK v2 · YouTube API v3"),
        ("Backend (:8080)", C_EMERALD, "Spring Boot · MyBatis · Gradle\nSpring Security · Stateless JWT\nGoogle OAuth · SMTP · RestClient"),
        ("AI Server (:8000)", C_VIOLET, "Python FastAPI v0.2.3 · AsyncIO\n1순위 GMS (gpt-5.4-mini / gemini-3.5)\n2순위 Gateway → 3순위 Gemini API"),
        ("Database (:3306)", C_AMBER, "MySQL 8.4 (InnoDB, utf8mb4)\n총 26개 테이블 (001~012 반영)\nWITH RECURSIVE · 행 잠금(FOR UPDATE)"),
    ]
    for i, (name, col, desc) in enumerate(tiers):
        x = 0.6 + i * 3.08
        add_rect(s4, x, 1.8, 2.9, 1.9, C_CARD, border_color=col)
        add_rect(s4, x, 1.8, 2.9, 0.42, col, rounded=False)
        add_text(s4, x + 0.1, 1.85, 2.7, 0.35, name, size=13, bold=True, color=C_CARD, align=PP_ALIGN.CENTER)
        add_text(s4, x + 0.12, 2.3, 2.66, 1.32, desc, size=10.4, color=C_DARK)

    headers = ["연동 계층 / 인프라", "적용 기술 및 핵심 설계 포인트", "담당"]
    rows = [
        ["DB 스키마 & 마이그레이션", "docs/schema.sql + 마이그레이션 001 ~ 012 (총 26개 테이블: 학습·결제·챌린지·커뮤니티·신고·AI로그·공지·금칙어)", "공동"],
        ["인증 · 보안 · 관리자 콘솔", "매 요청 DB 상태·ROLE 검증, 탈퇴 비밀번호 확인, 관리자 F1318~F1336(신고·문제오류·금칙어·공지배너·AI 호출 모니터링)", "김영효"],
        ["AI 3중 폴백 & 비동기 격리", "PyMySQL asyncio.to_thread 격리 + AsyncOpenAI/httpx 비동기 호출, ai_call_log 응답시간·성공/실패 자동 기록", "최경환"],
        ["결제 · 커뮤니티 스토리지", "토스 SDK v2 동적 콜백 + FOR UPDATE/Idempotency-Key 승인 · 이미지 매직바이트/EXIF 보정 및 매시 정리 배치", "공동"],
        ["클라우드 배포 & CI/CD", "AWS 계정 생성 → EC2 인스턴스 → Docker 설치 → 프로젝트 배포 → GitLab 자동 배포 (deploy 브랜치 · KST 고정)", "김영효"],
    ]
    add_table(s4, 0.6, 3.92, 12.13, 2.95, headers, rows, header_color=C_DARK, font_size=10.2)

    # ── Slide 05: Data Pipeline & 7-Stage Cleaning ──
    s5 = prs.slides.add_slide(blank)
    add_header(s5, "04 · DATA ENGINEERING", "데이터 파이프라인 & 7차 정제 성과 (v2.0 → v2.5)", "'AI 성능보다 데이터 품질이 신뢰도를 결정한다' — SELECT 탐지 · 수학적 검산 · 개념 재매핑 · 0건 회귀 검증", 5)

    headers5 = ["단계", "수행 스크립트", "핵심 정제 내역", "문항 수"]
    rows5 = [
        ["1차 수집·통합", "jsontocsv1.ipynb", "AI Hub(S3) + KMMLU + Orca-Math + MMMLU 통합, 이미지 필수 ~400건 제거", "2,010건"],
        ["2차 무결성 보정 (v2.0)", "build_math_dataset.ipynb", "HTML 표 손상 34건 제거, 2022 교육과정 영역 217건 교정, 학년별 TF-IDF 재매핑", "1,976건"],
        ["3차 실화면 QA (v2.1)", "clean_math_problems.sql", "OCR 오타·⑤ 중복 정리, KMMLU 여집합/거듭제곱(1~3자리) 위첨자, 불량 20건 FK 보호 삭제", "1,956건"],
        ["4차 정밀 QA (v2.2)", "clean_math_problems.sql", "수열 a₂² vs a₂₂ 검산 선교정, MMMLU 보기 $ 43건 래핑, 엑셀 날짜(2-Jan) 8건 복원, 5건 삭제", "1,951건"],
        ["5~6차 PDF·대학수식 (v2.3~2.4)", "clean_math_problems.sql", "<b HTML 방어·소수점 OCR 공백 제거, 대학수학 ASCII 수식(sqrt/^/_) KaTeX 정제·화폐 $ 충돌 8건 교정", "1,947건*"],
        ["7차 전수 감사·개념 교정 (v2.5)", "clean_math_problems.sql", "S3/KMMLU/MMMLU/ORCA_KR 수식·오역 교정, 개념 오매핑 153건 재매핑, 결손·오류 29건 삭제 → 0건 통과", "1,918건"],
    ]
    add_table(s5, 0.6, 1.72, 12.13, 3.48, headers5, rows5, header_color=C_BLUE, font_size=9.8)

    add_card(
        s5, 0.6, 5.38, 5.9, 1.5, "마스터 DB 구성 (3NF 정규화 · utf8mb4)",
        [
            ("개념 사전 · 그래프", "math_concepts 1,631건 · math_concept_edges 3,446건 (from=상위 → to=선수)"),
            ("학교급 분포", "중학교 794 · 고등학교 924 · 대학교 200 = 총 1,918문항 (*클린 DB 기준)"),
        ],
        accent=C_EMERALD, title_size=12.5, body_size=10.5,
    )
    add_card(
        s5, 6.83, 5.38, 5.9, 1.5, "수학적 검산 · 현직 교과서 편집자 검수",
        [
            ("개념 교정 · 0건 검증", "오매핑 153건 재매핑 · 결손 29건 삭제, 확장 회귀 검증(수식·보기·결손) 0건"),
            ("현직 편집자 피드백", "고교 공통수학2 · 미적분1 교과서 편집자 검수 결과, 해설 퀄리티·표현 오류 양호"),
        ],
        accent=C_VIOLET, title_size=12.5, body_size=10.3,
    )

    # ── Slide 06: AI Engineering & RAG Pipeline ──
    s6 = prs.slides.add_slide(blank)
    add_header(s6, "05 · AI PIPELINE & RAG", "AI 호출 파이프라인 · 결정론적 RAG & 프롬프트 엔지니어링", "FE→BE 선차감/환불→FastAPI 3중 폴백 파이프라인, WITH RECURSIVE RAG, 역할별 프롬프트 가드레일", 6, accent=C_VIOLET)

    add_card(
        s6, 0.6, 1.75, 5.9, 2.55, "1. AI 호출 파이프라인 & 3중 폴백 (v0.2.3)",
        [
            ("중앙 통제 파이프라인", "Vue3 → Spring Boot(FOR UPDATE 쿼터 선차감·실패 환불) → FastAPI 비동기 중계"),
            ("역할별 모델 이원화", "1순위 GMS(텍스트 gpt-5.4-mini · Vision gemini-3.5-flash) → 2순위 Gateway → 3순위 Gemini"),
            ("타임아웃 예약 · 관측", "단계별 15초 폴백 예약(전체 55초) · ai_call_log 응답시간/실패율 실시간 추적"),
        ],
        accent=C_VIOLET, title_size=13.2, body_size=10.6,
    )
    add_card(
        s6, 6.83, 1.75, 5.9, 2.55, "2. 결정론적 지식 그래프 RAG 아키텍처",
        [
            ("왜 벡터 대신 그래프 RAG?", "임베딩 유사도 근사 대신 MySQL WITH RECURSIVE로 정확한 교육과정 선수 트리(depth 0~3) 추출"),
            ("구조화 컨텍스트 주입", "[문제 본문·보기·정답] + [학생 답안·질문] + [Depth 0~3 선수 개념 설명]을 프롬프트에 주입"),
            ("RAG 입력 품질 방어", "7차 정제(개념 오매핑 153건 교정·결손 29건 제거)로 오진단 원천 차단"),
        ],
        accent=C_BLUE, title_size=13.2, body_size=10.6,
    )
    add_card(
        s6, 0.6, 4.5, 12.13, 2.35, "3. 프롬프트 엔지니어링 가드레일 & 출력 파싱 안정성",
        [
            ("RAG 튜터 5대 가드레일", "① 독립 검산 우선(정답 끼워맞춤 금지) ② 결손 문항 정직 안내 ③ 대학수학 무관 고교 개념 배제 ④ 학생 질문 우선 ⑤ KaTeX $...$ 규격 강제"),
            ("Vision 3단계 채점 프롬프트", "① 획 모양 우선 정밀 OCR(모범 해설 복사 금지) → ② 줄 단위 대입 독립 검산 → ③ 부분점수(0~100)·최초 오류 단계 JSON 출력"),
            ("전처리 & 파싱 방어", "연습장 격자 제거 순백 PNG(1.5x) 전송 · _LATEX_COLLISION_RE(\\rightarrow·\\theta_1·\\underline) 자동 복구 · 파싱 실패 시 502 및 쿼터 자동 환불"),
        ],
        accent=C_EMERALD, title_size=13.2, body_size=10.8,
    )

    # ── Slide 07: Core Features 1 (Kyeonghwan) ──
    s7 = prs.slides.add_slide(blank)
    add_header(s7, "06 · CORE FEATURES ①", "핵심 학습 코어 · 개념 영상 · 수학 아케이드 5종", "학생의 풀이 동선 끝까지 고민한 에듀테크 특화 UX와 인터랙티브 도구 (최경환 담당)", 7)

    feats1 = [
        ("웹 손글씨 연습장 & Vision 채점", C_VIOLET, [
            "Pointer Events 벡터 Canvas (마우스·터치·펜)",
            "펜 3색·지우개·Ctrl+Z/Y·수식 기호 키패드",
            "격자 제거 순백 PNG 직결 / 25MB 사진 2000px 압축",
            "오답 처방전 내 쌍둥이 접이식 연습장 재사용",
        ]),
        ("지식 그래프 · YouTube 영상 · 시험지 PDF", C_BLUE, [
            "방향 SVG 지식 그래프 (드래그·줌·구멍 펄스)",
            "YouTube v3 medium 필터(#shorts 차단) + 교육 채널 스코어링 + localStorage v2 캐싱",
            "오답 다중 선택 → A4 1·2단 시험지·해설지 PDF",
            "카카오톡 채널 1:1 상담 (모바일 탭바·인쇄 회피)",
        ]),
        ("트레일 연계 아케이드 5종 & 45종 뱃지", C_EMERALD, [
            "수식 워들 · 그래프 저격수 · 도형 변환 랩 · 통계 밸런스 · 60초 스프린트",
            "도형 4종/y=x 대칭/Par 난이도 · 대학수학 32 OX+동적 계산 & 연타 방지",
            "트레일 ↔ 아케이드 영역별 1:1 양방향 직결",
            "대시보드 4탭 · 16주 학습 잔디 · 45종 뱃지(Lv.1~6)",
        ]),
    ]
    for i, (t, col, items) in enumerate(feats1):
        add_card(s7, 0.6 + i * 4.12, 1.8, 3.9, 4.95, t, items, accent=col, title_size=13.5, body_size=11.5)

    # ── Slide 08: Core Features 2 (Yeonghyo) ──
    s8 = prs.slides.add_slide(blank)
    add_header(s8, "07 · CORE FEATURES ②", "인증 · 마이페이지 3탭 · 챌린지 · 커뮤니티 · 통합 관리자", "설계 문서 기반 상태 전이 · 동시성 제어 · 실서비스 운영 거버넌스 완결 (김영효 담당)", 8, accent=C_EMERALD)

    feats2 = [
        ("인증 · 마이페이지 3탭 · 통합 관리자", C_BLUE, [
            "이메일 6자리 SHA-256 인증 · 비밀번호 찾기 · Google OAuth · 탈퇴 시 비밀번호 확인 & 복구",
            "마이페이지 3탭 개편(프로필 · 내 활동[작성 글/댓글/참여 챌린지] · 계정/멤버십)",
            "관리자 콘솔(F1318~F1336): 회원 정지 · 글/댓글/문제 오류 신고 · 문제 비활성/수정",
            "서비스 공지 배너 · 게시판 금칙어 · AI 호출 모니터링 · 관리자 활동 로그(010~012)",
        ]),
        ("학습 습관 챌린지 (5종 · 등급 · UX)", C_EMERALD, [
            "5종 유형(문제·정답·출석·오답·연속 풀기) + GoalRule 전략 패턴 확장 구조",
            "진행 원장(UNIQUE) + 잠금 순서 고정(교착 0건)",
            "브론즈~마스터 등급 사다리 · 출석 달력 · 랭킹",
            "추천 템플릿 칩 6종 · 배너 기본 대체 · 바로 학습 CTA · 완주 인증글 공유",
        ]),
        ("커뮤니티 수식 툴바 · 이미지 · 좋아요", C_VIOLET, [
            "LaTeX 수식 툴바(MathToolbar · IME 조합 안전) & 좌우 분할 실시간 미리보기",
            "글(10장)·댓글(2장) 이미지 첨부(붙여넣기·드래그 · ![사진 N] 토큰 · 하단 썸네일)",
            "매직 바이트 판별 · EXIF 보정 · 2048px 리사이즈 · 매시 15분 고아 파일 정리 배치",
            "게시글 좋아요(uk_board_like) · 인기순 정렬 · 신고 버튼 & 금칙어 자동 차단",
        ]),
    ]
    for i, (t, col, items) in enumerate(feats2):
        add_card(s8, 0.6 + i * 4.12, 1.8, 3.9, 4.95, t, items, accent=col, title_size=13.2, body_size=11.0)

    # ── Slide 09: Business Model & Payment Architecture ──
    s9 = prs.slides.add_slide(blank)
    add_header(s9, "08 · BUSINESS MODEL & PAYMENT", "지속 가능한 BM: AI 무료 쿼터 · 토스페이먼츠 · 공식 챌린지 보상", "핵심 학습은 평생 무료, API 원가가 발생하는 AI는 Freemium + 노력 보상(크레딧)으로 선순환 설계", 9, accent=C_VIOLET)

    add_card(
        s9, 0.6, 1.75, 5.9, 3.05, "토스페이먼츠 SDK v2 · 3단계 안전 결제",
        [
            ("독립 테이블 설계", "기존 member 무변경, 005_payment.sql(member_membership, payment_order)"),
            ("1단계 준비(prepare)", "서버 공식 가격으로 orderId 발급 (학생 맞춤 PRO 7/30/90일 · 크레딧 15/55회)"),
            ("2단계 승인(confirm)", "FOR UPDATE 행 락 + 서버 금액 위변조 검증 + Idempotency-Key 멱등 승인"),
            ("3단계 환불(cancel)", "토스 취소 연동 + 지급 PRO/크레딧 안전 회수 (부분 사용 크레딧 400 차단)"),
        ],
        accent=C_BLUE, title_size=13.5, body_size=11,
    )
    add_card(
        s9, 6.83, 1.75, 5.9, 3.05, "AI 쿼터 차감 & 공식 챌린지 보상 결합",
        [
            ("차감 우선순위", "PRO 무제한 → KST 자정 무료 5회 → 영구 크레딧 → 소진 시 402 모달 팝업"),
            ("ChallengeRewardPolicy 확장", "챌린지 코드를 건드리지 않고 payment 도메인 @Primary 구현체로 결합"),
            ("어뷰징 원천 차단", "유저 개설 1~4문제 챌린지는 크레딧 0, 공식 챌린지(is_official=1) 한정 지급"),
            ("노력 보상", "공식 챌린지 GOLD(+1) · 완주(+2) 크레딧 동일 트랜잭션 적립 + 축하 토스트"),
        ],
        accent=C_VIOLET, title_size=13.5, body_size=11,
    )

    headers9 = ["상품 코드", "상품명", "가격", "제공 혜택", "타겟"]
    rows9 = [
        ["PASS_7D", "시험기간 7일 집중 패스", "2,900원", "7일간 AI 튜터·Vision·리포트 무제한", "내신/중간·기말 직전"],
        ["PRO_30D", "Re:Solve PRO 30일 패스", "5,900원", "30일 AI 무제한 + PRO 배지·스페셜 뱃지", "꾸준한 자기주도 학습자"],
        ["PRO_90D", "한 학기 90일 PRO 패스", "13,900원", "90일 AI 무제한 (월 4,633원, 21% 절감)", "장기 성적 향상 목표"],
        ["CREDIT_15 / 50", "영구 AI 크레딧 15 / 55회", "1,900 / 4,900원", "만료 없는 영구 AI 크레딧 (공식 챌린지 보상과 합산)", "가볍게 필요한 만큼 사용"],
    ]
    add_table(s9, 0.6, 5.0, 12.13, 1.9, headers9, rows9, header_color=C_DARK, font_size=10)

    # ── Slide 10: 8-Min Live Demo & AWS CI/CD Deployment Pipeline ──
    s10 = prs.slides.add_slide(blank)
    add_header(s10, "09 · LIVE DEMO & DEPLOYMENT", "라이브 시연 동선 (3분) & AWS 자동 배포 파이프라인", "별도 캡처 없이 핵심 5개 장면을 라이브 시연하며, AWS EC2 · Docker · GitLab CI/CD로 배포합니다.", 10)

    demos = [
        ("Scene 1 · 진단 & 아케이드", "3분 진단 결과 → 취약 영역 트레일 → '워밍업 게임' 클릭 → 도형 변환 랩/그래프 저격수 직결 시연"),
        ("Scene 2 · 웹 연습장 Vision", "풀이 화면에서 웹 손글씨·수식 연습장 필기 → 격자 제거 순백 PNG 전송 → 줄 단위 검산·부분점수 첨삭"),
        ("Scene 3 · 쿼터 소진 & PRO 결제", "5회 소진 후 402 업그레이드 모달 → 토스페이먼츠 테스트 결제 승인 → 헤더 '✦ PRO' 즉시 점등"),
        ("Scene 4 · 공식 챌린지 보상", "공식 챌린지(3/4) '바로 학습하러 가기' → 1문제 제출 → 완주 + AI 크레딧 +2 축하 토스트 & 완주 공유"),
        ("Scene 5 · 커뮤니티 · 관리자", "수식 툴바·이미지 글 작성 → 오답 시험지 PDF · 대시보드 16주 잔디/뱃지 → 관리자 신고·공지·AI 모니터링"),
    ]
    for i, (st, sd) in enumerate(demos):
        y = 1.75 + i * 1.0
        add_rect(s10, 0.6, y, 7.35, 0.86, C_CARD, border_color=C_BORDER)
        add_rect(s10, 0.6, y, 0.12, 0.86, C_BLUE if i % 2 == 0 else C_VIOLET, rounded=False)
        add_text(s10, 0.85, y + 0.08, 6.95, 0.3, st, size=12.2, bold=True, color=C_DARK)
        add_text(s10, 0.85, y + 0.4, 6.95, 0.4, sd, size=10.3, color=C_SUB)

    # 우측: AWS · Docker · GitLab 자동 배포 파이프라인 (5단계) + 8분 타임배분
    add_rect(s10, 8.2, 1.75, 4.53, 3.65, C_CARD, border_color=C_EMERALD)
    add_rect(s10, 8.2, 1.75, 4.53, 0.44, C_EMERALD, rounded=False)
    add_text(s10, 8.35, 1.81, 4.23, 0.32, "AWS · Docker · GitLab 배포 파이프라인", size=12.5, bold=True, color=C_CARD, align=PP_ALIGN.CENTER)

    deploy_steps = [
        ("1. AWS 계정 & 보안그룹", "IAM/계정 세팅 · 인바운드(80/443/22) 정책 구성"),
        ("2. EC2 인스턴스 생성", "Ubuntu Linux 서버 프로비저닝 · 고정 IP · SSH"),
        ("3. Docker 환경 설치", "Docker Engine & Compose 구성 (FE·BE·AI·DB)"),
        ("4. 프로젝트 실서버 배포", "컨테이너 빌드 · .env 시크릿 주입 · KST 고정"),
        ("5. GitLab 자동 배포", "main 검증 후 deploy 브랜치 반영 · CI/CD 자동화"),
    ]
    for i, (d_title, d_desc) in enumerate(deploy_steps):
        dy = 2.3 + i * 0.6
        add_rect(s10, 8.38, dy, 4.17, 0.5, C_SOFT_GREEN if i % 2 == 0 else C_BG, border_color=C_BORDER)
        add_text(s10, 8.48, dy + 0.03, 4.0, 0.22, d_title, size=10.2, bold=True, color=C_EMERALD)
        add_text(s10, 8.48, dy + 0.24, 4.0, 0.22, d_desc, size=9.2, color=C_SUB)

    add_rect(s10, 8.2, 5.56, 4.53, 1.05, C_SOFT_BLUE, border_color=C_BLUE)
    add_text(s10, 8.38, 5.66, 4.17, 0.28, "8분 발표 타임배분 가이드", size=11.5, bold=True, color=C_BLUE)
    add_text(
        s10, 8.38, 5.96, 4.17, 0.58,
        "• 기획·아키텍처·데이터(v2.5)·AI (3.5분)\n• 핵심 5-Scene 라이브 시연 (3.5분) · QA/회고 (1분)",
        size=9.8, color=C_DARK,
    )

    # ── Slide 11: QA & Verification ──
    s11 = prs.slides.add_slide(blank)
    add_header(s11, "10 · QUALITY ASSURANCE", "품질 보증(QA) · 자동화 테스트 & 동시성 검증", "단위·통합 테스트, 병렬 동시성 부하, 현직자 검수, DB 0건 회귀 검증, 11종 설계 문서로 완성도를 입증했습니다.", 11, accent=C_EMERALD)

    qa_cards = [
        ("Backend JUnit 5 · 코드 리뷰", "PASS", C_EMERALD, "인증·비밀번호 찾기·관리자·챌린지·결제 전체 단위 테스트 통과 + 코드 리뷰 핵심 17건(미제출 정답 차단·외부 호출 타임아웃·AI 선차감 쿼터·결제 안정성) 반영"),
        ("동시성 & HTTP 검증", "교착 0건", C_BLUE, "동일 문제 20건 동시 제출(+1 보장), 정원 1자리 10명 경합(1성공/9 409), AI 쿼터 FOR UPDATE 선차감·실패 환불로 동시 요청 초과 차단, HTTP 58/58"),
        ("Frontend · DB · 현직자 검수", "검수 양호", C_VIOLET, "Vite 프로덕션 빌드 통과, SQL v2.5 확장 회귀 0건(개념 153건 교정), 현직 고교 공통수학2·미적분1 교과서 편집자 피드백(해설 퀄리티·수학적 표현 오류 양호)"),
        ("설계 문서 동기화", "11종 완비", C_AMBER, "요구사항(v1.3)·유스케이스·WBS(v1.4)·화면(v1.4)·DB(26 Tables, 001~012)·API(v1.13, F1318~F1336)·AI(v1.4)·파이프라인(v2.5)·E2E(v1.3)·챌린지·이미지 설계서"),
    ]
    for i, (t, stat, col, body) in enumerate(qa_cards):
        col_i, row_i = i % 2, i // 2
        x = 0.6 + col_i * 6.2
        y = 1.8 + row_i * 2.55
        add_rect(s11, x, y, 5.93, 2.3, C_CARD, border_color=C_BORDER)
        add_rect(s11, x, y, 5.93, 0.08, col, rounded=False)
        add_text(s11, x + 0.2, y + 0.2, 3.8, 0.4, t, size=14.5, bold=True, color=C_DARK)
        pill = add_rect(s11, x + 4.3, y + 0.18, 1.4, 0.36, col)
        pill.text_frame.vertical_anchor = MSO_ANCHOR.MIDDLE
        p = pill.text_frame.paragraphs[0]
        p.alignment = PP_ALIGN.CENTER
        r = p.add_run()
        r.text = stat
        r.font.name = FONT_KR
        r.font.size = Pt(11)
        r.font.bold = True
        r.font.color.rgb = C_CARD
        add_text(s11, x + 0.2, y + 0.72, 5.53, 1.4, body, size=11.0, color=C_SUB)

    # ── Slide 12: Troubleshooting TOP 4 ──
    s12 = prs.slides.add_slide(blank)
    add_header(s12, "11 · TROUBLESHOOTING", "핵심 기술적 도전 & 트러블슈팅 TOP 4", "개발 및 실화면 QA 중 마주한 복합 장애를 근본 원인 분석과 구조적 설계로 해결했습니다.", 12, accent=C_AMBER)

    headers12 = ["이슈 영역", "발생 문제 (Symptom)", "근본 원인 & 구조적 해결", "검증 결과"]
    rows12 = [
        ["1. 수학 DB 수식·개념 오매핑", "수열 a22·대학수학 ASCII·화폐 $ 충돌 및 외부셋 개념 오매핑·수식 증발 문항 잔존", "수학적 검산 선교정 + 7차 멱등 SQL(v2.5)로 개념 153건 재매핑 · 결손 29건 삭제", "1,918문항 확장 회귀 검증 0건 통과"],
        ["2. AI 모델 종료 & 503 동시 장애", "QA 중 1순위 gpt-5-mini 404(Deprecated) + 2순위 공용 Gateway 503 동시 발생", "3중 폴백이 3순위 개인 Gemini로 무중단 200 OK 방어 후, 1순위를 gpt-5.4-mini로 즉시 승격", "서비스 무중단 실전 입증 & 1순위 복구"],
        ["3. 챌린지 동시 제출·삭제 경합", "중복 제출 시 +2 카운트, 삭제↔제출 및 백필 INSERT..SELECT 간 DB 교착 위험", "원장 UNIQUE+INSERT IGNORE, 행 잠금 순서 통일(challenge→participant→ledger), SELECT 분리", "병렬 20건 테스트 교착 0건 · 정확 집계"],
        ["4. Vision JSON 내 LaTeX 깨짐", "Vision JSON 응답의 \\rightarrow, \\theta_1, \\frac, \\times가 제어문자로 깨져 파싱 실패", "JSON 이스케이프 기반 _LATEX_COLLISION_RE 자동 복구 파서 + 부분점수 정규화 도입", "수식 깨짐 차단 · 실패 시 502 환불"],
    ]
    add_table(s12, 0.6, 1.85, 12.13, 4.85, headers12, rows12, header_color=C_AMBER, font_size=10.5)

    # ── Slide 13: Impact & Future Roadmap ──
    s13 = prs.slides.add_slide(blank)
    add_header(s13, "12 · IMPACT & ROADMAP", "기대효과 및 향후 발전 계획", "단기 성적 향상을 넘어 지속 가능한 에듀테크 플랫폼으로의 확장 로드맵을 제시합니다.", 13)

    add_card(
        s13, 0.6, 1.8, 5.9, 4.9, "기대효과 (학습자 · 운영 · 비즈니스)",
        [
            ("학습자 측면", "막연한 반복 풀이 대신 뿌리 개념 역추적과 과정 첨삭으로 학습 효율 극대화, 아케이드·챌린지·45종 뱃지로 꾸준한 수학 루틴 형성"),
            ("교육 콘텐츠 측면", "7차 정제·개념 교정된 1,918문항·1,631개 개념 지식 그래프를 통해 중·고·대학 수학을 단일 플랫폼에서 연속 학습"),
            ("비즈니스·운영 측면", "Freemium 무료 5회 + 토스 PRO/크레딧 + 공식 챌린지 노력 보상 + 통합 관리자 콘솔(신고·금칙어·AI 모니터링)로 자생적 운영 기반 확보"),
        ],
        accent=C_BLUE, title_size=14, body_size=11.8,
    )
    add_card(
        s13, 6.83, 1.8, 5.9, 4.9, "향후 발전 로드맵",
        [
            ("Phase 1 · 학습 경험 고도화", "강의 시청 시간 기반 STREAK_LECTURE 챌린지 활성화, 손글씨→LaTeX 실시간 변환, 오답노트 영역 필터 확장"),
            ("Phase 2 · 소셜 · 게이미피케이션", "아케이드 서버 랭킹 & 1:1 실시간 수리 스프린트 매칭, 챌린지 시즌제 & 학급/스터디 그룹 대항전"),
            ("Phase 3 · 인프라 · AI 고도화", "AWS EC2 + Docker + GitLab CI/CD 무중단 배포 고도화(OCI 병렬 백업 검토), S3+CDN 전환, 개인화 취약 개념 기반 AI 쌍둥이 문항 동적 생성"),
        ],
        accent=C_VIOLET, title_size=14, body_size=11.8,
    )

    # ── Slide 14: Retrospective & Q&A ──
    s14 = prs.slides.add_slide(blank)
    set_bg(s14, C_DARK)
    add_rect(s14, 0, 0, 13.333, 0.14, C_BLUE, rounded=False)
    add_rect(s14, 0, 7.36, 13.333, 0.14, C_VIOLET, rounded=False)

    add_text(s14, 0.8, 0.65, 11.7, 0.7, "팀 회고 & Q&A", size=32, bold=True, color=C_CARD)
    add_text(s14, 0.8, 1.3, 11.7, 0.4, "명확한 설계 계약과 인터페이스로 4개 기술 계층을 2인이 완성한 풀스택 협업 여정", size=14, color=RGBColor(0x94, 0xA3, 0xB8))

    add_rect(s14, 0.8, 1.95, 5.65, 3.45, RGBColor(0x1E, 0x29, 0x3B), border_color=C_BLUE)
    add_text(s14, 1.05, 2.15, 5.15, 0.4, "최경환 · Data / AI / 학습 코어 / 아케이드 / 결제", size=14.2, bold=True, color=RGBColor(0x93, 0xC5, 0xFD))
    add_text(
        s14, 1.05, 2.65, 5.15, 2.65,
        "• 7차 정제(개념 153건 교정)로 데이터 적재·정제의 중요성을 체감, 대학 수학 공식 개념 트리 부재로 완전 연결을 못 한 아쉬움\n\n"
        "• WITH RECURSIVE RAG·3중 폴백 구축 및 현직 교과서 편집자 해설 검수로 AI 파이프라인의 신뢰도 확인\n\n"
        "• 다양한 레퍼런스 기반 UI/프론트엔드 완성도 고민과 설문·피드백 정량 지표 확보의 중요성을 깨달음",
        size=10.8, color=RGBColor(0xE2, 0xE8, 0xF0),
    )

    add_rect(s14, 6.88, 1.95, 5.65, 3.45, RGBColor(0x1E, 0x29, 0x3B), border_color=C_EMERALD)
    add_text(s14, 7.13, 2.15, 5.15, 0.4, "김영효 · Auth / MyPage / 커뮤니티 / 챌린지 / Admin / 배포", size=13.5, bold=True, color=RGBColor(0x6E, 0xE7, 0xB7))
    add_text(
        s14, 7.13, 2.65, 5.15, 2.55,
        "• 상태 전이표·잠금 순서·예외 규칙을 선설계해 챌린지·커뮤니티·마이페이지 3탭·통합 관리자(010~012)까지 안정 완수\n\n"
        "• 진행 원장 유니크 키와 행 잠금 순서 통일로 병렬 동시성 교착 0건 증명\n\n"
        "• ChallengeRewardPolicy 결합 및 AWS EC2 · Docker · GitLab 자동 배포 파이프라인 구축 경험",
        size=11.3, color=RGBColor(0xE2, 0xE8, 0xF0),
    )

    add_text(s14, 0.8, 5.85, 11.7, 0.7, "감사합니다. 질문 받겠습니다!  |  Q & A", size=26, bold=True, color=C_CARD, align=PP_ALIGN.CENTER)
    add_text(s14, 0.8, 6.65, 11.7, 0.4, "Re:Solve — 틀린 문제의 뿌리 개념까지 찾아 실력으로 완성하는 수학 성장 플랫폼", size=11.5, color=C_MUTED, align=PP_ALIGN.CENTER)

    output_path.parent.mkdir(parents=True, exist_ok=True)
    prs.save(str(output_path))
    print(f"PPT 생성 완료: {output_path.resolve()}")


if __name__ == "__main__":
    build_deck(Path("docs/ReSolve_Final_Presentation.pptx"))