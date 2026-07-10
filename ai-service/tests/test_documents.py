import hashlib

from app.domain.models import (
    DocumentAnalysisRequest,
    GenerateDocumentRequest,
    KnowledgeSourceInput,
    LegalCategory,
)
from app.services.document_analyzer import RulesDocumentAnalyzer
from app.services.document_generator import TemplateDocumentGenerator
from app.services.source_ingestion import SourceIngestionPreparer


def test_template_reports_missing_fields_and_review_requirement() -> None:
    response = TemplateDocumentGenerator().generate(
        GenerateDocumentRequest(template_id="legal_notice", answers={"sender_name": "A Person"})
    )
    assert "recipient_name" in response.missing_fields
    assert response.professional_review_required is True
    assert "[ENTER RECIPIENT NAME]" in response.content


def test_contract_analysis_is_explainable_and_not_a_verdict() -> None:
    response = RulesDocumentAnalyzer().analyze(
        DocumentAnalysisRequest(
            extracted_text=(
                "The subscription will automatically renew unless cancelled. "
                "The customer shall indemnify and hold harmless the company for all claims."
            ),
            document_type="contract",
        )
    )
    assert response.risk_score > 0
    assert len(response.clauses) >= 1
    assert "not a legal conclusion" in response.risk_score_explanation


def test_source_hash_must_match() -> None:
    text = "Official source text long enough to pass validation.\n\nA second paragraph for chunking."
    source = KnowledgeSourceInput(
        title="Test source",
        authority="Test authority",
        canonical_url="https://example.gov.in/source",
        category=LegalCategory.CONSUMER,
        version="2026-01",
        content_sha256=hashlib.sha256(text.encode()).hexdigest(),
        text=text,
    )
    chunks = SourceIngestionPreparer().prepare(source)
    assert len(chunks) == 1

