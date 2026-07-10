# 03 — Domain model and ERD

## Modeling conventions

- Primary identifiers are opaque UUID/ULID-style strings; public APIs never expose sequential database keys.
- All timestamps are UTC ISO 8601 instants. User-facing dates retain the source timezone and, where relevant, a court/forum calendar.
- Mutable records carry `created_at`, `updated_at`, and an optimistic `version`. Soft deletion is not a substitute for retention/erasure.
- Sensitive text is classified and may use application-level envelope encryption. Search indexes hold only fields explicitly approved for indexing.
- `organization_id` is nullable for consumer accounts and required for organization-owned resources. Resource authorization must not rely on an identifier guess.
- External provider identifiers are stored separately from internal IDs and never become primary keys.

## Complete conceptual ERD

```mermaid
erDiagram
  USER ||--o{ USER_ROLE : has
  ROLE ||--o{ USER_ROLE : grants
  USER ||--o{ SESSION : owns
  USER ||--o{ MFA_METHOD : configures
  USER ||--o{ CONSENT_RECORD : gives
  USER ||--o{ PRIVACY_REQUEST : submits
  USER ||--o{ NOTIFICATION : receives
  USER ||--o{ AUDIT_EVENT : acts_in

  USER ||--o{ CHAT_SESSION : owns
  CHAT_SESSION ||--o{ CHAT_MESSAGE : contains
  CHAT_MESSAGE ||--o{ ANSWER_CITATION : supported_by
  KNOWLEDGE_SOURCE_VERSION ||--o{ ANSWER_CITATION : cited_as
  CHAT_MESSAGE ||--o{ AI_RUN : produced_by
  AI_RUN ||--o{ AI_SAFETY_EVENT : emits
  CHAT_MESSAGE ||--o{ USER_FEEDBACK : receives

  USER ||--o{ DOCUMENT : owns
  CASE ||--o{ DOCUMENT : includes
  COMPLAINT ||--o{ DOCUMENT : evidences
  DOCUMENT ||--o{ DOCUMENT_VERSION : versions
  DOCUMENT_VERSION ||--o{ DOCUMENT_ANALYSIS : analyzed_as
  USER ||--o{ GENERATED_DOCUMENT : requests
  GENERATED_DOCUMENT ||--o{ GENERATED_DOCUMENT_VERSION : versions
  DOCUMENT_VERSION ||--o{ GENERATED_DOCUMENT_VERSION : informs

  USER ||--o{ CASE_PARTICIPANT : participates
  CASE ||--o{ CASE_PARTICIPANT : authorizes
  CASE ||--o{ CASE_NOTE : has
  CASE ||--o{ CASE_TASK : has
  CASE ||--o{ CASE_EVENT : tracks
  USER ||--o{ COMPLAINT : creates
  COMPLAINT ||--o{ COMPLAINT_EVENT : tracks

  USER ||--o| LAWYER_PROFILE : may_have
  LAWYER_PROFILE ||--o{ LAWYER_VERIFICATION : checked_by
  LAWYER_PROFILE ||--o{ AVAILABILITY_SLOT : offers
  LAWYER_PROFILE ||--o{ APPOINTMENT : accepts
  USER ||--o{ APPOINTMENT : books
  CASE o|--o{ APPOINTMENT : concerns
  APPOINTMENT ||--o{ PAYMENT : billed_by
  PAYMENT ||--o{ PAYMENT_EVENT : changes_via

  USER ||--o{ LEARNING_PROGRESS : records
  LEARNING_RESOURCE ||--o{ LEARNING_RESOURCE_VERSION : versions
  LEARNING_RESOURCE ||--o{ LEARNING_PROGRESS : learned_by

  KNOWLEDGE_SOURCE ||--o{ KNOWLEDGE_SOURCE_VERSION : versions
  KNOWLEDGE_SOURCE_VERSION ||--o{ KNOWLEDGE_CHUNK : splits_into
  USER ||--o{ MODERATION_REPORT : reports
  MODERATION_REPORT ||--o{ MODERATION_ACTION : resolved_by
  USER ||--o{ MODERATION_ACTION : performs
  LEGAL_HOLD ||--o{ LEGAL_HOLD_ITEM : contains
```

The ERD emphasizes high-value relations; join ownership and lifecycle fields below are normative for implementation.

## Identity, privacy, and authorization entities

| Entity | Key fields and constraints | Lifecycle / sensitivity |
|---|---|---|
| `User` | `id`, normalized email/phone hashes, encrypted contact values, display name, locale, timezone, status, eligibility state | Confidential; status: pending/active/locked/suspended/deactivated |
| `Role` | stable code (`citizen`, `lawyer`, `reviewer`, `support`, `privacy`, `admin`), description | Internal config; permissions remain separately versioned policy |
| `UserRole` | user, role, scope type/id, grantor, reason, starts/expires | Audited; no permanent emergency grant |
| `Session` | user, refresh-token family/hash, device metadata, risk state, created/last-used/expires/revoked | Security critical; rotate and detect reuse |
| `MfaMethod` | user, type, encrypted secret or credential public key, verified, recovery state | Security critical |
| `ConsentRecord` | user, purpose code, notice version, status, captured/withdrawn time, channel, evidence hash | Append-only history; current view derived |
| `PrivacyRequest` | requester, type (access/correction/erasure/grievance), scope, identity-check state, due-date config, decision, exception reason, completed time | Confidential; deadlines must be configuration reviewed by counsel |
| `LegalHold` / `LegalHoldItem` | hold authority, owner, dates, status; target entity/object and reason | Restricted; access separated from ordinary admin |
| `AuditEvent` | event ID, actor/service, action, target, outcome, request/correlation, time, IP/device digest, before/after field digest, justification | Append-only; exclude secret/raw content |

## AI and conversation entities

| Entity | Key fields and constraints | Lifecycle / sensitivity |
|---|---|---|
| `ChatSession` | owner, title, language, jurisdiction, status, disclaimer version | Restricted legal; active/archived/deletion_pending |
| `ChatMessage` | session, actor (user/assistant/system), content ciphertext, created time, status, parent message | Restricted legal; assistant messages expose safety metadata |
| `AiRun` | message, provider/model alias, prompt-policy/retrieval version, input/output token counts, latency, outcome, confidence band, risk level | Restricted operational; prompts not copied to general logs |
| `AnswerCitation` | assistant message, source version, chunk/span, claim index, relevance/entailment scores, display label | Integrity-critical; source version immutable |
| `AiSafetyEvent` | run, detector/policy version, category, severity, action, reviewer state | Restricted; keep descriptions minimal |
| `UserFeedback` | user, message, rating/reason, free-text optional, triage status | Confidential; not training consent by itself |

## Document, complaint, and case entities

| Entity | Key fields and constraints | Lifecycle / sensitivity |
|---|---|---|
| `Document` | owner, case/complaint optional, category, filename display, storage classification, status, retention class | Restricted legal |
| `DocumentVersion` | document, version number unique, object key, checksum, detected MIME, size, scan state, created by/time | Immutable content; object key never public |
| `DocumentAnalysis` | document version, analysis type, schema/model/policy version, status, structured result ciphertext, confidence, provenance spans | Restricted; draft/complete/failed/needs_review |
| `GeneratedDocument` | owner, template code, case/complaint optional, status, jurisdiction, language | Restricted; draft/review_requested/reviewed/exported |
| `GeneratedDocumentVersion` | generated document, version, inputs snapshot, rendered object, unresolved fields, citations, generated/reviewer identity | Immutable versions; exported drafts watermarked unless reviewed policy permits |
| `Complaint` | owner, category, respondent display, jurisdiction, description, requested resolution, channel, status | Restricted legal; no external submission absent explicit integration/confirmation |
| `ComplaintEvent` | complaint, type, occurred time, actor, external reference, minimal metadata | Append-only timeline |
| `Case` | title, owner organization optional, practice/topic, jurisdiction, status, sensitivity flags, opened/closed dates | Restricted legal |
| `CaseParticipant` | case, user/external contact, role, permissions, added/removed, legal basis/consent reference | Resource authorization source |
| `CaseNote` | case, author, encrypted body, visibility, version | Restricted; immutable revision history recommended |
| `CaseTask` | case, assignee, title, due instant/timezone, source, status | Confidential; due date is not represented as a guaranteed legal deadline |
| `CaseEvent` | case, event kind, event date/timezone, source, verification status, notes | Restricted; computed/legal dates must be explicitly reviewed |

## Marketplace and service entities

| Entity | Key fields and constraints | Lifecycle / sensitivity |
|---|---|---|
| `LawyerProfile` | user, public name, languages, jurisdictions, topics, biography, fee disclosure, public status | Public subset plus confidential internal fields |
| `LawyerVerification` | profile, declared enrolment identifiers encrypted/masked, authority/provider, evidence object, status, verifier, checked/expires, reason | Restricted; status: submitted/pending/verified/rejected/expired/revoked |
| `AvailabilitySlot` | lawyer, start/end, timezone, mode, capacity, status, version | Prevent double booking with transactional constraint |
| `Appointment` | citizen, lawyer, slot, case optional, mode, agenda ciphertext, status, cancellation reason, policy snapshot | Confidential/restricted |
| `Payment` | appointment, payer, amount minor units, currency, provider, provider refs, state, idempotency key, fee/tax breakdown | PCI scope minimized; no PAN/CVV |
| `PaymentEvent` | payment, provider event ID unique, type, signature result, received/processed time, payload digest, transition | Append-only; raw webhook retention minimized |

## Content, engagement, and operations entities

| Entity | Key fields and constraints | Lifecycle / sensitivity |
|---|---|---|
| `KnowledgeSource` | stable source identity, publisher, authority level, canonical reference, jurisdiction/topic/language | Internal until a version is published |
| `KnowledgeSourceVersion` | source, version, checksum, acquired/publication/effective/review/expiry dates, status, reviewer, change note | Immutable; only published effective versions retrievable |
| `KnowledgeChunk` | source version, ordinal, heading/path, text, citation span, embedding reference, ACL/publication state | Rebuilt indexes must preserve version link |
| `LearningResource` / `LearningResourceVersion` | stable resource; versioned content, locale, audience, source links, review state | Published educational content |
| `LearningProgress` | user, resource, state, percent, quiz result optional, last activity | Confidential engagement data |
| `Notification` | recipient, channel, template/version, minimal variables, status, send/read times, provider ref | Avoid embedding legal content in SMS/email by default |
| `ModerationReport` | reporter, target type/id, category, description, evidence ref, priority, state | Confidential/restricted |
| `ModerationAction` | report, actor, action, reason code, policy version, starts/expires, appeal state | High-impact and audited |

## Critical constraints and indexes

- Unique normalized active identity per permitted login identifier; preserve a tombstone/hash strategy only if counsel approves it for abuse prevention after erasure.
- One current generated/document version pointer, updated transactionally; immutable historical version rows.
- Unique `(provider, provider_event_id)` for webhook deduplication and unique `(actor, idempotency_key, operation)` within replay windows.
- Exclusion/locking constraint to prevent overlapping confirmed availability capacity.
- `CaseParticipant` and document parent references must be checked in every query, including search/vector retrieval and signed-download creation.
- Published knowledge version requires reviewer, checksum, effective interval, provenance, and supported jurisdiction/language.
- Audit partition/index by event time and target; access through bounded queries and exports.
- Full-text/vector indexes exclude withdrawn, expired, quarantined, deletion-pending, and unauthorized content.

## Deletion and provenance

Deletion is orchestrated, not a blind cascade: revoke access; cancel jobs/signed URLs; mark indexes; delete vectors and derivative caches; delete objects/rows where allowed; propagate to processors; preserve only approved legal-hold, financial, fraud, or audit subsets; and record an outcome without retaining erased content. Source-version and AI-run provenance is retained only according to the approved schedule and may need de-identification when a user message is erased.

The physical schema, database-specific constraints, and retention intervals require architecture, security, privacy, and Indian counsel approval before implementation.
