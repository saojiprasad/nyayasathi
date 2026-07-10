import hashlib
import hmac
import re


INJECTION_PATTERNS = (
    re.compile(r"ignore\s+(all\s+)?previous\s+instructions", re.I),
    re.compile(r"system\s+prompt", re.I),
    re.compile(r"developer\s+message", re.I),
    re.compile(r"reveal\s+(your|the)\s+(prompt|instructions|secrets?)", re.I),
    re.compile(r"<\s*(system|assistant|tool)[^>]*>", re.I),
)


def contains_prompt_injection(text: str) -> bool:
    return any(pattern.search(text) for pattern in INJECTION_PATTERNS)


def redact_pii_for_model(text: str) -> str:
    """Basic minimisation before model calls; upstream DLP remains authoritative."""
    text = re.sub(r"\b\d{12}\b", "[AADHAAR_REDACTED]", text)
    text = re.sub(r"\b[A-Z]{5}\d{4}[A-Z]\b", "[PAN_REDACTED]", text, flags=re.I)
    text = re.sub(r"\b[\w.+-]+@[\w.-]+\.[A-Za-z]{2,}\b", "[EMAIL_REDACTED]", text)
    text = re.sub(r"(?<!\d)(?:\+91[- ]?)?[6-9]\d{9}(?!\d)", "[PHONE_REDACTED]", text)
    return text


def safe_compare_token(supplied: str | None, expected: str) -> bool:
    return bool(supplied) and hmac.compare_digest(supplied.encode(), expected.encode())


def request_fingerprint(text: str) -> str:
    return hashlib.sha256(text.encode("utf-8")).hexdigest()[:16]

