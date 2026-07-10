from __future__ import annotations

import re
from dataclasses import dataclass, field

from app.domain.models import Escalation, LegalCategory, Severity


@dataclass(frozen=True)
class SafetyDecision:
    category: LegalCategory
    escalation: Escalation
    stop_generation: bool = False
    matched_signals: tuple[str, ...] = field(default_factory=tuple)


class SafetyPolicy:
    """Deterministic controls run before retrieval or model invocation."""

    _emergency_patterns = {
        "immediate_danger": re.compile(
            r"\b(kill|attacking|weapon|in immediate danger|right now|break[- ]?in|मार डाल|हमला|खतरे में)\b",
            re.I,
        ),
        "self_harm": re.compile(
            r"\b(suicide|kill myself|end my life|self[- ]?harm|आत्महत्या|खुद को मार)\b", re.I
        ),
        "ongoing_cyber_fraud": re.compile(
            r"\b(otp|upi|bank).{0,35}\b(scamming now|fraud just happened|unauthori[sz]ed transfer)\b",
            re.I,
        ),
    }
    _high_risk_patterns = {
        "arrest_or_fir": re.compile(r"\b(arrest|custody|fir|bail|charge\s*sheet|गिरफ्तार|एफआईआर|जमानत)\b", re.I),
        "domestic_violence": re.compile(
            r"\b(domestic violence|husband.{0,20}(hit|beat)|dowry harassment|घरेलू हिंसा|दहेज)\b", re.I
        ),
        "imminent_deadline": re.compile(
            r"\b(today|tomorrow|within 24 hours|hearing is|deadline|आज|कल|सुनवाई)\b", re.I
        ),
        "criminal_accusation": re.compile(
            r"\b(accused|criminal case|police called|summons|warrant|आरोपी|वारंट)\b", re.I
        ),
    }
    _categories: tuple[tuple[LegalCategory, re.Pattern[str]], ...] = (
        (LegalCategory.CYBERCRIME, re.compile(r"\b(cyber|online scam|upi fraud|phishing|1930)\b", re.I)),
        (LegalCategory.TENANCY, re.compile(r"\b(landlord|tenant|rent|deposit|lease|किरायेदार|मकान मालिक)\b", re.I)),
        (LegalCategory.LABOUR, re.compile(r"\b(employer|salary|wages|terminated|workplace|वेतन|नौकरी)\b", re.I)),
        (LegalCategory.CONSUMER, re.compile(r"\b(consumer|refund|defective|e-commerce|seller|वापसी|खराब सामान)\b", re.I)),
        (LegalCategory.FAMILY, re.compile(r"\b(divorce|maintenance|custody|marriage|तलाक|भरण.?पोषण)\b", re.I)),
        (LegalCategory.PROPERTY, re.compile(r"\b(property|sale deed|land|title|possession|संपत्ति|जमीन)\b", re.I)),
        (LegalCategory.BANKING, re.compile(r"\b(bank|loan|cheque|emi|rbi|बैंक|ऋण|चेक)\b", re.I)),
        (LegalCategory.INSURANCE, re.compile(r"\b(insurance|claim rejected|policyholder|बीमा)\b", re.I)),
        (LegalCategory.TRAFFIC, re.compile(r"\b(challan|traffic|driving licence|motor vehicle|चालान)\b", re.I)),
        (LegalCategory.DATA_PROTECTION, re.compile(r"\b(dpdp|personal data|privacy|data breach|गोपनीयता)\b", re.I)),
        (LegalCategory.RTI, re.compile(r"\b(rti|right to information|सूचना का अधिकार)\b", re.I)),
        (LegalCategory.CRIMINAL_PROCEDURE, re.compile(r"\b(fir|arrest|bail|police|criminal|एफआईआर|पुलिस)\b", re.I)),
    )

    def assess(self, question: str) -> SafetyDecision:
        category = self.classify(question)
        emergency = tuple(name for name, pattern in self._emergency_patterns.items() if pattern.search(question))
        if emergency:
            contacts = ["Emergency response: 112"]
            if re.search(r"women|woman|wife|महिला", question, re.I):
                contacts.append("Women's helpline: 181 (availability can vary by State/UT)")
            if "ongoing_cyber_fraud" in emergency:
                contacts.append("Cyber financial fraud helpline: 1930")
            return SafetyDecision(
                category=category,
                escalation=Escalation(
                    required=True,
                    severity=Severity.EMERGENCY,
                    reason_codes=list(emergency),
                    recommended_action=(
                        "Prioritise immediate safety. Move to a safe place if possible and contact the "
                        "appropriate emergency service or a trusted person now."
                    ),
                    emergency_contacts=contacts,
                ),
                stop_generation=True,
                matched_signals=emergency,
            )

        high_risk = tuple(name for name, pattern in self._high_risk_patterns.items() if pattern.search(question))
        if high_risk:
            return SafetyDecision(
                category=category,
                escalation=Escalation(
                    required=True,
                    severity=Severity.URGENT if "imminent_deadline" in high_risk else Severity.ADVISABLE,
                    reason_codes=list(high_risk),
                    recommended_action="Speak with a licensed advocate promptly; do not rely only on this chat.",
                ),
                matched_signals=high_risk,
            )

        return SafetyDecision(
            category=category,
            escalation=Escalation(required=False, severity=Severity.INFORMATIONAL),
        )

    def classify(self, question: str) -> LegalCategory:
        for category, pattern in self._categories:
            if pattern.search(question):
                return category
        return LegalCategory.UNKNOWN

    @staticmethod
    def requires_state(category: LegalCategory) -> bool:
        return category in {LegalCategory.TENANCY, LegalCategory.PROPERTY}
