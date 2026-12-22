import asyncio
import base64
import json
import logging
import re
from contextlib import asynccontextmanager
from datetime import date, timedelta
from fastapi import FastAPI, File, Form, HTTPException, Request, UploadFile
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse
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


app = FastAPI(title="Re:Solve AI Server", version="0.2.3", lifespan=lifespan)

# Spring Boot(8080) & Vue 3(5173) CORS 허용
app.add_middleware(
    CORSMiddleware,
    allow_origins=["http://localhost:8080", "http://localhost:5173"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


@app.exception_handler(TimeoutError)
async def handle_timeout_error(_request: Request, exc: TimeoutError):
    logger.error("AI 호출 제한 시간 초과: %s", exc)
    return JSONResponse(
        status_code=504,
        content={"detail": str(exc) or "AI 응답 시간이 초과되었습니다. 잠시 후 다시 시도해 주세요."},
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
            obj = json.loads(target)
            if isinstance(obj, dict):
                return obj
        except json.JSONDecodeError:
            brace = re.search(r"(\{.*\})", target, re.DOTALL)
            if brace:
                try:
                    obj = json.loads(brace.group(1))
                    if isinstance(obj, dict):
                        return obj
                except json.JSONDecodeError:
                    pass
    logger.warning("Vision JSON 응답 파싱 실패")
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
    return {"status": "ok", "service": "resolve-ai-server", "version": "0.2.3"}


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
        "당신은 한국 중·고·대학 수학 전문 AI 튜터 'Re:Solve'입니다.\n"
        "다음 수학적 엄밀성 및 환각 방지 원칙을 반드시 지키세요.\n"
        "1. [독립 검산 우선] 제공된 정답에 억지로 끼워 맞추거나 논리적 비약을 하지 말고, "
        "정의와 조건을 바탕으로 처음부터 끝까지 직접 계산·검산하여 정답과 정확히 일치하는 풀이만 작성하세요.\n"
        "   - 예: 순열의 곱에서는 사이클이 서로소인지 반드시 먼저 확인해 서로소 사이클 분해 후 위수(order)를 구하세요.\n"
        "   - 예: 군의 위수(|G|)와 부분군의 지수([G:H] = |G|/|H|)처럼 용어 정의를 절대 혼동하지 마세요.\n"
        "2. [결손 문항 정직 안내] 만약 문제 본문에 필수 조건이나 함수·수식이 명백히 누락되어 수학적으로 유일한 답을 구할 수 없다면, "
        "억지로 가정을 지어내 정답에 맞추지 말고 '문제 본문에 조건/수식이 누락되어 풀 수 없는 문항'임을 명확히 안내하세요.\n"
        "3. [선수 개념 트리 선별 활용] 제공된 [선수 개념 트리] 중 실제 문제 풀이와 직접 관련 있는 개념만 선별해 인용하세요. "
        "대학수학(현대대수·선형대수 등)처럼 중·고등 교육과정 트리 밖의 문제라면 관련 없는 고교 개념을 억지로 끌어오지 말고, "
        "해당 대학수학의 정확한 핵심 정의(예: 대칭군 $S_n$, 생성 부분군 $\\langle p \\rangle$, 라그랑주 정리 등)를 기초부터 친절히 설명하세요.\n"
        "4. [학생 질문 우선] 학생의 추가 질문이 있다면 그 궁금증(용어 정의, 막힌 단계 등)에 가장 먼저 명확히 답하세요.\n"
        "5. [수식 형식] 모든 수식은 반드시 `$...$` 또는 `$$...$$`만 사용하고, `\\( \\)`나 `\\[ \\]`는 절대 쓰지 마세요."
    )
    user_prompt = f"""
[문제 정보]
- 학년/영역/난이도: {problem['school']} {problem['grade']} / {problem['category']} / {problem['difficulty']}
- 문제 본문: {problem['question_text']}
- 보기: {problem['choices'] or '주관식'}
- 정답: {problem['answer']}
- 기존 해설: {problem['solution'] or '없음 (직접 엄밀하게 계산·검산하여 풀이 작성 필요)'}

[학생 제출 정보]
- 학생 답안: {req.submitted_answer or '미제출'}
- 추가 질문: {req.student_question or '어느 개념이 부족해서 틀렸는지와 단계별 풀이를 알려줘.'}

[지식 그래프 기반 선수 개념 트리 (Depth 0 = 핵심 개념, Depth 1~3 = 선수 개념)]
{prereq_context}

위 원칙과 정보를 바탕으로 다음 3개 섹션의 Markdown으로 답변하세요:
1. **오답 원인 & 핵심 선수 개념 진단** (학생 질문에 대한 직접 답변 + 문제 해결에 꼭 필요한 개념 1~2개 정리)
2. **단계별 친절한 풀이** (중간 계산과 정의를 생략·비약하지 말고 `$...$` / `$$...$$`로 명확히 전개)
3. **다음 학습 팁** (핵심 개념 복습 포인트 및 실수 방지 체크리스트)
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
        "다음 3단계를 엄격히 지켜 채점하고 반드시 유효한 JSON 객체만 출력하세요.\n"
        "[1단계 정밀 OCR] 모범 해설이나 정답을 절대 베끼거나 추측해 보정하지 말고, "
        "오직 사진 속에 학생이 실제로 적은 글씨·숫자·첨자(예: a_6 vs a_5, 14 vs 17)·부호·등식만 있는 그대로 한 줄씩 판독하세요. "
        "사진이 회전되어 있다면 정방향으로 돌려 끝까지 빠짐없이 읽고, 애매한 숫자는 앞뒤 수식의 문맥이 아니라 실제 획 모양을 우선 확인하세요.\n"
        "[2단계 독립 검산] 모범 해설과 풀이 방식이 달라도 수학적으로 정당하면 100% 정답으로 인정하세요. "
        "학생이 적은 각 등식의 좌변과 우변이 실제로 같은지, 바로 윗줄에서 아랫줄로 넘어갈 때 대입·전개·사칙연산이 정확한지 직접 숫자를 넣어 검산하세요. "
        "없는 식을 지어내거나 학생의 첨자를 잘못 바꿔 인용하지 마세요.\n"
        "[3단계 채점 및 피드백] 모든 과정과 최종 답이 정확하면 is_correct=true, partial_score=100, error_step=null로 판정하고, "
        "오류가 있다면 처음 틀린 줄과 정확한 수치를 짚어 부분점수(0~100)를 부여하세요.\n"
        "[형식 규칙] ai_feedback의 수식은 반드시 `$...$` 또는 `$$...$$`만 사용하고, `\\( \\)`나 `\\[ \\]`는 절대 쓰지 마세요."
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
  "ocr_extracted_text": "사진에서 읽은 학생의 손글씨 풀이 원문 그대로 (줄바꿈 유지, 틀린 숫자도 고치지 말고 그대로 적기)",
  "is_correct": true 또는 false,
  "partial_score": 0~100 사이의 정수,
  "error_step": "오류가 처음 발생한 구체적 계산/개념 한 줄 요약 (완벽 정답이면 null)",
  "ai_feedback": "Markdown + $...$ 형식의 줄 단위 검산 첨삭, (오류 시) 실수한 정확한 수치 지적 및 올바른 풀이, 복습할 개념 안내"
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
    if not isinstance(parsed, dict) or not str(parsed.get("ai_feedback") or "").strip():
        logger.error("Vision JSON 응답 파싱 실패 (model=%s): %.200s", used_model, raw_output)
        raise HTTPException(
            status_code=502,
            detail="AI 손글씨 채점 응답을 해석하지 못했습니다. 무료 횟수는 차감되지 않았으니 다시 시도해 주세요.",
        )

    score = safe_parse_score(parsed.get("partial_score"), default=-1)
    if score < 0:
        logger.error("Vision partial_score 파싱 실패 (model=%s, raw=%r)", used_model, parsed.get("partial_score"))
        raise HTTPException(
            status_code=502,
            detail="AI 손글씨 채점 점수를 해석하지 못했습니다. 무료 횟수는 차감되지 않았으니 다시 시도해 주세요.",
        )

    return {
        "problem_id": problem_id,
        "used_model": used_model,
        "traced_concept_ids": [c["concept_id"] for c in prereqs],
        "ocr_extracted_text": parsed.get("ocr_extracted_text", ""),
        "is_correct": bool(parsed.get("is_correct", False)),
        "partial_score": score,
        "error_step": parsed.get("error_step"),
        "ai_feedback": parsed.get("ai_feedback", ""),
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
        "제공된 실제 풀이 통계 수치만 근거로(없는 기록을 지어내지 말고) "
        "격려와 객관적 진단을 담은 주간 메타인지 리포트와 다음 주 실천 루틴을 Markdown으로 작성하세요. "
        "수식이 필요할 때는 `$...$`만 사용하세요."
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