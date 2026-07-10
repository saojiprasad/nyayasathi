from __future__ import annotations

import re
from dataclasses import dataclass
from datetime import UTC, datetime
from typing import Protocol
from uuid import UUID

import asyncpg

from app.domain.models import LegalCategory, SourceCitation


@dataclass(frozen=True)
class RetrievedChunk:
    citation: SourceCitation
    text: str


class KnowledgeRetriever(Protocol):
    async def retrieve(
        self, query: str, category: LegalCategory, jurisdiction: str, limit: int = 5
    ) -> list[RetrievedChunk]: ...


class DemoKnowledgeRetriever:
    """Non-authoritative fixtures for integration testing, never production legal content."""

    _sources = (
        RetrievedChunk(
            citation=SourceCitation(
                source_id=UUID("10000000-0000-0000-0000-000000000001"),
                title="Consumer Protection Act, 2019 — source registration fixture",
                authority="India Code / Legislative Department",
                provision=None,
                url="https://www.indiacode.nic.in/",
                jurisdiction="IN",
                version="DEMO-METADATA-ONLY",
                last_reviewed_at=datetime(2025, 1, 1, tzinfo=UTC),
                excerpt="Demo source metadata only. Verify the current official text before relying on it.",
                retrieval_score=0.58,
            ),
            text=(
                "This development fixture intentionally contains no substantive legal rule. "
                "An authorised reviewer must ingest and approve the current official source."
            ),
        ),
        RetrievedChunk(
            citation=SourceCitation(
                source_id=UUID("10000000-0000-0000-0000-000000000002"),
                title="Right to Information Act, 2005 — source registration fixture",
                authority="India Code / Legislative Department",
                provision=None,
                url="https://www.indiacode.nic.in/",
                jurisdiction="IN",
                version="DEMO-METADATA-ONLY",
                last_reviewed_at=datetime(2025, 1, 1, tzinfo=UTC),
                excerpt="Demo source metadata only. Verify the current official text before relying on it.",
                retrieval_score=0.58,
            ),
            text=(
                "This development fixture intentionally contains no substantive legal rule. "
                "An authorised reviewer must ingest and approve the current official source."
            ),
        ),
    )

    async def retrieve(
        self, query: str, category: LegalCategory, jurisdiction: str, limit: int = 5
    ) -> list[RetrievedChunk]:
        # Fixtures establish response shape but deliberately force low-confidence escalation.
        if category == LegalCategory.CONSUMER:
            return [self._sources[0]]
        if category == LegalCategory.RTI:
            return [self._sources[1]]
        return []


class PostgresKnowledgeRetriever:
    """Retrieves only sources which passed the human approval workflow."""

    def __init__(self, database_url: str) -> None:
        self._database_url = database_url
        self._pool: asyncpg.Pool | None = None

    async def _get_pool(self) -> asyncpg.Pool:
        if self._pool is None:
            self._pool = await asyncpg.create_pool(self._database_url, min_size=1, max_size=8)
        return self._pool

    async def close(self) -> None:
        if self._pool is not None:
            await self._pool.close()

    async def ready(self) -> bool:
        try:
            pool = await self._get_pool()
            await pool.execute(
                """
                SELECT s.id,c.id,c.search_vector
                  FROM knowledge_sources s
                  LEFT JOIN knowledge_chunks c ON c.source_id=s.id
                 LIMIT 0
                """
            )
            return True
        except (OSError, asyncpg.PostgresError):
            return False

    async def retrieve(
        self, query: str, category: LegalCategory, jurisdiction: str, limit: int = 5
    ) -> list[RetrievedChunk]:
        safe_query = " ".join(re.findall(r"[\w\-]{2,}", query, flags=re.UNICODE)[:40])
        if not safe_query:
            return []
        sql = """
            SELECT c.id AS chunk_id, c.content, s.id AS source_id, s.title,
                   COALESCE(s.publisher, 'Authoritative source') AS authority,
                   s.source_uri AS canonical_url, s.jurisdiction, s.version_label,
                   COALESCE(s.last_reviewed_at, s.updated_at) AS last_reviewed_at,
                   c.provision, ts_rank_cd(c.search_vector, websearch_to_tsquery('simple', $1)) AS score
              FROM knowledge_chunks c
              JOIN knowledge_sources s ON s.id = c.source_id
             WHERE s.status = 'ACTIVE'
               AND s.approved_by IS NOT NULL
               AND s.retired_at IS NULL
               AND (s.effective_from IS NULL OR s.effective_from <= CURRENT_DATE)
               AND (s.effective_to IS NULL OR s.effective_to >= CURRENT_DATE)
               AND lower(s.legal_domain) = lower($2)
               AND (s.jurisdiction = 'IN' OR s.jurisdiction = $3)
               AND c.search_vector @@ websearch_to_tsquery('simple', $1)
             ORDER BY score DESC, s.last_reviewed_at DESC
             LIMIT $4
        """
        pool = await self._get_pool()
        rows = await pool.fetch(sql, safe_query, category.value, jurisdiction, limit)
        chunks: list[RetrievedChunk] = []
        for row in rows:
            raw_score = float(row["score"] or 0)
            score = max(0.0, min(1.0, raw_score / (raw_score + 0.2)))
            content = str(row["content"])
            chunks.append(
                RetrievedChunk(
                    citation=SourceCitation(
                        source_id=row["source_id"],
                        title=row["title"],
                        authority=row["authority"],
                        provision=row["provision"],
                        url=row["canonical_url"] or None,
                        jurisdiction=row["jurisdiction"],
                        version=row["version_label"],
                        last_reviewed_at=row["last_reviewed_at"],
                        excerpt=content[:600],
                        retrieval_score=score,
                    ),
                    text=content,
                )
            )
        return chunks
