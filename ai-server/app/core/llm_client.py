import logging
from openai import AsyncOpenAI
from app.core.config import settings

logger = logging.getLogger(__name__)

_gms_client: AsyncOpenAI | None = (
    AsyncOpenAI(api_key=settings.GMS_API_KEY, base_url=settings.GMS_BASE_URL, timeout=60.0)
    if settings.GMS_API_KEY
    else None
)
_gemini_client: AsyncOpenAI | None = (
    AsyncOpenAI(api_key=settings.GEMINI_API_KEY, base_url=settings.GEMINI_BASE_URL, timeout=60.0)
    if settings.GEMINI_API_KEY
    else None
)


async def close_llm_clients() -> None:
    if _gms_client is not None:
        await _gms_client.close()
    if _gemini_client is not None:
        await _gemini_client.close()


async def call_llm(
    messages: list[dict],
    use_vision: bool = False,
    json_mode: bool = False,
) -> tuple[str, str]:
    """
    GMS 키가 있으면 GMS 최우선 비동기 호출, 없거나 실패 시 Gemini API로 자동 폴백.
    """
    extra_kwargs = {"response_format": {"type": "json_object"}} if json_mode else {}

    # 1순위: SSAFY GMS
    if _gms_client is not None:
        model = settings.GMS_VISION_MODEL if use_vision else settings.GMS_TEXT_MODEL
        try:
            res = await _gms_client.chat.completions.create(
                model=model,
                messages=messages,
                temperature=0.2,
                **extra_kwargs,
            )
            return res.choices[0].message.content, f"gms/{model}"
        except Exception as e:
            logger.warning("GMS 호출 실패 (%s) -> Gemini API로 폴백합니다.", e)

    # 2순위: 개인 Gemini API (OpenAI 호환 엔드포인트)
    if _gemini_client is None:
        raise RuntimeError("GMS_API_KEY와 GEMINI_API_KEY가 모두 비어 있습니다. .env를 확인하세요.")

    model = settings.GEMINI_VISION_MODEL if use_vision else settings.GEMINI_TEXT_MODEL
    res = await _gemini_client.chat.completions.create(
        model=model,
        messages=messages,
        temperature=0.2,
        **extra_kwargs,
    )
    return res.choices[0].message.content, f"gemini/{model}"