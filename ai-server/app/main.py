import asyncio
import base64
import json
import logging
import re
from contextlib import asynccontextmanager
from datetime import date, timedelta
from fastapi import FastAPI, File, Form, HTTPException, UploadFile
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel
from app.core.db import (
    fetch_problem_and_prereqs,
    fetch_recommended_problems,
    fetch_weekly_study_summary,
)
from app.core.llm_client import call_llm, close_llm_clients

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(name)s: %(message)s",
)
logger = logging.getLogger(__name__)


@asynccontextmanager
async def lifespan(_app: FastAPI):
    yield
    await close_llm_clients()


app = FastAPI(title="Re:Solve AI Server", version="0.2.1", lifespan=lifespan)

# Spring Boot(8080) & Vue 3(5173) CORS 허용
app.add_middleware(
    CORSMiddleware,
    allow_origins=["http://localhost:8080", "http://localhost:5173"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


class TutorRequest(BaseModel):
    problem_id: int
    submitted_answer: str | None = None
    student_question: str | None = None


class WeeklyReportRequest(BaseModel):
    member_id: int
    days: int = 7


_LATEX_COLLISION_RE = re.compile(
    r'(?<!\\)\\(times|text|theta|tan|to|tau|triangle|frac|forall|beta|binom|begin|bar|big|right|rho|neq|ne|nabla|nu|not)\b'
)
_NUMBER_RE = re.compile(r"-?\d+(?:\.\d+)?")


def _extract_json_block(text: str) -> dict | None:
    """LLM 응답에서 JSON 추출 + LaTeX 이스케이프 충돌(\times, \frac 등) 자동 복구"""
    cleaned = text.strip()
    fenced = re.search(r"```(?:json)?\s*(\{.*?\})\s*```", cleaned, re.DOTALL)
    candidate = fenced.group(1) if fenced else cleaned
    candidate = _LATEX_COLLISION_RE.sub(r'\\\\\1', candidate)

    for attempt in range(2):
        target = candidate if attempt == 0 else re.sub(r'(?<!\\)\\(?!["\\/bfnrtu])', r'\\\\', candidate)
        try:
            return json.loads(target)
        except json.JSONDecodeError:
            brace = re.search(r"(\{.*\})", target, re.DOTALL)
            if brace:
                try:
                    return json.loads(brace.group(1))
                except json.JSONDecodeError:
                    pass
    logger.warning("Vision JSON 응답 파싱 실패 — 원문 텍스트로 폴백합니다.")
    return None


def safe_parse_score(raw_score, default: int = 0) -> int:
    """LLM이 '85점', '85/100', None 등을 반환해도 0~100 정수로 안전 변환"""
    if raw_score is None or isinstance(raw_score, bool):
        return default
    if isinstance(raw_score, (int, float)):
        return max(0, min(100, int(round(raw_score))))
    match = _NUMBER_RE.search(str(raw_score).strip())
    if not match:
        return default
    try:
        return max(0, min(100, int(round(float(match.group(0))))))
    except ValueError:
        return default


@app.get("/health")
async def health_check():
    return {"status": "ok", "service": "resolve-ai-server", "version": "0.2.1"}


# ============================================================================
# 1. 쌍둥이 & 징검다리 문제 추천 API
# ============================================================================
@app.get("/api/ai/recommend/{problem_id}")
async def recommend_problems(problem_id: int):
    problem, prereqs = await asyncio.to_thread(fetch_problem_and_prereqs, problem_id)
    if not problem:
        raise HTTPException(status_code=404, detail="문제를 찾을 수 없습니다.")

    prereq_ids = [c["concept_id"] for c in prereqs if c["depth"] >= 1]
    twins, stepping_stones = await asyncio.to_thread(
        fetch_recommended_problems,
        problem_id=problem_id,
        concept_id=problem["concept_id"],
        prereq_ids=prereq_ids,
    )
    return {
        "problem_id": problem_id,
        "core_concept": {"concept_id": problem["concept_id"], "name": problem["concept_name"]},
        "prerequisite_tree": prereqs,
        "twin_problems": twins,
        "stepping_stone_problems": stepping_stones,
    }


# ============================================================================
# 2. 선수 개념 역추적 RAG 튜터 API
# ============================================================================
@app.post("/api/ai/tutor/diagnose")
async def rag_tutor_diagnose(req: TutorRequest):
    problem, prereqs = await asyncio.to_thread(fetch_problem_and_prereqs, req.problem_id)
    if not problem:
        raise HTTPException(status_code=404, detail="문제를 찾을 수 없습니다.")

    prereq_context = "\n".join(
        f"- [Depth {c['depth']}] {c['name']} ({c['semester']}): {c['description'] or '설명 없음'}"
        for c in prereqs
    )

    system_prompt = (
        "당신은 한국 중·고·대학 수학 전문 AI 튜터 'Re:Solve'입니다. "
        "제공된 [선수 개념 트리]를 근거로 환각 없이 친절하게 오답 원인을 진단하고, "
        "LaTeX 수식($...$)을 사용해 단계별 풀이와 복습해야 할 선수 개념을 Markdown으로 안내하세요."
    )
    user_prompt = f"""
[문제 정보]
- 학년/영역/난이도: {problem['school']} {problem['grade']} / {problem['category']} / {problem['difficulty']}
- 문제 본문: {problem['question_text']}
- 보기: {problem['choices'] or '주관식'}
- 정답: {problem['answer']}
- 기존 해설: {problem['solution'] or '없음 (직접 단계별 풀이 작성 필요)'}

[학생 제출 정보]
- 학생 답안: {req.submitted_answer or '미제출'}
- 추가 질문: {req.student_question or '어느 개념이 부족해서 틀렸는지와 단계별 풀이를 알려줘.'}

[지식 그래프 기반 선수 개념 트리 (Depth 0 = 핵심 개념, Depth 1~3 = 선수 개념)]
{prereq_context}

위 정보를 바탕으로 다음 3개 섹션으로 답변하세요:
1. **오답 원인 & 부족한 선수 개념 진단** (트리에서 가장 중요한 선수 개념 1~2개 짚어주기)
2. **단계별 친절한 풀이** (수식은 LaTeX 사용)
3. **다음 학습 팁** (핵심 개념 복습 포인트)
"""

    feedback, used_model = await call_llm(
        messages=[
            {"role": "system", "content": system_prompt},
            {"role": "user", "content": user_prompt},
        ],
        use_vision=False,
    )

    return {
        "problem_id": req.problem_id,
        "used_model": used_model,
        "traced_concept_ids": [c["concept_id"] for c in prereqs],
        "prerequisite_tree": prereqs,
        "ai_feedback": feedback,
    }


# ============================================================================
# 3. 손글씨 풀이 노트 Vision 채점 & 단계별 과정 첨삭 API
# ============================================================================
@app.post("/api/ai/vision/grade")
async def vision_grade_handwriting(
    problem_id: int = Form(..., description="풀이한 문제 ID"),
    image: UploadFile = File(..., description="손글씨 풀이 사진 (정방향 jpg, png, webp)"),
    submitted_answer: str | None = Form(None, description="학생이 입력한 최종 답안 (선택)"),
):
    if image.content_type not in {"image/jpeg", "image/png", "image/webp", "image/jpg"}:
        raise HTTPException(status_code=400, detail="JPG, PNG, WEBP 이미지 파일만 업로드 가능합니다.")

    problem, prereqs = await asyncio.to_thread(fetch_problem_and_prereqs, problem_id)
    if not problem:
        raise HTTPException(status_code=404, detail="문제를 찾을 수 없습니다.")

    img_bytes = await image.read()
    if len(img_bytes) > 10 * 1024 * 1024:
        raise HTTPException(status_code=400, detail="이미지 크기는 10MB 이하여야 합니다.")

    # Swagger 기본값 'string' 방어 처리
    if submitted_answer and submitted_answer.strip().lower() in {"", "string", "null"}:
        submitted_answer = None

    b64_str = base64.b64encode(img_bytes).decode("utf-8")
    data_url = f"data:{image.content_type};base64,{b64_str}"

    prereq_names = ", ".join(f"{c['name']}({c['semester']})" for c in prereqs[:6])

    system_prompt = (
        "당신은 한국 수학 교사 AI 'Re:Solve Vision 채점관'입니다. "
        "다음 2단계를 엄격히 지켜 채점하고 반드시 유효한 JSON 객체만 출력하세요.\n"
        "[1단계 OCR] 모범 해설을 절대 참고하거나 베끼지 말고, 오직 사진 속에 학생이 실제로 적은 글씨·숫자·등식·최종 답안만 있는 그대로 읽으세요. "
        "사진이 회전되어 있다면 머릿속으로 정방향으로 돌려 끝까지 빠짐없이 읽으세요.\n"
        "[2단계 채점] 학생이 실제로 쓴 각 계산 줄을 직접 검산해 모범 풀이와 비교하고, "
        "어느 항의 계산·부호·개념에서 틀렸는지 정확히 짚어 부분점수(0~100)를 매기세요.\n"
        "[형식 규칙] 수식은 반드시 $...$ 또는 $$...$$만 사용하고, \\( \\) 나 \\[ \\] 는 절대 쓰지 마세요."
    )
    user_text = f"""
[문제 정보]
- 문제: {problem['question_text']}
- 보기: {problem['choices'] or '주관식'}
- 정답: {problem['answer']}
- 모범 해설: {problem['solution'] or '정답을 기준으로 직접 검산하세요.'}
- 관련 핵심/선수 개념: {prereq_names}
- 학생 별도 입력 답안: {submitted_answer or '없음 (사진 속 최종 답안 확인)'}

[출력 JSON 스키마]
{{
  "ocr_extracted_text": "사진에서 읽은 학생의 손글씨 풀이 원문 그대로 (틀린 숫자도 수정하지 말고 그대로 적기)",
  "is_correct": true 또는 false,
  "partial_score": 0~100 사이의 정수,
  "error_step": "오류가 처음 발생한 구체적 계산/개념 한 줄 요약 (완벽 정답이면 null)",
  "ai_feedback": "Markdown + $...$ 형식의 줄 단위 첨삭, 실수한 정확한 수치 지적, 올바른 풀이 및 복습할 선수 개념 안내"
}}
"""

    raw_output, used_model = await call_llm(
        messages=[
            {"role": "system", "content": system_prompt},
            {
                "role": "user",
                "content": [
                    {"type": "text", "text": user_text},
                    {"type": "image_url", "image_url": {"url": data_url, "detail": "high"}},
                ],
            },
        ],
        use_vision=True,
        json_mode=True,
    )

    parsed = _extract_json_block(raw_output)
    if not parsed:
        parsed = {
            "ocr_extracted_text": "(수식 자동 추출 실패 - 원문 첨삭을 확인하세요)",
            "is_correct": False,
            "partial_score": 0,
            "error_step": None,
            "ai_feedback": raw_output,
        }

    return {
        "problem_id": problem_id,
        "used_model": used_model,
        "traced_concept_ids": [c["concept_id"] for c in prereqs],
        "ocr_extracted_text": parsed.get("ocr_extracted_text", ""),
        "is_correct": bool(parsed.get("is_correct", False)),
        "partial_score": safe_parse_score(parsed.get("partial_score"), default=0),
        "error_step": parsed.get("error_step"),
        "ai_feedback": parsed.get("ai_feedback", raw_output),
    }


# ============================================================================
# 4. AI 주간 메타인지 학습 리포트 API
# ============================================================================
@app.post("/api/ai/report/weekly")
async def generate_weekly_report(req: WeeklyReportRequest):
    summary = await asyncio.to_thread(fetch_weekly_study_summary, req.member_id, req.days)
    if summary is None:
        raise HTTPException(status_code=404, detail="회원을 찾을 수 없습니다.")

    if not summary["category_stats"]:
        raise HTTPException(
            status_code=400,
            detail=f"최근 {req.days}일간 풀이 기록이 없어 주간 리포트를 생성할 수 없습니다.",
        )

    member = summary["member"]
    cat_stats = summary["category_stats"]
    weak_concepts = summary["weak_concepts"]
    root_concept = summary["root_concept"]

    total_solved = sum(c["total_count"] for c in cat_stats)
    total_correct = sum(c["correct_count"] for c in cat_stats)
    overall_accuracy = round((total_correct / total_solved) * 100, 1) if total_solved else 0.0
    weak_category = cat_stats[0]["category"]  # 정답률 최하위 영역

    end_dt = date.today()
    start_dt = end_dt - timedelta(days=req.days - 1)

    summary_json = {
        "total_solved": total_solved,
        "total_correct": total_correct,
        "overall_accuracy": overall_accuracy,
        "category_stats": cat_stats,
        "weak_concepts": weak_concepts,
    }

    system_prompt = (
        "당신은 수학 학습 메타인지 코치 AI 'Re:Solve'입니다. "
        "학생의 최근 7일 풀이 통계와 반복 오답 개념, 뿌리 선수 개념을 바탕으로 "
        "격려와 객관적 진단을 담은 주간 메타인지 리포트와 다음 주 실천 루틴을 Markdown으로 작성하세요."
    )
    user_prompt = f"""
[학생 프로필]
- 닉네임: {member['nickname']} ({member['school_level']} {member['grade'] or ''})
- 학습 목표: {member['target_level'] or '수학 실력 향상'} (일일 목표: {member['daily_goal_count']}문항)

[최근 {req.days}일 학습 통계 ({start_dt} ~ {end_dt})]
- 총 풀이 수: {total_solved}문항 / 정답률: {overall_accuracy}%
- 영역별 성적: {json.dumps(cat_stats, ensure_ascii=False)}
- 최취약 영역: {weak_category}
- 반복 오답 개념 TOP 5: {json.dumps(weak_concepts, ensure_ascii=False)}
- 진단된 뿌리 선수 개념: {json.dumps(root_concept, ensure_ascii=False)}

다음 4개 섹션으로 주간 리포트를 작성하세요:
1. **주간 학습 총평** (일일 목표 대비 달성도 & 강점 칭찬)
2. **취약 영역 & 뿌리 선수 개념 메타인지 진단** (왜 반복해서 틀렸는지 원인 태그 포함 분석)
3. **다음 주 3-Step 맞춤형 학습 처방** (구체적인 복습 순서와 하루 권장 문항 수)
4. **코치의 한 줄 응원**
"""

    report_md, used_model = await call_llm(
        messages=[
            {"role": "system", "content": system_prompt},
            {"role": "user", "content": user_prompt},
        ],
        use_vision=False,
    )

    return {
        "member_id": req.member_id,
        "used_model": used_model,
        "week_start_date": start_dt.isoformat(),
        "week_end_date": end_dt.isoformat(),
        "weak_category": weak_category,
        "root_concept_id": root_concept["concept_id"] if root_concept else None,
        "root_concept_name": root_concept["name"] if root_concept else None,
        "summary_json": summary_json,
        "ai_report_content": report_md,
    }