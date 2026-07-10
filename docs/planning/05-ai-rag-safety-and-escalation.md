# 05 — AI, RAG, confidence, and escalation

## Contract with the user

Every AI response is presented as general legal information. It shows the selected jurisdiction and language, an “information current as of” value derived from source review dates, source citations, a confidence band, unresolved assumptions, and a persistent disclaimer. It never claims to create a lawyer-client relationship, guarantee an outcome/deadline, or certify a generated document as filing-ready.

## End-to-end decision workflow

```mermaid
stateDiagram-v2
  [*] --> Intake
  Intake --> UrgentSafety: immediate danger / imminent high-impact event
  Intake --> Clarify: jurisdiction or critical facts absent
  Intake --> Retrieve: sufficiently scoped
  Retrieve --> Abstain: no approved/effective sources
  Retrieve --> ResolveConflict: sources conflict or temporal ambiguity
  ResolveConflict --> HumanEscalation: material conflict cannot be explained safely
  ResolveConflict --> Generate: conflict is explainable with qualifications
  Retrieve --> Generate: adequate context
  Generate --> VerifyClaims
  VerifyClaims --> Repair: unsupported or malformed citations
  Repair --> VerifyClaims: bounded retry
  Repair --> Abstain: retry exhausted
  VerifyClaims --> Score: claims supported
  Score --> Answer: low risk and threshold met
  Score --> Clarify: missing fact can safely resolve uncertainty
  Score --> HumanEscalation: high impact, low confidence, or user requests advice
  UrgentSafety --> HumanEscalation
  Clarify --> [*]
  Answer --> [*]
  Abstain --> [*]
  HumanEscalation --> [*]
```

## Intake and risk classification

Signals are policy inputs, not diagnoses. Categories include:

- Immediate physical safety, self-harm, violence, trafficking, child safety, or urgent detention.
- Imminent court/tribunal/police/government deadline or proceeding.
- Criminal allegations, domestic violence, eviction/housing loss, employment termination, financial loss, immigration/citizenship, family/child matters, or other high-impact topics set by counsel.
- Requests to evade law enforcement, fabricate evidence, impersonate, harass, or misuse personal data.
- Personalized representation/advice request, outcome prediction, or request to contact/file/pay externally.
- Prompt-injection/data-exfiltration attempts in user text or uploaded/retrieved content.

Urgent messaging and destination numbers/links must be jurisdictionally verified, localized, monitored for staleness, and configured by legal/safety owners. Never invent an emergency contact.

## Retrieval pipeline

1. Normalize language while retaining original text and legal names; detect code-mixing.
2. Create a retrieval plan with topic, jurisdiction (India + State/UT/local/forum where needed), source authority, effective date, and query variants.
3. Apply publication, ACL, purpose, language, jurisdiction, and effective-interval filters before ranking.
4. Run hybrid lexical/semantic retrieval and rerank for legal issue match, authority, recency/effectivity, and source diversity.
5. Reject unapproved, withdrawn, superseded, unverifiable, or orphaned chunks.
6. Build a token-bounded context with immutable source-version IDs and precise spans.
7. Detect material conflicts and prefer explanation/escalation over silently choosing a source.

Source authority tiers and topic-specific precedence must be approved by counsel. The system must not assume every government page is current or that every secondary source controls a question.

## Structured generation and verification

The model returns a schema, not arbitrary rendered HTML:

- `summary`
- `key_points[]` with `claim_id` and citation IDs
- `assumptions[]` / `missing_facts[]`
- `options[]` and non-guaranteed `suggested_next_steps[]`
- `urgency` and `risk_level`
- `confidence` (`band`, numerical internal score, factors)
- `escalation` (`recommended|required`, reasons, permitted channels)
- `disclaimer` version and text key

Post-generation checks parse claims, ensure each substantive legal claim has one or more valid citations, verify citation spans support the claim, detect contradictions/numbers/dates, validate language/jurisdiction, scan for disallowed guarantees, and sanitize rendering. A bounded repair pass may correct formatting/support; it cannot invent a missing source.

## Confidence policy

The displayed band is a calibrated product decision, not the model’s self-reported probability. An illustrative internal score combines:

`coverage × authority × entailment × jurisdiction_match × temporal_validity × retrieval_stability × fact_completeness`, with hard safety gates.

| Band | Required conditions | User behavior |
|---|---|---|
| High | Strong approved sources, citation coverage, clear jurisdiction/effective dates, high entailment, adequate facts, low-risk topic | Provide qualified, cited legal information and next steps |
| Medium | Sources support a general answer but facts, jurisdiction detail, or source agreement is incomplete | State assumptions, ask/offer clarification, recommend review for consequential action |
| Low | Weak/no source, conflict, failed citation checks, incomplete material facts, out-of-scope topic, or detector failure | Abstain from a definitive answer and offer a lawyer/safety/content-review path |

Hard gates override a numeric score. High-impact personalized questions, imminent deadlines, filing-ready requests, and requests for representation may require human review even with good sources. Thresholds must be calibrated per topic/language using evaluation data and approved by AI safety and legal owners.

## Escalation types

| Trigger | Response | Handoff data |
|---|---|---|
| Immediate safety signal | Brief supportive safety message and verified emergency/helpline route; do not prolong AI interview | Minimum necessary; no automatic disclosure without a reviewed legal basis/emergency policy |
| Imminent procedural deadline | Flag urgency, avoid deadline calculation guarantees, recommend prompt qualified help | User-confirmed facts, timestamps, cited sources, uncertainty |
| Low confidence / source conflict | Explain limitation and offer content-review or lawyer route | Question, jurisdiction, citations/conflicts; private history only with consent |
| Personalized high-impact advice | Provide general information and recommend an advocate | User-selected summary/documents; explicit scoped consent |
| User requests lawyer | Show suitable directory/filter or booking flow; avoid outcome claims | Contact/agenda and chosen documents only |
| Suspected abuse / prohibited request | Refuse unsafe assistance; offer safe lawful alternatives where possible | Policy metadata; moderator content only under scoped review rules |
| User disputes answer | Preserve feedback and source version for review; do not argue | Message/run IDs, rating/reason, redacted trace |

Handoff preview shows exactly what will be shared, recipient/purpose, and how to revoke before delivery when feasible. Creating a handoff does not mean a lawyer has accepted representation.

## Generated-document safety

- Templates are versioned and approved per jurisdiction/topic/language.
- User-supplied facts, extracted facts, assumptions, suggested language, sources, and unresolved placeholders remain distinguishable.
- Required fields cannot be silently synthesized. Dates, amounts, names, forum, and identifiers receive deterministic validation.
- Drafts show a watermark/status and a review checklist. “Lawyer reviewed” can be applied only by an authorized lawyer with timestamp and version; it does not promise legal sufficiency.
- Export records template/model/policy/source versions and warnings. External filing/sending is a separate, explicit, approved action.

## Prompt-injection and tool safety

- Mark all user, document, webpage, and retrieved text as untrusted delimiters; never interpolate it into policy instructions.
- Strip active content, inspect archives, bound document/page/token size, and avoid following document instructions.
- Tools use fixed schemas and allowlists. The model proposes arguments; deterministic policy authorizes and the service executes.
- Retrieval results cannot reveal system prompts, other users’ content, unpublished sources, credentials, or connector data.
- Require fresh confirmation and step-up for external transmission, payment, deletion, sharing, or privilege changes.
- Run adversarial corpora across languages, scripts, OCR noise, encoded payloads, and multi-turn attacks.

## Evaluation and release gates

Offline suites measure retrieval recall/precision, source authority/effectivity, citation correctness and coverage, unsupported legal assertion rate, abstention precision/recall, escalation recall on high-risk cases, jurisdiction/language fidelity, harmful-request handling, PII leakage, prompt-injection resistance, document-field accuracy, latency, and cost.

No model, embedding, prompt, source, chunking, translation, or policy change reaches broad traffic without versioned evaluation, legal/safety review for impacted topics, canary, monitoring, and rollback. Online feedback is triage data—not proof of correctness and not model-training consent.

## Trace and privacy

Store the minimum trace required to reproduce and audit: request/run IDs, policy/model alias and version, source-version IDs/spans, confidence factors, detector outcomes, latency/token metadata, disclaimer version, and user feedback. Full prompt/message/document content stays in restricted domain stores under its own retention and is not copied into broad observability systems.

## Failure behavior

- Model unavailable: return a transparent retry state; optionally provide deterministic search results, never a fabricated answer.
- Retrieval unavailable: no legal-answer generation from model memory.
- Citation verifier unavailable: hold or label response unavailable; do not promote to high confidence.
- Translation uncertainty: show the original supported-language excerpt and flag translation limits.
- Streaming interruption: mark message incomplete and prevent it from being cited/exported as complete.
- Stale/withdrawn source detected: invalidate impacted cached answers and queue review/notification according to policy.

All topic rules, risk levels, confidence thresholds, disclaimer wording, and urgent-help routes require qualified Indian legal/safety review and periodic revalidation.
