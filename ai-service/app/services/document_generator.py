from __future__ import annotations

import re
from dataclasses import dataclass

from app.domain.models import (
    GenerateDocumentRequest,
    GenerateDocumentResponse,
    GeneratedClause,
)


@dataclass(frozen=True)
class TemplateSpec:
    title: str
    required_fields: tuple[str, ...]
    review_required: bool
    clauses: tuple[tuple[str, str, str, str], ...]


TEMPLATES: dict[str, TemplateSpec] = {
    "legal_notice": TemplateSpec(
        title="Draft Legal Notice",
        required_fields=("sender_name", "sender_address", "recipient_name", "recipient_address", "facts", "relief", "reply_days"),
        review_required=True,
        clauses=(
            ("parties", "Parties", "From: {sender_name}, {sender_address}\nTo: {recipient_name}, {recipient_address}", "Identifies the sender and intended recipient."),
            ("facts", "Statement of facts", "{facts}", "Records the events as supplied; verify every date and statement."),
            ("demand", "Requested resolution", "The sender requests: {relief}", "States the requested action without guaranteeing a legal entitlement."),
            ("response", "Requested response", "Please respond within {reply_days} days of confirmed receipt.", "A reviewer must verify whether any statutory notice period applies."),
        ),
    ),
    "consumer_complaint": TemplateSpec(
        title="Draft Consumer Complaint",
        required_fields=("complainant", "opposite_party", "transaction", "facts", "loss", "relief"),
        review_required=True,
        clauses=(
            ("parties", "Parties", "Complainant: {complainant}\nOpposite party: {opposite_party}", "Names the parties; formal filing details may require more fields."),
            ("transaction", "Transaction", "{transaction}", "Summarises the purchase or service relationship."),
            ("facts", "Facts and chronology", "{facts}", "Use a dated, evidence-backed sequence."),
            ("loss", "Reported loss", "{loss}", "Record only losses that can be explained and supported."),
            ("relief", "Relief requested", "{relief}", "The forum decides what relief, if any, is available."),
        ),
    ),
    "rti_application": TemplateSpec(
        title="Draft RTI Application",
        required_fields=("applicant_name", "applicant_address", "public_authority", "information_requested", "period"),
        review_required=False,
        clauses=(
            ("addressee", "Public authority", "To: The Public Information Officer, {public_authority}", "Address this to the correct public authority."),
            ("request", "Information requested", "Please provide the following existing records/information: {information_requested}", "Ask for identifiable records rather than an opinion or explanation."),
            ("period", "Relevant period", "Period concerned: {period}", "Narrow dates can make a request clearer."),
            ("contact", "Applicant", "Applicant: {applicant_name}\nPostal address: {applicant_address}", "Only provide contact details needed to process the request."),
        ),
    ),
    "demand_notice": TemplateSpec(
        title="Draft Payment Demand",
        required_fields=("sender_name", "recipient_name", "basis", "amount", "due_date", "response_days"),
        review_required=True,
        clauses=(
            ("basis", "Basis of demand", "{basis}", "Explain the invoice, agreement, or event relied on."),
            ("amount", "Amount stated", "Amount requested: INR {amount}; stated due date: {due_date}.", "Verify the arithmetic and supporting records."),
            ("request", "Request", "{recipient_name} is requested to respond within {response_days} days to {sender_name}.", "This is a requested period, not automatically a statutory deadline."),
        ),
    ),
    "police_complaint": TemplateSpec(
        title="Draft Police Complaint",
        required_fields=("complainant", "incident_date", "incident_place", "facts", "evidence", "requested_action"),
        review_required=True,
        clauses=(
            ("incident", "Incident", "Date/time: {incident_date}\nPlace: {incident_place}", "Records when and where the reported event occurred."),
            ("facts", "Account", "{facts}", "State observed facts and distinguish them from assumptions."),
            ("evidence", "Available material", "{evidence}", "Submit copies when appropriate and preserve originals."),
            ("request", "Request to authority", "{requested_action}", "Police and courts determine the legal classification and next action."),
        ),
    ),
}


class TemplateDocumentGenerator:
    def generate(self, request: GenerateDocumentRequest) -> GenerateDocumentResponse:
        spec = TEMPLATES.get(request.template_id)
        if spec is None:
            supported = ", ".join(sorted(TEMPLATES))
            raise ValueError(f"Template is not enabled. Enabled templates: {supported}")

        values = {key: self._clean_value(value) for key, value in request.answers.items()}
        missing = [field for field in spec.required_fields if not values.get(field)]
        clauses: list[GeneratedClause] = []
        for clause_id, heading, body, explanation in spec.clauses:
            clauses.append(
                GeneratedClause(
                    id=clause_id,
                    heading=heading,
                    text=self._safe_format(body, values),
                    explanation=explanation,
                )
            )
        warnings = [
            "This draft is based only on information entered by the user; facts and attachments are not independently verified.",
            "Dates, jurisdiction, filing format, stamp duty, registration, and limitation periods require current professional verification.",
        ]
        if spec.review_required and not request.professional_review_acknowledged:
            warnings.append("Professional review acknowledgement is required before marking this draft ready to export.")
        content = f"{spec.title}\n\n" + "\n\n".join(
            f"{clause.heading.upper()}\n{clause.text}" for clause in clauses
        )
        return GenerateDocumentResponse(
            request_id=request.request_id,
            template_id=request.template_id,
            title=spec.title,
            content=content,
            clauses=clauses,
            missing_fields=missing,
            warnings=warnings,
            professional_review_required=spec.review_required,
        )

    @staticmethod
    def _clean_value(value: str | int | float | bool | None) -> str:
        if value is None:
            return ""
        cleaned = re.sub(r"[\x00-\x08\x0b\x0c\x0e-\x1f]", "", str(value)).strip()
        return cleaned[:10_000]

    @staticmethod
    def _safe_format(template: str, values: dict[str, str]) -> str:
        return re.sub(
            r"\{([a-z0-9_]+)\}",
            lambda match: values.get(match.group(1)) or f"[ENTER {match.group(1).replace('_', ' ').upper()}]",
            template,
        )

