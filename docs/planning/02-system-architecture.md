# 02 — System and AI architecture

## Logical system context

```mermaid
flowchart LR
  subgraph People
    C[Citizen]
    L[Lawyer]
    A[Administrator / reviewer]
  end
  subgraph Clients
    WEB[Responsive web / PWA]
    OPS[Admin console]
  end
  EDGE[CDN, WAF, rate limits]
  API[API gateway / BFF]
  ID[Identity and session service]
  CORE[Core domain service]
  DOC[Document service]
  AI[AI orchestration service]
  SEARCH[Retrieval and search]
  WORK[Workflow / jobs]
  AUDIT[Audit service]
  PG[(Relational database)]
  OBJ[(Encrypted object storage)]
  VEC[(Search / vector index)]
  CACHE[(Cache / rate state)]
  QUEUE[(Queue / event bus)]
  KMS[Key and secret management]
  subgraph External adapters
    MODEL[Approved model providers]
    OCR[OCR / translation]
    PAY[Payment provider]
    MSG[Email / SMS / push]
    VERIFY[Lawyer / identity verification]
    LEGAL[Authoritative legal sources]
  end

  C --> WEB
  L --> WEB
  A --> OPS
  WEB --> EDGE --> API
  OPS --> EDGE
  API --> ID
  API --> CORE
  API --> DOC
  API --> AI
  API --> AUDIT
  CORE --> PG
  CORE --> QUEUE
  DOC --> OBJ
  DOC --> PG
  DOC --> QUEUE
  AI --> SEARCH
  AI --> MODEL
  AI --> PG
  SEARCH --> VEC
  WORK --> QUEUE
  WORK --> OCR
  WORK --> PAY
  WORK --> MSG
  WORK --> VERIFY
  WORK --> LEGAL
  ID --> CACHE
  AUDIT --> PG
  KMS -. envelope keys / credentials .-> ID
  KMS -.-> CORE
  KMS -.-> DOC
  KMS -.-> AI
```

External systems are represented as adapters, not completed integrations. Each requires provider selection, contracts, credentials, security review, failure-mode tests, reconciliation, and operational ownership.

## Deployable boundaries

An initial implementation may be a modular monolith plus isolated AI and worker processes. Boundaries below are code and authorization boundaries even if deployed together.

| Boundary | Responsibilities | Must not do |
|---|---|---|
| Web clients | Accessible UI, local draft state, safe rendering, upload orchestration | Persist bearer tokens in browser storage; render model HTML unsanitized |
| API gateway/BFF | Authentication enforcement, request IDs, quotas, coarse policy, response shaping | Contain business authorization as the only enforcement layer |
| Identity | Credentials/federation, MFA, sessions, refresh rotation, recovery, device/session revocation | Read case documents or AI prompts |
| Core domain | Users, consents, cases, complaints, lawyers, appointments, payments, learning, notification state | Call a payment or government endpoint synchronously inside a database transaction |
| Document service | Presigned upload, quarantine, scanning state, metadata, analysis jobs, generation/versioning | Trust file type/filename; expose storage keys directly |
| AI orchestration | Intent/risk routing, context construction, retrieval, model policy, citations, confidence, evaluation trace | Train on private content by default; bypass authorization for retrieval |
| Retrieval/search | ACL-filtered lexical/vector search, source versions, citation spans | Return unpublished/expired sources to ordinary users |
| Worker/workflow | Idempotent asynchronous tasks, retries, notifications, reconciliation | Retry non-idempotent provider operations without keys/state checks |
| Audit | Append-only security/domain events, tamper-evidence, export controls | Store raw secrets, full prompts, or unnecessary document bodies |
| Admin console | Verification, moderation, KB publishing, incident/privacy workflows | Grant universal access merely because a user has an admin role |

## Request and event conventions

- Every request receives `X-Request-Id`; callers may supply a valid value and the edge normalizes it.
- Mutating endpoints that may be retried accept `Idempotency-Key`, scoped to actor + route + canonical payload, with a bounded replay window.
- Authorization is enforced in the BFF and again in the owning domain service with tenant/resource predicates.
- Database commits precede event publication through a transactional outbox. Consumers deduplicate on event ID.
- Events use an envelope: `event_id`, `event_type`, `schema_version`, `occurred_at`, `actor`, `subject`, `correlation_id`, `data_classification`, and minimal `payload`.
- Public error responses follow RFC 9457-style problem details, omit internals, and preserve a support-safe correlation ID.

## AI and knowledge architecture

```mermaid
flowchart TD
  Q[User message + locale + jurisdiction] --> P0[Input controls: auth, quota, size, injection and harm signals]
  P0 --> CLASS[Intent, topic, urgency, risk, required facts]
  CLASS -->|Immediate danger / urgent deadline| URG[Safety response + verified emergency / lawyer escalation]
  CLASS --> PLAN[Retrieval plan]
  PLAN --> ACL[ACL, jurisdiction, language, effective-date filters]
  ACL --> HYB[Hybrid lexical + semantic retrieval]
  HYB --> RERANK[Rerank and authority/diversity checks]
  RERANK --> PACK[Context pack with immutable source versions]
  PACK --> GEN[Policy-bound generation]
  GEN --> VERIFY[Claim extraction and citation entailment checks]
  VERIFY --> SCORE[Confidence + risk decision]
  SCORE -->|High enough and low risk| ANSWER[Cited legal-information response]
  SCORE -->|Missing/conflicting facts| CLARIFY[Ask bounded clarification]
  SCORE -->|Low confidence or high impact| ABSTAIN[Qualified abstention + human escalation]
  ANSWER --> TRACE[Redacted evaluation trace and feedback hook]
  CLARIFY --> TRACE
  ABSTAIN --> TRACE
  URG --> TRACE

  SRC[Approved legal sources] --> INGEST[Acquire, hash, parse, classify]
  INGEST --> REVIEW[Legal/editorial review]
  REVIEW -->|publish| INDEX[Versioned chunks + metadata + embeddings]
  INDEX --> HYB
  REVIEW -->|reject/expire| HOLD[Not retrievable]
```

### Knowledge-source state machine

`draft → ingested → review_pending → published → superseded/withdrawn/expired`. Only published versions inside their effective interval are available to end-user retrieval. Emergency withdrawal invalidates caches and indexes. A source record retains authority level, jurisdiction, topic, language, canonical URL/reference, publisher, publication/effective dates, checksum, reviewer, and provenance.

### AI trust boundaries

1. User content and retrieved text are untrusted data, never executable instructions.
2. The orchestration layer owns the system policy; retrieved documents cannot override it.
3. Tools are allowlisted, schema-validated, scoped to the actor, and separated into read and consequential action classes.
4. Consequential actions require a deterministic preview, fresh authorization, explicit confirmation, and idempotency key.
5. Provider prompts use minimum necessary content and contractual no-training/no-retention settings where available; provider behavior must be verified rather than assumed.

## Primary synchronous flows

### Chat

1. BFF authenticates and verifies session, consent version, quota, and conversation ownership.
2. AI service stores the user message with restricted classification, runs safety/intent routing, and retrieves only authorized published sources.
3. A model produces a structured candidate; post-processing verifies citations and determines confidence/escalation.
4. The API persists answer, source-version links, model/policy version, confidence band, disclaimer version, and evaluation status before streaming completion state.
5. Failure yields a safe retryable status or abstention; it never substitutes an uncited generic answer for a failed legal retrieval.

### Document upload and analysis

1. API creates an `upload_pending` document and short-lived, content-length-bound upload authorization.
2. Client uploads directly to quarantine storage; checksum/finalize event starts MIME inspection and malware scanning.
3. Clean files move to protected storage; rejected files are isolated and removed per security retention.
4. OCR/classification/analysis runs asynchronously; outputs include page/span provenance and unresolved fields.
5. Access checks apply to both metadata and bytes. Exports use short-lived signed downloads and audit events.

### Appointment/payment

1. Server locks/checks an availability slot and creates a pending appointment.
2. Payment intent is created with the provider using an idempotency key; no card data traverses platform APIs.
3. Signed provider webhook updates internal payment state after timestamp/replay validation.
4. A workflow confirms/cancels the appointment and sends notifications from committed state.
5. Scheduled reconciliation detects missing or contradictory webhooks.

## Data classification

| Class | Examples | Minimum handling |
|---|---|---|
| Public | Published learning content, public lawyer profile fields | Integrity, provenance, safe caching |
| Internal | Feature flags, non-sensitive operational metadata | Authenticated staff access |
| Confidential | Contact details, appointments, payment references | Encryption, least privilege, redacted logs |
| Restricted legal | Case facts, chats, uploads, generated drafts, complaint evidence | Field/object isolation, strong audit, minimal processing, no default model training |
| Security critical | Password hashes, refresh-token hashes, MFA secrets, signing keys | Dedicated secret/key systems, never logged, tightly scoped access |

## Architecture decisions to record before production

- Modular monolith versus service extraction triggers and team ownership.
- Primary region, disaster-recovery topology, data residency, database isolation, and key hierarchy.
- Identity provider/build choice, passkey and federation support, age/guardian model.
- Model/provider routing and private inference requirements by data class.
- Search/vector technology and ACL-filter correctness guarantees.
- Malware, OCR, translation, messaging, payments, and lawyer-verification providers.
- Immutable audit approach and externally verifiable timestamp/hash anchoring, if required.
