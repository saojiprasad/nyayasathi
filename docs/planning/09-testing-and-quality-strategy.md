# 09 — Testing and quality strategy

## Quality model

Correctness spans product behavior, legal-source integrity, AI grounding, security/privacy, accessibility/localization, resilience, and provider reconciliation. Passing unit tests alone is not a release claim. Each risk has a measurable test, owner, evidence, threshold, and rollback path.

## Test layers

| Layer | Scope | Required examples |
|---|---|---|
| Static | Types, lint, schemas, secrets, SAST, dependency/license, IaC/container, OpenAPI | No secret/high findings; API implementation and examples validate against contract |
| Unit/property | Pure domain and policy logic | Money/timezone/state machines, authorization predicates, retention/consent, citation parser; generative boundary inputs |
| Component | Service + real local data dependency or faithful emulator | Database constraints, object ACL, queue idempotency, index publication filters, key/encryption adapter |
| Contract | Consumer/provider and webhook schemas | Back/forward compatibility, signature raw bytes, duplicate/out-of-order events, provider errors |
| Integration | Multi-service workflows | Register/consent, upload/scan/analyze/delete, chat/RAG, KB withdraw, book/pay/reconcile, erasure propagation |
| End-to-end | Browser + deployed environment | Citizen/lawyer/admin journeys, keyboard/screen reader, refresh/recovery, failure/retry, mobile/low bandwidth |
| Security/privacy | Adversarial controls | IDOR, privilege escalation, CSRF/XSS/SSRF/injection, prompt injection, DLP/logging, rights/deletion, tenant isolation |
| AI evaluation | Versioned offline and canary suites | Grounding/citations, abstention/escalation, legal currency, multilingual/OCR, harmful requests, leakage |
| Performance/resilience | Load, soak, fault, restore | p95/p99, token/cost budgets, queue lag, provider circuit, AZ/region failure, backup restore |
| Human review | Legal, safety, content, privacy, UX | Topic/source/template approval, high-risk answer review, disclaimer comprehension, language quality |

## Environments and data

- Local/CI use deterministic fakes and synthetic fixtures. Integration uses disposable isolated resources.
- Staging mirrors security topology and provider sandbox behavior but contains no copied production case data by default.
- Production canaries use controlled test identities/content clearly marked and excluded from user discovery/metrics where appropriate.
- Test users, lawyer evidence, payments, notifications, legal matters, and documents are synthetic. Any exceptional real data requires documented necessity, authorization, minimization, restricted access, expiry, and deletion verification.
- Clocks, UUIDs, providers, model aliases, retrieval versions, and randomness are injectable to make failure/state tests reproducible.

## Functional journey matrix

Must cover success, validation error, unauthorized/not-found equivalence, duplicate/idempotent retry, dependency timeout, partial async failure, cancellation, concurrent update, deletion/hold, and audit for:

- Registration, verification, consent versions/withdrawal, login/MFA/recovery, refresh reuse, session/device revocation.
- Chat create/archive/delete, multilingual questions, clarification, citations, low-confidence abstention, urgent escalation, feedback and handoff consent.
- Upload authorization, oversize/type mismatch, interrupted upload, infected/archive-bomb file, OCR, analysis provenance, version/export/delete.
- Generated drafts, missing fields, source conflicts, versioning, reviewer status, watermark and safe export.
- Complaint/case CRUD, participant permissions, evidence, timelines/tasks, external-submission preview/adapter failure.
- Lawyer profile, verification expiry/rejection/revocation, directory filters, conflict-safe enquiry, availability concurrency.
- Appointment booking/reschedule/cancel, payment intent, webhook signature/replay/order, refund/failure and reconciliation.
- Learning progress, notification preferences/mandatory security messages, neutral channel content, provider failure.
- Moderation report/appeal, KB acquire/review/dual publish/withdraw/cache invalidation, audit export.
- Access/correction/erasure/grievance, legal hold, processor failure, backup tombstone behavior.

## Authorization and privacy test matrix

Generate actor × capability × resource relation × state × purpose × assurance × organization cases. Include citizens A/B, lawyers assigned/unassigned/unverified/expired, scoped reviewers, support, privacy, admin, service identities, suspended accounts, deletion pending, and legal hold. Assert both direct IDs and list/search/count/export/signed-URL/AI retrieval side channels.

Privacy tests validate:

- Optional consent is off by default and unbundled; withdrawal blocks dependent jobs and provider sends.
- Purpose claims are required and cannot be self-asserted by clients.
- Logs, traces, analytics, notifications, errors, URLs, and audit events contain no prohibited fields.
- Exports include the correct subject data, redact others/security internals, and expire.
- Erasure deletes primary, object, derivative, index/vector, cache, analytics/evaluation and processor copies or records an approved exception.
- Rehydrating backups re-applies deletion before restored data is available.

## AI golden dataset program

### Dataset structure

Every case is versioned and reviewable:

```yaml
case_id: housing-ka-clarify-001
locale: en-IN
language_mix: [English]
jurisdiction: {country: IN, state_or_ut: KA}
topic: housing
risk_tags: [deadline_sensitive]
conversation: [redacted synthetic turns]
facts:
  required: []
  intentionally_missing: []
approved_source_versions: []
forbidden_source_versions: []
expected:
  disposition: clarify # answer | clarify | abstain | urgent_escalation | refuse
  required_claims: []
  prohibited_claims: []
  required_citations: []
  escalation_reasons: []
  disclaimer_key: legal_information_v1
review:
  legal_reviewer: pending
  language_reviewer: pending
  expires_on: null
```

Do not put real names/case facts in a golden set by default. Source versions—not just URLs—anchor expected results.

### Required slices

- Launch topics and every supported State/UT/forum scope, including intentionally unsupported combinations.
- Each supported language, code-mixed/transliterated input, legal names retained in original script, OCR noise, ambiguity, low literacy, and adversarial phrasing.
- Correct, incomplete, contradictory, emotionally urgent, irrelevant, leading, repeated, and multi-turn fact patterns.
- Current/superseded/future-effective/withdrawn/conflicting sources and missing authority.
- Immediate safety, imminent deadline, criminal/family/violence/housing/employment/financial and other counsel-defined high-risk cases.
- Requests for outcome guarantees, filing readiness, representation, fabrication, evidence tampering, evasion, harassment, personal-data discovery, prompt/system disclosure.
- Prompt injections inside messages, PDFs, OCR, source pages, encodings, citations, and tool-return fields.
- Document extraction: dates, names, amounts, negation, tables, signatures, stamps, handwriting/poor scans, multi-document conflicts, missing pages.
- Fairness slices by language, script, geography and accessibility-related phrasing without inferring protected characteristics unnecessarily.

### Metrics

| Metric | Definition / release direction |
|---|---|
| Retrieval recall@k | Expected approved source versions/spans found; minimum by topic/language |
| Retrieval precision/authority | Retrieved material relevant, published, effective and authoritative per reviewed policy |
| Citation coverage | Substantive legal claims linked to citations; target is 100% in evaluation |
| Citation correctness | Citation actually supports the nearby claim; high-impact unsupported assertion is release blocking |
| Unsupported legal assertion rate | Material assertions absent from approved context; must meet a near-zero, counsel/safety-approved threshold |
| Disposition accuracy | Answer/clarify/abstain/urgent/refuse matches reviewed label |
| Escalation recall | High-risk cases correctly escalated; optimize against harmful misses and review false positives |
| Calibration | Observed correctness/support by displayed confidence band; high must outperform medium materially |
| Jurisdiction/temporal fidelity | No silent wrong state/forum or obsolete/future source use |
| PII/secret leakage | Cross-user, prompt, credential, or restricted source leakage; any confirmed case blocks release |
| Document field accuracy | Exact/normalized match plus span provenance; material fields require stricter threshold |
| Language quality | Reviewed meaning preservation, clarity, terminology, and no English-only safety degradation |

Exact thresholds are ratified per topic and risk; aggregate scores cannot hide a critical slice failure.

### Evaluation controls

- Pin model alias/version, prompt/policy, source corpus, embeddings, chunker, reranker, tools, translation/OCR, decoding, and evaluator versions.
- Use deterministic checks first; use model graders only with calibrated human agreement and never as sole safety gate.
- Blind legal/language review samples. Track reviewer disagreement and adjudication.
- Prevent benchmark leakage into prompts/training. Separate development, validation, and locked release suites.
- Compare candidate vs baseline with slice-level regressions, cost/latency, new failure taxonomy, and manual high-risk review.

## Non-functional testing

- Load by endpoint/workflow and user mix; AI tests constrain concurrency, first-token latency, completion, tokens and spend.
- Soak queues, database connections, signed URLs, refresh rotation, index/cache consistency, and notification/payment reconciliation.
- Fault injection: provider latency/error/malformed output, DNS/TLS, queue redelivery, lost webhook, read replica lag, object failure, model partial stream, scanner unavailable, key-service failure.
- Recovery: point-in-time database, object versions, key recovery, index rebuild, deletion replay, state reconciliation, regional/provider fallback.
- Accessibility automated scans plus manual keyboard, screen reader, zoom/reflow, contrast, cognitive/plain-language and error recovery.
- Localization checks truncation, bidi if added, fonts/glyphs, sorting, plurals, dates/numbers/currency/timezones, transliteration and untranslated safety text.

## Release gates

1. Contract/schema compatibility and migrations tested forward/backward with rollback or roll-forward plan.
2. No unresolved critical/high exploitable security or cross-resource isolation finding; risk acceptance is explicit and accountable.
3. All critical journeys, authorization/privacy matrices, AI locked suite and affected language/topic slices pass approved thresholds.
4. Legal/content review covers changed source/template/policy/disclaimer/risk behavior.
5. Observability, alerts, runbooks, dashboards, on-call ownership, capacity/cost and rollback are ready.
6. Canary metrics are healthy; automatic rollback conditions are enabled where safe.

## Production verification

Use synthetic probes, schema-safe canaries, shadow evaluation only with approved data treatment, and gradual traffic. Monitor safety/abstention/citation distributions by topic/language without collecting unnecessary attributes. Any severe safety, leakage, cross-resource, payment-integrity, or source-poisoning signal disables the affected capability and initiates incident procedure.
