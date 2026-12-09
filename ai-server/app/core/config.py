import os
from dotenv import load_dotenv

load_dotenv()


class Settings:
    DB_HOST: str = os.getenv("DB_HOST", "localhost")
    DB_PORT: int = int(os.getenv("DB_PORT", 3306))
    DB_USER: str = os.getenv("DB_USER", "root")
    DB_PASSWORD: str = os.getenv("DB_PASSWORD", "")
    DB_NAME: str = os.getenv("DB_NAME", "resolve_db")

    GMS_API_KEY: str = os.getenv("GMS_API_KEY", "").strip()
    GMS_BASE_URL: str = os.getenv(
        "GMS_BASE_URL", "https://gms.ssafy.io/gmsapi/api.openai.com/v1"
    )
    GMS_GEMINI_BASE_URL: str = os.getenv(
        "GMS_GEMINI_BASE_URL",
        "https://gms.ssafy.io/gmsapi/generativelanguage.googleapis.com/v1beta",
    )
    GMS_TEXT_MODEL: str = os.getenv("GMS_TEXT_MODEL", "gpt-5-mini")
    GMS_VISION_MODEL: str = os.getenv("GMS_VISION_MODEL", "gemini-3.5-flash")

    GEMINI_API_KEY: str = os.getenv("GEMINI_API_KEY", "").strip()
    GEMINI_BASE_URL: str = os.getenv(
        "GEMINI_BASE_URL", "https://generativelanguage.googleapis.com/v1beta/openai/"
    )
    GEMINI_TEXT_MODEL: str = os.getenv("GEMINI_TEXT_MODEL", "gemini-flash-latest")
    GEMINI_VISION_MODEL: str = os.getenv("GEMINI_VISION_MODEL", "gemini-flash-latest")


settings = Settings()