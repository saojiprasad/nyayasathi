from __future__ import annotations

import re
from dataclasses import dataclass

from app.core.security import contains_prompt_injection
from app.domain.models import (
    ClauseExplanation,
    Deadline,
    DocumentAnalysisRequest,
    DocumentAnalysisResponse,
    Severity,
)


@dataclass(frozen=True)
class RiskRule:
    name: str
    pattern: re.Pattern[str]
    level: str
    points: int
    explanation: str
    question: str


RISK_RULES = (
    RiskRule(
        "automatic renewal",
        re.compile(r"\b(automatically renew|auto.?renew|renewal unless|evergreen)\b", re.I),
        "medium",
        14,
        "The term may continue unless notice is given within a specified window.",
        "What is the cancellation window and how must notice be delivered?",
    ),
    RiskRule(
        "indemnity",
        re.compile(r"\b(indemnif(?:y|ication)|hold harmless)\b", re.I),
        "high",
        20,
        "An indemnity can shift potentially broad losses or third-party claims to one party.",
        "Is the indemnity mutual, limited, and linked to matters within your control?",
    ),
    RiskRule(
        "unilateral change",
        re.compile(r"\b(sole discretion|at any time without notice|unilaterally)\b", re.I),
        "high",
        18,
        "One party may be able to change important terms without meaningful consent.",
        "Can changes occur only with written agreement and advance notice?",
    ),
    RiskRule(
        "termination or lock-in",
        re.compile(r"\b(lock.?in|early termination|termination fee|non.?cancellable)\b", re.I),
        "medium",
        13,
        "Ending the arrangement may be restricted or costly.",
        "What are the exit rights, notice period, and exact charges?",
    ),
    RiskRule(
        "arbitration",
        re.compile(r"\b(arbitration|arbitral tribunal|arbitrator)\b", re.I),
        "medium",
        12,
        "Disputes may be routed to private arbitration, with specified seat, rules, and costs.",
        "Where is the seat, who appoints the arbitrator, and how are costs shared?",
    ),
    RiskRule(
        "jurisdiction",
        re.compile(r"\b(exclusive jurisdiction|courts? at|governing law)\b", re.I),
        "medium",
        10,
        "The selected court or governing law may make a dispute harder or more expensive to pursue.",
        "Is the selected place connected to the transaction and practical for you?",
    ),
    RiskRule(
        "penalty or late fee",
        re.compile(r"\b(penalt(?:y|ies)|late fee|default interest|liquidated damages)\b", re.I),
        "medium",
        12,
        "Delay or breach may trigger additional charges whose calculation needs checking.",
        "Is there a cap, cure period, and worked example of the charge?",
    ),
    RiskRule(
        "liability exclusion",
        re.compile(r"\b(no liability|exclude(?:s|d)? all liability|limitation of liability)\b", re.I),
        "high",
        17,
        "The clause may substantially restrict compensation if something goes wrong.",
        "Which losses are excluded, what is the cap, and are the limits mutual?",
    ),
)


class RulesDocumentAnalyzer:
    """Explainability-first baseline; results are triage, never a legal verdict."""

    _deadline_pattern = re.compile(
        r"(?:within\s+\d{1,3}\s+(?:business\s+)?days?|on or before\s+[A-Za-z0-9, /-]{4,30}|"
        r"not later than\s+[A-Za-z0-9, /-]{4,30})",
        re.I,
    )

    def analyze(self, request: DocumentAnalysisRequest) -> DocumentAnalysisResponse:
        injection = contains_prompt_injection(request.extracted_text)
        paragraphs = self._paragraphs(request.extracted_text)
        explanations: list[ClauseExplanation] = []
        total_points = 0
        for paragraph in paragraphs:
            matched = [rule for rule in RISK_RULES if rule.pattern.search(paragraph)]
            if not matched:
                continue
            total_points += sum(rule.points for rule in matched)
            highest = max(matched, key=lambda item: item.points)
            explanations.append(
                ClauseExplanation(
                    heading=", ".join(rule.name.title() for rule in matched),
                    original_text=paragraph[:2_500],
                    plain_language=" ".join(rule.explanation for rule in matched),
                    risk_level=highest.level,
                    reasons=[rule.explanation for rule in matched],
                    questions_to_ask=[rule.question for rule in matched],
                )
            )

        risk_score = min(100, total_points)
        urgent_type = request.document_type.lower() in {"fir", "charge_sheet", "summons", "court_order"}
        severity = Severity.URGENT if urgent_type else (
            Severity.ADVISABLE if risk_score >= 35 else Severity.INFORMATIONAL
        )
        deadlines = [
            Deadline(description="Possible response/action period", date_text=match.group(0))
            for match in list(self._deadline_pattern.finditer(request.extracted_text))[:12]
        ]
        actions = ["Verify names, dates, amounts, signatures, schedules, and referenced attachments."]
        if deadlines:
            actions.insert(0, "Have every detected date checked against the full document and official record promptly.")
        if urgent_type:
            actions.insert(0, "Show the complete document to a licensed advocate promptly.")
        if injection:
            actions.append("Untrusted instruction-like text was ignored during analysis.")

        return DocumentAnalysisResponse(
            request_id=request.request_id,
            summary=(
                f"Preliminary rules-based review found {len(explanations)} clause group(s) needing attention. "
                "It does not determine validity, enforceability, or likely outcome."
            ),
            severity=severity,
            risk_score=risk_score,
            risk_score_explanation=(
                "The score is a triage indicator based on matched wording, not a legal conclusion. "
                "A low score does not mean the document is safe."
            ),
            clauses=explanations,
            deadlines=deadlines,
            required_actions=actions,
            glossary={
                "indemnity": "A promise that may require one party to cover specified losses or claims.",
                "jurisdiction": "The court or legal system identified for disputes.",
                "arbitration": "A private dispute-resolution process before an arbitrator rather than an ordinary trial.",
            },
            prompt_injection_detected=injection,
            human_review_recommended=urgent_type or risk_score >= 35 or bool(deadlines),
        )

    @staticmethod
    def _paragraphs(text: str) -> list[str]:
        cleaned = re.sub(r"[\x00-\x08\x0b\x0c\x0e-\x1f]", " ", text)
        parts = re.split(r"\n\s*\n|(?<=\.)\s+(?=(?:\d+\.|[A-Z][A-Z ]{3,}:?))", cleaned)
        return [" ".join(part.split()) for part in parts if len(part.strip()) >= 20][:500]

