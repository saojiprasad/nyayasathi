import logging
import re
import sys
from typing import Any

import structlog


_SENSITIVE_KEYS = re.compile(
    r"(authorization|cookie|token|secret|password|document|question|answer|message|text)", re.I
)


def redact_sensitive(_logger: Any, _method: str, event: dict[str, Any]) -> dict[str, Any]:
    """Keep user text and credentials out of application logs by default."""
    for key in list(event):
        if _SENSITIVE_KEYS.search(key):
            event[key] = "[REDACTED]"
    return event


def configure_logging(level: str) -> None:
    logging.basicConfig(stream=sys.stdout, level=level.upper(), format="%(message)s")
    structlog.configure(
        processors=[
            structlog.contextvars.merge_contextvars,
            structlog.processors.add_log_level,
            structlog.processors.TimeStamper(fmt="iso", utc=True),
            redact_sensitive,
            structlog.processors.JSONRenderer(),
        ],
        wrapper_class=structlog.make_filtering_bound_logger(
            logging.getLevelNamesMapping().get(level.upper(), logging.INFO)
        ),
    )

