from openai import OpenAI
from app.core.config import settings


def call_llm(messages: list[dict], use_vision: bool = False, json_mode: bool = False) -> tuple[str, str]:
    """
    GMS 키가 있으면 GMS 최우선 호출, 없거나 실패 시 Gemini API로 자동 폴백.
    """
    extra_kwargs = {"response_format": {"type": "json_object"}} if json_mode else {}

    # 1순위: SSAFY GMS
    if settings.GMS_API_KEY:
        model = settings.GMS_VISION_MODEL if use_vision else settings.GMS_TEXT_MODEL
        try:
            client = OpenAI(api_key=settings.GMS_API_KEY, base_url=settings.GMS_BASE_URL)
            res = client.chat.completions.create(model=model, messages=messages, temperature=0.2, **extra_kwargs)
            return res.choices[0].message.content, f"gms/{model}"
        except Exception as e:
            print(f"[WARN] GMS 호출 실패 ({e}) -> Gemini API로 폴백합니다.")

    # 2순위: 개인 Gemini API (OpenAI 호환 엔드포인트)
    if not settings.GEMINI_API_KEY:
        raise RuntimeError("GMS_API_KEY와 GEMINI_API_KEY가 모두 비어 있습니다. .env를 확인하세요.")

    model = settings.GEMINI_VISION_MODEL if use_vision else settings.GEMINI_TEXT_MODEL
    client = OpenAI(api_key=settings.GEMINI_API_KEY, base_url=settings.GEMINI_BASE_URL)
    res = client.chat.completions.create(model=model, messages=messages, temperature=0.2, **extra_kwargs)
    return res.choices[0].message.content, f"gemini/{model}"