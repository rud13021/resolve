import os
from dotenv import load_dotenv

load_dotenv()


class Settings:
    DB_HOST: str = os.getenv("DB_HOST", "localhost")
    DB_PORT: int = int(os.getenv("DB_PORT", 3306))
    DB_USER: str = os.getenv("DB_USER", "root")
    DB_PASSWORD: str = os.getenv("DB_PASSWORD", "")
    DB_NAME: str = os.getenv("DB_NAME", "resolve_db")

    # 1순위: SSAFY GMS
    GMS_API_KEY: str = os.getenv("GMS_API_KEY", "").strip()
    GMS_BASE_URL: str = os.getenv(
        "GMS_BASE_URL", "https://gms.ssafy.io/gmsapi/api.openai.com/v1"
    )
    GMS_GEMINI_BASE_URL: str = os.getenv(
        "GMS_GEMINI_BASE_URL",
        "https://gms.ssafy.io/gmsapi/generativelanguage.googleapis.com/v1beta",
    )
    GMS_TEXT_MODEL: str = os.getenv("GMS_TEXT_MODEL", "gpt-5.4-mini")
    GMS_VISION_MODEL: str = os.getenv("GMS_VISION_MODEL", "gemini-3.5-flash")

    # 2순위: SSAFY 공용 Gemini Gateway (네이티브 REST API — 텍스트 & Vision 모두 지원)
    GEMINI_GATEWAY_KEY: str = os.getenv("GEMINI_GATEWAY_KEY", "").strip()
    GEMINI_GATEWAY_BASE_URL: str = os.getenv(
        "GEMINI_GATEWAY_BASE_URL", "https://gemini.ssafy.today"
    ).strip()

    # 3순위: 개인 Gemini API (OpenAI 호환 엔드포인트)
    GEMINI_API_KEY: str = os.getenv("GEMINI_API_KEY", "").strip()
    GEMINI_BASE_URL: str = os.getenv(
        "GEMINI_BASE_URL", "https://generativelanguage.googleapis.com/v1beta/openai/"
    )
    GEMINI_TEXT_MODEL: str = os.getenv("GEMINI_TEXT_MODEL", "gemini-flash-latest")
    GEMINI_VISION_MODEL: str = os.getenv("GEMINI_VISION_MODEL", "gemini-flash-latest")


settings = Settings()