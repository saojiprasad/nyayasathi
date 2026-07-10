from typing import Annotated

from fastapi import APIRouter, Depends, Request

from app.api.dependencies import require_internal_service
from app.domain.models import ChatRequest, ChatResponse
from app.services.chat import ChatOrchestrator


router = APIRouter(prefix="/chat", tags=["AI chat"], dependencies=[Depends(require_internal_service)])


def orchestrator(request: Request) -> ChatOrchestrator:
    return request.app.state.chat_orchestrator


@router.post("/responses", response_model=ChatResponse, summary="Create a grounded legal-information response")
async def respond(
    payload: ChatRequest,
    service: Annotated[ChatOrchestrator, Depends(orchestrator)],
) -> ChatResponse:
    return await service.respond(payload)

