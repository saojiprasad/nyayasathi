from typing import Annotated

from fastapi import APIRouter, Depends, HTTPException, Request, status
from pydantic import BaseModel

from app.api.dependencies import require_internal_service
from app.domain.models import KnowledgeSourceInput
from app.services.source_ingestion import SourceIngestionPreparer


class PreparedSourceResponse(BaseModel):
    source_id: str
    chunk_count: int
    chunks: list[dict[str, str | int]]
    review_status: str = "PENDING"


router = APIRouter(
    prefix="/knowledge", tags=["Knowledge ingestion"], dependencies=[Depends(require_internal_service)]
)


def preparer(request: Request) -> SourceIngestionPreparer:
    return request.app.state.source_preparer


@router.post("/sources:prepare", response_model=PreparedSourceResponse)
async def prepare_source(
    payload: KnowledgeSourceInput,
    service: Annotated[SourceIngestionPreparer, Depends(preparer)],
) -> PreparedSourceResponse:
    try:
        chunks = service.prepare(payload)
    except ValueError as exc:
        raise HTTPException(status_code=status.HTTP_422_UNPROCESSABLE_ENTITY, detail=str(exc)) from exc
    return PreparedSourceResponse(
        source_id=str(payload.source_id),
        chunk_count=len(chunks),
        chunks=[
            {
                "ordinal": chunk.ordinal,
                "content_sha256": chunk.content_sha256,
                "token_estimate": chunk.token_estimate,
            }
            for chunk in chunks
        ],
    )
