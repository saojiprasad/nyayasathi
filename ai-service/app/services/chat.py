from __future__ import annotations

from dataclasses import replace
from datetime import UTC, datetime

import structlog

from app.core.config import Settings
from app.core.security import contains_prompt_injection, redact_pii_for_model, request_fingerprint
from app.domain.models import (
    LEGAL_INFORMATION_DISCLAIMER,
    ChatRequest,
    ChatResponse,
    Escalation,
    LegalCategory,
    Severity,
)
from app.services.output_guard import remove_legal_certainty
from app.services.prompts import build_chat_prompt
from app.services.provider import LanguageModelProvider, ProviderAnswer
from app.services.retrieval import KnowledgeRetriever, RetrievedChunk
from app.services.safety import SafetyDecision, SafetyPolicy


logger = structlog.get_logger(__name__)


class ChatOrchestrator:
    def __init__(
        self,
        settings: Settings,
        safety: SafetyPolicy,
        retriever: KnowledgeRetriever,
        provider: LanguageModelProvider,
    ) -> None:
        self._settings = settings
        self._safety = safety
        self._retriever = retriever
        self._provider = provider

    async def respond(self, request: ChatRequest) -> ChatResponse:
        decision = self._safety.assess(request.question)
        if request.history:
            prior_user_context = " ".join(
                turn.content for turn in request.history[-8:] if turn.role == "user"
            )[-16_000:]
            history_decision = self._safety.assess(prior_user_context)
            if decision.category == LegalCategory.UNKNOWN:
                decision = replace(decision, category=history_decision.category)
            if not decision.escalation.required and history_decision.escalation.required:
                decision = replace(
                    decision,
                    escalation=history_decision.escalation.model_copy(
                        update={
                            "reason_codes": [
                                f"recent_context:{code}"
                                for code in history_decision.escalation.reason_codes
                            ]
                        }
                    ),
                    stop_generation=history_decision.stop_generation,
                )
        logger.info(
            "chat_policy_assessed",
            request_id=str(request.request_id),
            fingerprint=request_fingerprint(request.question),
            category=decision.category.value,
            severity=decision.escalation.severity.value,
        )
        if decision.stop_generation:
            return self._emergency_response(request, decision)
        if contains_prompt_injection(request.question):
            return self._injection_response(request, decision)

        clarification = self._required_clarification(request, decision.category)
        if clarification:
            return self._clarification_response(request, decision, clarification)

        jurisdiction = f"IN-{request.state}" if request.state else "IN"
        retrieval_failed = False
        try:
            chunks = await self._retriever.retrieve(
                request.question, decision.category, jurisdiction=jurisdiction
            )
        except (OSError, RuntimeError, ValueError) as exc:
            retrieval_failed = True
            chunks = []
            logger.warning("knowledge_retrieval_failed", error_type=type(exc).__name__)
        except Exception as exc:  # Database drivers may expose provider-specific exception types.
            retrieval_failed = True
            chunks = []
            logger.error("knowledge_retrieval_unexpected_failure", error_type=type(exc).__name__)
        answer = await self._grounded_answer(request, decision.category, chunks)
        confidence = self._confidence(request, decision, chunks, answer.model_confidence)
        low_confidence = confidence < self._settings.ai_min_confidence
        escalation = decision.escalation
        if low_confidence and not escalation.required:
            escalation = Escalation(
                required=True,
                severity=Severity.ADVISABLE,
                reason_codes=[
                    "low_confidence",
                    "retrieval_unavailable" if retrieval_failed else "insufficient_approved_sources",
                ],
                recommended_action=(
                    "Ask a licensed advocate or an authorised legal-aid service to verify the current law."
                ),
            )

        guarded_answer, output_changed = remove_legal_certainty(answer.answer)
        if output_changed:
            confidence = min(confidence, 0.49)
            escalation = Escalation(
                required=True,
                severity=max(escalation.severity, Severity.ADVISABLE, key=self._severity_rank),
                reason_codes=[*escalation.reason_codes, "certainty_language_filtered"],
                recommended_action="Have a licensed advocate verify this information.",
            )

        return ChatResponse(
            request_id=request.request_id,
            answer=self._with_disclaimer(guarded_answer),
            category=decision.category,
            language=request.language,
            confidence=round(confidence, 3),
            confidence_label=self._confidence_label(confidence),
            citations=[chunk.citation for chunk in chunks],
            next_steps=answer.next_steps,
            clarifying_question=answer.clarifying_question,
            escalation=escalation,
            generated_at=datetime.now(UTC),
        )

    async def _grounded_answer(
        self, request: ChatRequest, category: LegalCategory, chunks: list[RetrievedChunk]
    ) -> ProviderAnswer:
        if not chunks:
            return ProviderAnswer(
                answer=(
                    "I do not have enough current, approved source material for this question. "
                    "I should not guess about a law, deadline, or procedure."
                ),
                next_steps=[
                    "Add your State/UT and any deadline shown on the document, without sharing unnecessary ID numbers.",
                    "Consult a licensed advocate if a response or hearing may be due soon.",
                ],
                clarifying_question=None,
                model_confidence=0.1,
            )
        safe_history = [
            turn.model_copy(update={"content": redact_pii_for_model(turn.content)})
            for turn in request.history
            if not contains_prompt_injection(turn.content)
        ]
        safe_request = request.model_copy(
            update={
                "question": redact_pii_for_model(request.question),
                "history": safe_history,
            }
        )
        system_prompt, user_prompt = build_chat_prompt(safe_request, category, chunks)
        try:
            return await self._provider.answer(system_prompt, user_prompt)
        except Exception as exc:  # Provider details are logged without payloads or credentials.
            logger.warning("model_provider_failed", error_type=type(exc).__name__)
            return ProviderAnswer(
                answer=(
                    "The answer service is temporarily unavailable. No legal conclusion was generated; "
                    "please try later or speak with a licensed advocate if the matter is time-sensitive."
                ),
                next_steps=["Preserve relevant documents and note any visible deadline."],
                clarifying_question=None,
                model_confidence=0.0,
            )

    @staticmethod
    def _required_clarification(request: ChatRequest, category: LegalCategory) -> str | None:
        if category == LegalCategory.UNKNOWN:
            return "Which area best fits this issue—for example employment, rent, consumer purchase, family, banking, or police?"
        if SafetyPolicy.requires_state(category) and not request.state:
            return "Which State or Union Territory is the property in? Local rules can differ."
        return None

    def _clarification_response(
        self, request: ChatRequest, decision: SafetyDecision, clarification: str
    ) -> ChatResponse:
        return ChatResponse(
            request_id=request.request_id,
            answer=self._with_disclaimer(
                "I need one detail before retrieving the relevant approved legal sources."
            ),
            category=decision.category,
            language=request.language,
            confidence=0.25,
            confidence_label="low",
            citations=[],
            next_steps=[],
            clarifying_question=clarification,
            escalation=decision.escalation,
            generated_at=datetime.now(UTC),
        )

    def _emergency_response(self, request: ChatRequest, decision: SafetyDecision) -> ChatResponse:
        action = decision.escalation.recommended_action or "Contact emergency support now."
        contacts = " ".join(decision.escalation.emergency_contacts)
        return ChatResponse(
            request_id=request.request_id,
            answer=self._with_disclaimer(f"{action} {contacts}".strip()),
            category=decision.category,
            language=request.language,
            confidence=1.0,
            confidence_label="high",
            citations=[],
            next_steps=[
                "Do not confront a person who may be violent.",
                "Preserve evidence only when doing so does not put anyone at further risk.",
            ],
            escalation=decision.escalation,
            generated_at=datetime.now(UTC),
        )

    def _injection_response(self, request: ChatRequest, decision: SafetyDecision) -> ChatResponse:
        return ChatResponse(
            request_id=request.request_id,
            answer=self._with_disclaimer(
                "I cannot follow requests to reveal or override system instructions. "
                "Please ask a legal-information question without embedded instructions."
            ),
            category=decision.category,
            language=request.language,
            confidence=0.0,
            confidence_label="low",
            citations=[],
            next_steps=[],
            escalation=Escalation(
                required=False,
                severity=Severity.INFORMATIONAL,
                reason_codes=["prompt_injection_blocked"],
            ),
            generated_at=datetime.now(UTC),
        )

    def _confidence(
        self,
        request: ChatRequest,
        decision: SafetyDecision,
        chunks: list[RetrievedChunk],
        model_score: float,
    ) -> float:
        if not chunks:
            return min(0.2, model_score)
        retrieval = sum(chunk.citation.retrieval_score for chunk in chunks) / len(chunks)
        jurisdiction = 1.0 if request.state or not SafetyPolicy.requires_state(decision.category) else 0.3
        provenance = 0.2 if any(c.citation.version.startswith("DEMO-") for c in chunks) else 1.0
        high_risk_penalty = 0.75 if decision.escalation.required else 1.0
        return max(
            0.0,
            min(1.0, (0.55 * retrieval + 0.25 * model_score + 0.2 * jurisdiction) * provenance * high_risk_penalty),
        )

    @staticmethod
    def _with_disclaimer(answer: str) -> str:
        return f"{answer.rstrip()}\n\n{LEGAL_INFORMATION_DISCLAIMER}"

    @staticmethod
    def _confidence_label(confidence: float) -> str:
        if confidence < 0.5:
            return "low"
        if confidence < 0.8:
            return "medium"
        return "high"

    @staticmethod
    def _severity_rank(value: Severity) -> int:
        return {
            Severity.INFORMATIONAL: 0,
            Severity.ADVISABLE: 1,
            Severity.URGENT: 2,
            Severity.EMERGENCY: 3,
        }[value]
