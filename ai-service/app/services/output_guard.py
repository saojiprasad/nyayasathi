import re


_GUARANTEE_PATTERNS: tuple[tuple[re.Pattern[str], str], ...] = (
    (re.compile(r"\byou will (definitely |certainly )?win\b", re.I), "the outcome cannot be predicted"),
    (re.compile(r"\bguaranteed to (win|succeed)\b", re.I), "not guaranteed to succeed"),
    (re.compile(r"\bthis is definitely illegal\b", re.I), "this may be unlawful, depending on the facts"),
    (re.compile(r"\bi am your (lawyer|advocate)\b", re.I), "I am an informational AI assistant"),
)


def remove_legal_certainty(text: str) -> tuple[str, bool]:
    changed = False
    result = text
    for pattern, replacement in _GUARANTEE_PATTERNS:
        result, count = pattern.subn(replacement, result)
        changed = changed or count > 0
    return result.strip(), changed

