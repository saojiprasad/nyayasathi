from __future__ import annotations

import json
from dataclasses import dataclass
from typing import Protocol

import httpx

from app.core.config import Settings


@dataclass(frozen=True)
class ProviderAnswer:
    answer: str
    next_steps: list[str]
    clarifying_question: str | None
    model_confidence: float


class LanguageModelProvider(Protocol):
    async def answer(self, system_prompt: str, user_prompt: str) -> ProviderAnswer: ...


class MockProvider:
    """Safe default: demonstrates wiring without making a substantive legal claim."""

    async def answer(self, system_prompt: str, user_prompt: str) -> ProviderAnswer:
        return ProviderAnswer(
            answer=(
                "The development model is disabled, and the approved knowledge base does not yet "
                "contain enough reviewed material to answer this safely. Your question can be saved "
                "for an authorised legal-content reviewer or discussed with a licensed advocate."
            ),
            next_steps=[
                "Keep relevant dates, notices, receipts, messages, and payment records together.",
                "Use the lawyer directory if the matter is urgent or a deadline may apply.",
            ],
            clarifying_question=None,
            model_confidence=0.2,
        )


class OpenAICompatibleProvider:
    def __init__(self, settings: Settings) -> None:
        settings.validate_external_provider()
        self._base_url = settings.llm_base_url.rstrip("/")
        self._api_key = settings.llm_api_key.get_secret_value()
        self._model = settings.llm_chat_model
        self._timeout = settings.ai_response_timeout_seconds

    async def answer(self, system_prompt: str, user_prompt: str) -> ProviderAnswer:
        payload = {
            "model": self._model,
            "temperature": 0.1,
            "response_format": {"type": "json_object"},
            "messages": [
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": user_prompt},
            ],
        }
        headers = {"Authorization": f"Bearer {self._api_key}"}
        async with httpx.AsyncClient(timeout=self._timeout) as client:
            response = await client.post(f"{self._base_url}/chat/completions", json=payload, headers=headers)
            response.raise_for_status()
        body = response.json()
        content = body["choices"][0]["message"]["content"]
        parsed = json.loads(content)
        answer = str(parsed.get("answer", "")).strip()
        if not answer:
            raise ValueError("Model returned an empty answer")
        next_steps = [str(item)[:300] for item in parsed.get("next_steps", [])[:5]]
        clarification = parsed.get("clarifying_question")
        if clarification is not None:
            clarification = str(clarification)[:500]
        return ProviderAnswer(
            answer=answer[:12_000],
            next_steps=next_steps,
            clarifying_question=clarification,
            model_confidence=0.72,
        )


def create_provider(settings: Settings) -> LanguageModelProvider:
    if settings.llm_provider == "openai_compatible":
        return OpenAICompatibleProvider(settings)
    return MockProvider()

