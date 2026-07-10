from __future__ import annotations

from contextlib import asynccontextmanager
from typing import AsyncIterator
from uuid import uuid4

import structlog
from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse, Response
from prometheus_client import CONTENT_TYPE_LATEST, Counter, Histogram, generate_latest

from app.api.router import api_router
from app.core.config import get_settings
from app.core.logging import configure_logging
from app.services.chat import ChatOrchestrator
from app.services.document_analyzer import RulesDocumentAnalyzer
from app.services.document_generator import TemplateDocumentGenerator
from app.services.provider import create_provider
from app.services.retrieval import DemoKnowledgeRetriever, PostgresKnowledgeRetriever
from app.services.safety import SafetyPolicy
from app.services.source_ingestion import SourceIngestionPreparer


settings = get_settings()
configure_logging(settings.log_level)
logger = structlog.get_logger(__name__)
REQUESTS = Counter("nyaya_ai_http_requests_total", "HTTP requests", ["method", "path", "status"])
LATENCY = Histogram("nyaya_ai_http_request_seconds", "HTTP request latency", ["method", "path"])


@asynccontextmanager
async def lifespan(app: FastAPI) -> AsyncIterator[None]:
    retriever = (
        PostgresKnowledgeRetriever(settings.database_url)
        if settings.knowledge_backend == "postgres"
        else DemoKnowledgeRetriever()
    )
    app.state.retriever = retriever
    app.state.chat_orchestrator = ChatOrchestrator(
        settings=settings,
        safety=SafetyPolicy(),
        retriever=retriever,
        provider=create_provider(settings),
    )
    app.state.document_analyzer = RulesDocumentAnalyzer()
    app.state.document_generator = TemplateDocumentGenerator()
    app.state.source_preparer = SourceIngestionPreparer()
    logger.info(
        "ai_service_started",
        environment=settings.app_env,
        provider=settings.llm_provider,
        knowledge_backend=settings.knowledge_backend,
    )
    yield
    if isinstance(retriever, PostgresKnowledgeRetriever):
        await retriever.close()


app = FastAPI(
    title=settings.app_name,
    version="0.1.0",
    description="Internal safety, RAG, and document-intelligence API. Not legal advice.",
    docs_url="/docs" if settings.app_env != "production" else None,
    redoc_url=None,
    lifespan=lifespan,
)
app.include_router(api_router)


@app.middleware("http")
async def request_context(request: Request, call_next):  # type: ignore[no-untyped-def]
    request_id = request.headers.get("x-request-id", str(uuid4()))[:100]
    structlog.contextvars.clear_contextvars()
    structlog.contextvars.bind_contextvars(request_id=request_id)
    route = request.url.path
    with LATENCY.labels(request.method, route).time():
        response = await call_next(request)
    response.headers["X-Request-ID"] = request_id
    response.headers["X-Content-Type-Options"] = "nosniff"
    response.headers["Cache-Control"] = "no-store"
    REQUESTS.labels(request.method, route, str(response.status_code)).inc()
    return response


@app.exception_handler(RequestValidationError)
async def validation_error(_request: Request, exc: RequestValidationError) -> JSONResponse:
    safe_errors = [
        {"type": item["type"], "loc": item["loc"], "msg": item["msg"]}
        for item in exc.errors()
    ]
    return JSONResponse(
        status_code=422,
        content={
            "type": "https://api.nyayasathi.invalid/problems/validation",
            "title": "Request validation failed",
            "status": 422,
            "errors": safe_errors,
        },
    )


@app.get("/health/live", include_in_schema=False)
async def liveness() -> dict[str, str]:
    return {"status": "UP"}


@app.get("/health/ready", include_in_schema=False)
async def readiness(request: Request) -> JSONResponse:
    try:
        settings.validate_external_provider()
    except RuntimeError:
        return JSONResponse(status_code=503, content={"status": "DOWN", "reason": "configuration"})
    retriever = request.app.state.retriever
    if isinstance(retriever, PostgresKnowledgeRetriever) and not await retriever.ready():
        return JSONResponse(status_code=503, content={"status": "DOWN", "reason": "knowledge_store"})
    return JSONResponse(content={"status": "UP"})


@app.get("/metrics", include_in_schema=False)
async def metrics() -> Response:
    return Response(content=generate_latest(), media_type=CONTENT_TYPE_LATEST)
