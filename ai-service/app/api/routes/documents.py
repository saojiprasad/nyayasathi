from typing import Annotated

from fastapi import APIRouter, Depends, HTTPException, Request, status

from app.api.dependencies import require_internal_service
from app.domain.models import (
    DocumentAnalysisRequest,
    DocumentAnalysisResponse,
    GenerateDocumentRequest,
    GenerateDocumentResponse,
)
from app.services.document_analyzer import RulesDocumentAnalyzer
from app.services.document_generator import TemplateDocumentGenerator


router = APIRouter(
    prefix="/documents", tags=["Document intelligence"], dependencies=[Depends(require_internal_service)]
)


def analyzer(request: Request) -> RulesDocumentAnalyzer:
    return request.app.state.document_analyzer


def generator(request: Request) -> TemplateDocumentGenerator:
    return request.app.state.document_generator


@router.post("/analyses", response_model=DocumentAnalysisResponse)
async def analyse_document(
    payload: DocumentAnalysisRequest,
    service: Annotated[RulesDocumentAnalyzer, Depends(analyzer)],
) -> DocumentAnalysisResponse:
    # Malware scan, OCR and text extraction must complete before this internal endpoint is called.
    return service.analyze(payload)


@router.post("/drafts", response_model=GenerateDocumentResponse)
async def generate_document(
    payload: GenerateDocumentRequest,
    service: Annotated[TemplateDocumentGenerator, Depends(generator)],
) -> GenerateDocumentResponse:
    try:
        return service.generate(payload)
    except ValueError as exc:
        raise HTTPException(status_code=status.HTTP_422_UNPROCESSABLE_ENTITY, detail=str(exc)) from exc

