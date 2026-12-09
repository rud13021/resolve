import logging
import re
import httpx
from openai import AsyncOpenAI
from app.core.config import settings

logger = logging.getLogger(__name__)

_gms_client: AsyncOpenAI | None = (
    AsyncOpenAI(api_key=settings.GMS_API_KEY, base_url=settings.GMS_BASE_URL, timeout=90.0)
    if settings.GMS_API_KEY
    else None
)
_gms_http_client: httpx.AsyncClient | None = (
    httpx.AsyncClient(timeout=90.0) if settings.GMS_API_KEY else None
)
_gemini_client: AsyncOpenAI | None = (
    AsyncOpenAI(api_key=settings.GEMINI_API_KEY, base_url=settings.GEMINI_BASE_URL, timeout=90.0)
    if settings.GEMINI_API_KEY
    else None
)

_DATA_URL_RE = re.compile(r"^data:([^;]+);base64,(.+)$", re.DOTALL)


async def close_llm_clients() -> None:
    if _gms_client is not None:
        await _gms_client.close()
    if _gms_http_client is not None:
        await _gms_http_client.aclose()
    if _gemini_client is not None:
        await _gemini_client.close()


def _is_reasoning_openai_model(model: str) -> bool:
    low = model.lower()
    return low.startswith(("gpt-5", "gpt-6", "o1", "o3", "o4"))


def _convert_messages_to_gemini_payload(
    messages: list[dict],
    temperature: float,
    json_mode: bool,
) -> dict:
    """OpenAI messages 포맷(텍스트 + data URL 이미지)을 Gemini generateContent 요청으로 변환."""
    system_texts: list[str] = []
    contents: list[dict] = []

    for msg in messages:
        role = msg.get("role", "user")
        content = msg.get("content", "")

        if role in ("system", "developer"):
            if isinstance(content, str) and content.strip():
                system_texts.append(content)
            elif isinstance(content, list):
                for item in content:
                    if isinstance(item, dict) and item.get("type") == "text":
                        system_texts.append(item.get("text", ""))
            continue

        gemini_role = "model" if role == "assistant" else "user"
        parts: list[dict] = []

        if isinstance(content, str):
            parts.append({"text": content})
        elif isinstance(content, list):
            for item in content:
                if not isinstance(item, dict):
                    continue
                item_type = item.get("type")
                if item_type == "text":
                    parts.append({"text": item.get("text", "")})
                elif item_type == "image_url":
                    url = item.get("image_url", {}).get("url", "")
                    match = _DATA_URL_RE.match(url)
                    if match:
                        parts.append(
                            {
                                "inline_data": {
                                    "mime_type": match.group(1),
                                    "data": match.group(2),
                                }
                            }
                        )

        if parts:
            contents.append({"role": gemini_role, "parts": parts})

    generation_config: dict = {"temperature": temperature}
    if json_mode:
        generation_config["responseMimeType"] = "application/json"

    payload: dict = {
        "contents": contents,
        "generationConfig": generation_config,
    }
    if system_texts:
        payload["system_instruction"] = {
            "parts": [{"text": "\n\n".join(system_texts)}]
        }
    return payload


async def _call_gms_gemini(
    model: str,
    messages: list[dict],
    temperature: float,
    json_mode: bool,
) -> str:
    if _gms_http_client is None:
        raise RuntimeError("GMS HTTP 클라이언트가 초기화되지 않았습니다.")

    base = settings.GMS_GEMINI_BASE_URL.rstrip("/")
    url = f"{base}/models/{model}:generateContent"
    payload = _convert_messages_to_gemini_payload(messages, temperature, json_mode)

    resp = await _gms_http_client.post(
        url,
        headers={
            "Content-Type": "application/json",
            "x-goog-api-key": settings.GMS_API_KEY,
        },
        json=payload,
    )
    resp.raise_for_status()
    data = resp.json()

    candidates = data.get("candidates") or []
    if not candidates:
        raise RuntimeError(f"GMS Gemini 빈 응답: {data}")

    parts = candidates[0].get("content", {}).get("parts") or []
    text = "".join(p.get("text", "") for p in parts if not p.get("thought"))
    if not text:
        text = "".join(p.get("text", "") for p in parts)
    return text


async def call_llm(
    messages: list[dict],
    use_vision: bool = False,
    json_mode: bool = False,
    temperature: float | None = None,
) -> tuple[str, str]:
    """
    GMS 키가 있으면 GMS 최우선 비동기 호출, 없거나 실패 시 Gemini API로 자동 폴백.
    - Vision 채점은 기본 temperature=0.0으로 일관된 OCR·검산 보장
    - 모델명이 'gemini-'로 시작하면 GMS generateContent REST 경로로 자동 호출
    """
    resolved_temp = (0.0 if use_vision else 0.2) if temperature is None else temperature
    extra_kwargs = {"response_format": {"type": "json_object"}} if json_mode else {}

    # 1순위: SSAFY GMS
    if _gms_client is not None:
        model = settings.GMS_VISION_MODEL if use_vision else settings.GMS_TEXT_MODEL
        try:
            if model.lower().startswith("gemini-"):
                content = await _call_gms_gemini(model, messages, resolved_temp, json_mode)
                return content, f"gms/{model}"

            req_kwargs: dict = {
                "model": model,
                "messages": messages,
                **extra_kwargs,
            }
            if not _is_reasoning_openai_model(model):
                req_kwargs["temperature"] = resolved_temp

            res = await _gms_client.chat.completions.create(**req_kwargs)
            return res.choices[0].message.content, f"gms/{model}"
        except Exception as e:
            logger.warning("GMS(%s) 호출 실패 (%s) -> Gemini API로 폴백합니다.", model, e)

    # 2순위: 개인 Gemini API (OpenAI 호환 엔드포인트)
    if _gemini_client is None:
        raise RuntimeError("GMS_API_KEY와 GEMINI_API_KEY가 모두 비어 있습니다. .env를 확인하세요.")

    model = settings.GEMINI_VISION_MODEL if use_vision else settings.GEMINI_TEXT_MODEL
    res = await _gemini_client.chat.completions.create(
        model=model,
        messages=messages,
        temperature=resolved_temp,
        **extra_kwargs,
    )
    return res.choices[0].message.content, f"gemini/{model}"