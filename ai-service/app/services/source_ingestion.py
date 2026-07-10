from __future__ import annotations

import hashlib
import re
from dataclasses import dataclass

from app.domain.models import KnowledgeSourceInput


@dataclass(frozen=True)
class PreparedChunk:
    ordinal: int
    content: str
    content_sha256: str
    token_estimate: int


class SourceIngestionPreparer:
    """Prepares content for review; publishing and embedding happen in controlled workers."""

    def prepare(self, source: KnowledgeSourceInput) -> list[PreparedChunk]:
        actual_hash = hashlib.sha256(source.text.encode("utf-8")).hexdigest()
        if actual_hash != source.content_sha256:
            raise ValueError("content_sha256 does not match the submitted text")
        if source.effective_to and source.effective_from and source.effective_to < source.effective_from:
            raise ValueError("effective_to cannot precede effective_from")
        paragraphs = [" ".join(p.split()) for p in re.split(r"\n\s*\n", source.text) if p.strip()]
        chunks: list[PreparedChunk] = []
        buffer = ""
        for paragraph in paragraphs:
            candidate = f"{buffer}\n\n{paragraph}".strip()
            if len(candidate) > 4_500 and buffer:
                chunks.append(self._chunk(len(chunks), buffer))
                buffer = paragraph
            else:
                buffer = candidate
        if buffer:
            chunks.append(self._chunk(len(chunks), buffer))
        return chunks

    @staticmethod
    def _chunk(ordinal: int, content: str) -> PreparedChunk:
        return PreparedChunk(
            ordinal=ordinal,
            content=content,
            content_sha256=hashlib.sha256(content.encode("utf-8")).hexdigest(),
            token_estimate=max(1, len(content) // 4),
        )

