from __future__ import annotations

from datetime import date, datetime
from enum import StrEnum
from typing import Any
from uuid import UUID, uuid4

from pydantic import BaseModel, ConfigDict, Field, HttpUrl, field_validator


LEGAL_INFORMATION_DISCLAIMER = (
    "This is legal information, not legal advice. Consult a licensed advocate for advice "
    "specific to your situation."
)


class LegalCategory(StrEnum):
    CONSUMER = "consumer"
    LABOUR = "labour"
    CYBERCRIME = "cybercrime"
    PROPERTY = "property"
    FAMILY = "family"
    TENANCY = "tenancy"
    BANKING = "banking"
    INSURANCE = "insurance"
    TAX = "tax"
    TRAFFIC = "traffic"
    CRIMINAL_PROCEDURE = "criminal_procedure"
    CIVIL = "civil"
    INTELLECTUAL_PROPERTY = "intellectual_property"
    DATA_PROTECTION = "data_protection"
    STARTUP = "startup"
    SENIOR_CITIZEN = "senior_citizen"
    DISABILITY_RIGHTS = "disability_rights"
    RTI = "rti"
    UNKNOWN = "unknown"


class Severity(StrEnum):
    INFORMATIONAL = "informational"
    ADVISABLE = "advisable"
    URGENT = "urgent"
    EMERGENCY = "emergency"


class SourceCitation(BaseModel):
    source_id: UUID
    title: str
    authority: str
    provision: str | None = None
    url: HttpUrl | None = None
    jurisdiction: str = "IN"
    version: str
    last_reviewed_at: datetime
    excerpt: str = Field(max_length=600)
    retrieval_score: float = Field(ge=0, le=1)


class ConversationTurn(BaseModel):
    role: str = Field(pattern="^(user|assistant)$")
    content: str = Field(min_length=1, max_length=8_000)


class ChatRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    request_id: UUID = Field(default_factory=uuid4)
    conversation_id: UUID | None = None
    user_id: UUID | None = None
    question: str = Field(min_length=2, max_length=8_000)
    language: str = Field(default="en", pattern="^[a-z]{2}(-[A-Z]{2})?$")
    state: str | None = Field(default=None, max_length=80)
    district: str | None = Field(default=None, max_length=120)
    history: list[ConversationTurn] = Field(default_factory=list, max_length=12)
    consent_to_cross_session_memory: bool = False

    @field_validator("question")
    @classmethod
    def normalise_question(cls, value: str) -> str:
        return " ".join(value.strip().split())


class Escalation(BaseModel):
    required: bool
    severity: Severity
    reason_codes: list[str] = Field(default_factory=list)
    recommended_action: str | None = None
    emergency_contacts: list[str] = Field(default_factory=list)


class ChatResponse(BaseModel):
    request_id: UUID
    answer: str
    category: LegalCategory
    language: str
    confidence: float = Field(ge=0, le=1)
    confidence_label: str = Field(pattern="^(low|medium|high)$")
    citations: list[SourceCitation]
    next_steps: list[str]
    clarifying_question: str | None = None
    escalation: Escalation
    disclaimer: str = LEGAL_INFORMATION_DISCLAIMER
    generated_at: datetime


class ClauseExplanation(BaseModel):
    heading: str
    original_text: str
    plain_language: str
    risk_level: str = Field(pattern="^(low|medium|high)$")
    reasons: list[str]
    questions_to_ask: list[str]


class DocumentAnalysisRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    request_id: UUID = Field(default_factory=uuid4)
    extracted_text: str = Field(min_length=20, max_length=250_000)
    document_type: str = Field(default="unknown", max_length=80)
    language: str = Field(default="en", pattern="^[a-z]{2}(-[A-Z]{2})?$")
    state: str | None = Field(default=None, max_length=80)


class Deadline(BaseModel):
    description: str
    date_text: str
    parsed_date: date | None = None
    needs_human_verification: bool = True


class DocumentAnalysisResponse(BaseModel):
    request_id: UUID
    summary: str
    severity: Severity
    risk_score: int = Field(ge=0, le=100)
    risk_score_explanation: str
    clauses: list[ClauseExplanation]
    deadlines: list[Deadline]
    required_actions: list[str]
    glossary: dict[str, str]
    prompt_injection_detected: bool
    human_review_recommended: bool
    disclaimer: str = LEGAL_INFORMATION_DISCLAIMER


class GenerateDocumentRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    request_id: UUID = Field(default_factory=uuid4)
    template_id: str = Field(pattern="^[a-z0-9_-]{3,80}$")
    answers: dict[str, str | int | float | bool | None]
    language: str = Field(default="en", pattern="^[a-z]{2}(-[A-Z]{2})?$")
    state: str | None = Field(default=None, max_length=80)
    professional_review_acknowledged: bool = False


class GeneratedClause(BaseModel):
    id: str
    heading: str
    text: str
    explanation: str
    editable: bool = True


class GenerateDocumentResponse(BaseModel):
    request_id: UUID
    template_id: str
    title: str
    content: str
    clauses: list[GeneratedClause]
    missing_fields: list[str]
    warnings: list[str]
    professional_review_required: bool
    version: int = 1
    disclaimer: str = LEGAL_INFORMATION_DISCLAIMER


class KnowledgeSourceInput(BaseModel):
    model_config = ConfigDict(extra="forbid")

    source_id: UUID = Field(default_factory=uuid4)
    title: str = Field(min_length=3, max_length=300)
    authority: str = Field(min_length=2, max_length=200)
    canonical_url: HttpUrl
    jurisdiction: str = Field(default="IN", max_length=100)
    category: LegalCategory
    version: str = Field(min_length=1, max_length=80)
    effective_from: date | None = None
    effective_to: date | None = None
    content_sha256: str = Field(pattern="^[a-f0-9]{64}$")
    text: str = Field(min_length=40, max_length=2_000_000)
    metadata: dict[str, Any] = Field(default_factory=dict)

