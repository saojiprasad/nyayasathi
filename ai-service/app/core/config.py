from functools import lru_cache

from pydantic import Field, SecretStr, field_validator
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=".env", env_file_encoding="utf-8", extra="ignore", case_sensitive=False
    )

    app_name: str = "NyayaSathi AI Service"
    app_env: str = "development"
    log_level: str = "INFO"
    internal_service_token: SecretStr = SecretStr("")
    llm_provider: str = "mock"
    llm_base_url: str = "https://api.openai.com/v1"
    llm_api_key: SecretStr = SecretStr("")
    llm_chat_model: str = ""
    llm_embedding_model: str = ""
    ai_min_confidence: float = Field(default=0.68, ge=0.25, le=0.95)
    ai_high_risk_confidence: float = Field(default=0.85, ge=0.5, le=0.99)
    ai_response_timeout_seconds: float = Field(default=20, ge=2, le=120)
    knowledge_backend: str = "demo"
    database_url: str = "postgresql://nyaya_app:local@localhost:5432/nyayasathi"
    redis_url: str = "redis://localhost:6379/0"

    @field_validator("llm_provider")
    @classmethod
    def known_provider(cls, value: str) -> str:
        normalised = value.strip().lower()
        if normalised not in {"mock", "openai_compatible"}:
            raise ValueError("LLM_PROVIDER must be mock or openai_compatible")
        return normalised

    def validate_external_provider(self) -> None:
        if self.llm_provider == "openai_compatible":
            if not self.llm_api_key.get_secret_value() or not self.llm_chat_model:
                raise RuntimeError("External provider requires LLM_API_KEY and LLM_CHAT_MODEL")

    @field_validator("knowledge_backend")
    @classmethod
    def known_knowledge_backend(cls, value: str) -> str:
        normalised = value.strip().lower()
        if normalised not in {"demo", "postgres"}:
            raise ValueError("KNOWLEDGE_BACKEND must be demo or postgres")
        return normalised


@lru_cache
def get_settings() -> Settings:
    return Settings()
