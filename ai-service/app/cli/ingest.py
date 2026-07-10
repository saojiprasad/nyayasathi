from __future__ import annotations

import argparse
import json
from pathlib import Path

from app.domain.models import KnowledgeSourceInput
from app.services.source_ingestion import SourceIngestionPreparer


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Validate and chunk an approved-source submission; does not publish it."
    )
    parser.add_argument("metadata", type=Path, help="UTF-8 JSON matching KnowledgeSourceInput")
    args = parser.parse_args()
    payload = KnowledgeSourceInput.model_validate_json(args.metadata.read_text(encoding="utf-8"))
    chunks = SourceIngestionPreparer().prepare(payload)
    print(
        json.dumps(
            {
                "source_id": str(payload.source_id),
                "review_status": "PENDING",
                "chunks": [
                    {
                        "ordinal": chunk.ordinal,
                        "sha256": chunk.content_sha256,
                        "token_estimate": chunk.token_estimate,
                    }
                    for chunk in chunks
                ],
            },
            indent=2,
        )
    )


if __name__ == "__main__":
    main()

