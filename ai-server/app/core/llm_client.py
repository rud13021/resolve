import asyncio
import logging
import re
import time
import httpx
from openai import AsyncOpenAI
from app.core.config import settings

logger = logging.getLogger(__name__)

PROVIDER_TIMEOUT_SEC = 25.0
TOTAL_TIMEOUT_SEC = 55.0
# 뒤에 남은 폴백 제공자 하나마다 미리 확보해 두는 최소 응답 시간
FALLBACK_RESERVE_SEC = 15.0

_gms_client: AsyncOpenAI | None = (
    AsyncOpenAI(
        api_key=settings.GMS_API_KEY,
        base_url=settings.GMS_BASE_URL,
        timeout=PROVIDER_TIMEOUT_SEC,
        max_retries=0,
    )
    if settings.GMS_API_KEY
    else None
)
_gms_http_client: httpx.AsyncClient | None = (
    httpx.AsyncClient(timeout=PROVIDER_TIMEOUT_SEC) if settings.GMS_API_KEY else None
)
_gateway_http_client: httpx.AsyncClient | None = (
    httpx.AsyncClient(
        timeout=PROVIDER_TIMEOUT_SEC,
        headers={
            "Authorization": f"Bearer {settings.GEMINI_GATEWAY_KEY}",
            "Content-Type": "application/json",
            "User-Agent": "resolve-ai-server/0.2.3",
        },
    )
    if settings.GEMINI_GATEWAY_KEY
    else None
)
_gemini_client: AsyncOpenAI | None = (
    AsyncOpenAI(
        api_key=settings.GEMINI_API_KEY,
        base_url=settings.GEMINI_BASE_URL,
        timeout=PROVIDER_TIMEOUT_SEC,
        max_retries=0,
    )
    if settings.GEMINI_API_KEY
    else None
)

_DATA_URL_RE = re.compile(r"^data:([^;]+);base64,(.+)$", re.DOTALL)


async def close_llm_clients() -> None:
    if _gms_client is not None:
        await _gms_client.close()
    if _gms_http_client is not None:
        await _gms_http_client.aclose()
    if _gateway_http_client is not None:
        await _gateway_http_client.aclose()
    if _gemini_client is not None:
        await _gemini_client.close()


def _is_reasoning_openai_model(model: str) -> bool:
    low = model.lower()
    return low.startswith(("gpt-5", "gpt-6", "o1", "o3", "o4"))


def _normalize_image_mime(mime: str) -> str:
    low = (mime or "image/png").strip().lower()
    if low == "image/jpg":
        return "image/jpeg"
    if low in ("image/png", "image/jpeg", "image/webp", "image/gif"):
        return low
    return "image/png"


def _remaining_step_timeout(deadline: float, providers_left: int = 0) -> float:
    remaining = deadline - time.monotonic() - FALLBACK_RESERVE_SEC * providers_left
    if remaining <= 1.0:
        raise TimeoutError(f"전체 AI 호출 제한 시간({int(TOTAL_TIMEOUT_SEC)}초)을 초과했습니다.")
    return min(PROVIDER_TIMEOUT_SEC, remaining)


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
                                    "mime_type": _normalize_image_mime(match.group(1)),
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
    timeout: float = PROVIDER_TIMEOUT_SEC,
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
        timeout=timeout,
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
    if not text.strip():
        raise RuntimeError(f"GMS Gemini 빈 텍스트 응답: {data}")
    return text


async def _call_gemini_gateway(
    messages: list[dict],
    use_vision: bool,
    timeout: float = PROVIDER_TIMEOUT_SEC,
) -> str:
    """SSAFY 공용 gemini-gateway 네이티브 REST API 호출 (/v1/generate 또는 /v1/generate/vision)."""
    if _gateway_http_client is None:
        raise RuntimeError("Gemini Gateway 클라이언트가 초기화되지 않았습니다.")

    system_texts: list[str] = []
    user_texts: list[str] = []
    images: list[dict] = []

    for msg in messages:
        role = msg.get("role", "user")
        content = msg.get("content", "")

        if role in ("system", "developer"):
            if isinstance(content, str) and content.strip():
                system_texts.append(content.strip())
            elif isinstance(content, list):
                for item in content:
                    if isinstance(item, dict) and item.get("type") == "text":
                        txt = item.get("text", "").strip()
                        if txt:
                            system_texts.append(txt)
            continue

        if isinstance(content, str) and content.strip():
            user_texts.append(content.strip())
        elif isinstance(content, list):
            for item in content:
                if not isinstance(item, dict):
                    continue
                item_type = item.get("type")
                if item_type == "text":
                    txt = item.get("text", "").strip()
                    if txt:
                        user_texts.append(txt)
                elif item_type == "image_url":
                    url = item.get("image_url", {}).get("url", "")
                    match = _DATA_URL_RE.match(url)
                    if match:
                        images.append(
                            {
                                "data": match.group(2),
                                "mime": _normalize_image_mime(match.group(1)),
                            }
                        )

    base = settings.GEMINI_GATEWAY_BASE_URL.rstrip("/")
    payload: dict = {"user": "\n\n".join(user_texts)}
    if system_texts:
        payload["system"] = "\n\n".join(system_texts)

    if use_vision and images:
        url = f"{base}/v1/generate/vision"
        payload["images"] = images
    else:
        url = f"{base}/v1/generate"

    resp = await _gateway_http_client.post(url, json=payload, timeout=timeout)
    resp.raise_for_status()
    data = resp.json()
    content = data.get("content", "")
    if not content or not str(content).strip():
        raise RuntimeError(f"Gemini Gateway 빈 응답: {data}")
    return content


async def call_llm(
    messages: list[dict],
    use_vision: bool = False,
    json_mode: bool = False,
    temperature: float | None = None,
) -> tuple[str, str]:
    """
    3중 프로바이더 자동 폴백 (공급자별 최대 25초 · 전체 최대 55초 제한):
      1순위: SSAFY GMS (텍스트: gpt-5.4-mini / Vision: gemini-3.5-flash)
      2순위: SSAFY 공용 gemini-gateway (/v1/generate, /v1/generate/vision)
      3순위: 개인 Gemini API (OpenAI 호환 엔드포인트)
    """
    resolved_temp = (0.0 if use_vision else 0.2) if temperature is None else temperature
    extra_kwargs = {"response_format": {"type": "json_object"}} if json_mode else {}
    deadline = time.monotonic() + TOTAL_TIMEOUT_SEC
    last_error: Exception | None = None

    # 1순위: SSAFY GMS
    if _gms_client is not None:
        model = settings.GMS_VISION_MODEL if use_vision else settings.GMS_TEXT_MODEL
        try:
            fallback_count = sum(c is not None for c in (_gateway_http_client, _gemini_client))
            step_timeout = _remaining_step_timeout(deadline, fallback_count)
            if model.lower().startswith("gemini-"):
                content = await asyncio.wait_for(
                    _call_gms_gemini(model, messages, resolved_temp, json_mode, timeout=step_timeout),
                    timeout=step_timeout,
                )
                return content, f"gms/{model}"

            req_kwargs: dict = {
                "model": model,
                "messages": messages,
                "timeout": step_timeout,
                **extra_kwargs,
            }
            if not _is_reasoning_openai_model(model):
                req_kwargs["temperature"] = resolved_temp

            res = await asyncio.wait_for(
                _gms_client.chat.completions.create(**req_kwargs),
                timeout=step_timeout,
            )
            content = res.choices[0].message.content if res.choices else None
            if not content or not content.strip():
                raise RuntimeError("GMS 빈 응답")
            return content, f"gms/{model}"
        except Exception as e:
            last_error = e
            logger.warning("1순위 GMS(%s) 호출 실패 (%s) -> 다음 폴백으로 전환합니다.", model, e)

    # 2순위: SSAFY 공용 Gemini Gateway (네이티브 REST API)
    if _gateway_http_client is not None:
        try:
            step_timeout = _remaining_step_timeout(deadline, 1 if _gemini_client is not None else 0)
            content = await asyncio.wait_for(
                _call_gemini_gateway(messages, use_vision=use_vision, timeout=step_timeout),
                timeout=step_timeout,
            )
            return content, "gateway/gemini-web"
        except Exception as e:
            last_error = e
            logger.warning("2순위 Gemini Gateway 호출 실패 (%s) -> 3순위 개인 Gemini API로 폴백합니다.", e)

    # 3순위: 개인 Gemini API (OpenAI 호환 엔드포인트)
    if _gemini_client is None:
        if last_error is not None:
            raise last_error
        raise RuntimeError(
            "사용 가능한 AI 키(GMS_API_KEY, GEMINI_GATEWAY_KEY, GEMINI_API_KEY)가 없습니다. .env를 확인하세요."
        )

    model = settings.GEMINI_VISION_MODEL if use_vision else settings.GEMINI_TEXT_MODEL
    step_timeout = _remaining_step_timeout(deadline)
    res = await asyncio.wait_for(
        _gemini_client.chat.completions.create(
            model=model,
            messages=messages,
            temperature=resolved_temp,
            timeout=step_timeout,
            **extra_kwargs,
        ),
        timeout=step_timeout,
    )
    content = res.choices[0].message.content if res.choices else None
    if not content or not content.strip():
        raise RuntimeError("개인 Gemini API 빈 응답")
    return content, f"gemini/{model}"