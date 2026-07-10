# 12 — API design and integration contracts

The target product HTTP surface is `contracts/openapi.yaml` (OpenAPI 3.1). It is normative for the
Phase 0–4 product design, while the runnable MVP exposes its smaller implementation surface from
each service at `/v3/api-docs` under `/api/v1`. `contracts/README.md` explains this intentional
staging boundary. This document defines conventions and behavior that span endpoints.
Provider-specific details remain adapters until selected and verified.

## API style

- HTTPS JSON REST under `/v1`; UTF-8; ISO 8601 UTC instants; ISO 4217 currency and integer minor units; BCP 47 language; ISO 3166-2 subdivisions where applicable.
- Opaque resource IDs. Clients must not parse IDs or infer resource existence from `403` versus `404`; return a policy-consistent not-found response.
- `snake_case` JSON and plural nouns. Commands appear only where a state transition is not clean CRUD (`:publish`, `:cancel`, `:read`).
- The server is authoritative for actor, owner, price, role, verification, confidence, timestamps, provider state and safety decisions.
- Response bodies never contain storage paths, secret/provider credentials, internal prompts, raw policy scores, or other users’ restricted fields.

## Headers and context

| Header | Direction | Use |
|---|---|---|
| `Authorization: Bearer` | request | Mobile/service/OIDC access token; browser may use secure session cookie instead |
| `X-CSRF-Token` | request | Required for cookie-authenticated mutations |
| `X-Request-Id` | both | Valid caller value accepted/normalized or generated; included in problems |
| `Idempotency-Key` | request | Required for retryable creates/consequential operations; actor+operation scoped |
| `If-Match` | request | Optimistic update/delete using current ETag/version |
| `ETag` | response | Resource version for concurrency/caching |
| `Accept-Language` | request | Presentation preference; never silently changes legal jurisdiction |
| `Retry-After` | response | Rate or transient unavailability guidance |

Jurisdiction is an explicit structured field or session setting, not inferred solely from IP/language. Purpose and authorization context are server-derived; clients cannot elevate access by sending a role/purpose field.

## Authentication and authorization

Use Authorization Code + PKCE for interactive OIDC and narrowly scoped client credentials/workload identity for services. Access tokens are short-lived and audience/scopes validated. The OpenAPI `oauth2` URLs are placeholders to configure with the selected identity service.

Scopes are coarse documentation; resource authorization remains RBAC + relationship/attribute policy. Example scopes: `profile`, `chat`, `documents`, `cases`, `lawyers`, `appointments`, `learning`, `notifications`, `admin:moderation`, `admin:knowledge`, `admin:audit`.

## Pagination, filtering, sorting

- Cursor pagination: `page_size` bounded and `page_after` opaque. Return `next_cursor`; do not expose total counts if expensive or privacy-sensitive.
- Filters are allowlisted and typed. User-provided raw query syntax or database field names are rejected.
- Sort uses a documented enum and stable ID tiebreak. Search/order avoids leaking protected ranking signals or resource presence.
- Date range maximums and export-specific workflows prevent unbounded reads.

## Errors

Use `application/problem+json`:

```json
{
  "type": "https://api.example.invalid/problems/validation",
  "title": "Request validation failed",
  "status": 422,
  "code": "validation_failed",
  "detail": "Review the highlighted fields.",
  "request_id": "req_opaque",
  "errors": [{"field": "jurisdiction.state_or_ut", "code": "required"}]
}
```

Stable codes include `authentication_required`, `step_up_required`, `forbidden`, `not_found`, `conflict`, `version_conflict`, `validation_failed`, `rate_limited`, `unsafe_file`, `provider_unavailable`, `ai_safely_abstained`, and `service_unavailable`. Detail is safe/localizable and does not reveal internals.

## Idempotency and concurrency

- For the same actor/operation/key and equivalent canonical payload, return the original status/body; a different payload returns conflict.
- Persist idempotency result with a documented expiry. Provider calls use a derived provider-safe key.
- Webhooks deduplicate on `(provider, provider_event_id)` and apply allowed state transitions even if late/out of order.
- Updates use `If-Match`; booking additionally enforces database capacity/overlap constraints.

## Async operations

Uploads, OCR/analysis, document generation, privacy export/erasure, external complaint delivery, KB ingestion/indexing, bulk notifications and some payments return `202` with an operation/resource state. Polling endpoints expose `queued/running/succeeded/failed/cancelled/needs_review` and safe errors; future event delivery may use authenticated webhooks or SSE with resumption.

## AI response contract

An AI answer must include:

- `response_type`: `legal_information`, `clarifying_question`, `abstention`, `urgent_escalation`, or `refusal`.
- Structured jurisdiction/language and `information_current_as_of` based on sources.
- Key points with claim-level citation IDs; citations name immutable source versions/spans.
- Assumptions/missing facts, suggested next steps, confidence band/factors, risk level, and escalation object.
- Versioned legal-information disclaimer stating no legal advice/representation/guaranteed outcome.

Clients must render safety/disclaimer and cannot relabel `abstention` as an answer. Numerical confidence, if returned to privileged evaluation tools, is not a probability of case success and is not public by default.

## Upload contract

1. `POST /uploads` declares name, byte length, client content type, checksum and purpose; response returns a bounded short-lived upload target and required headers.
2. Client uploads bytes to quarantine storage, then `POST /uploads/{id}:complete` with server-verifiable checksum/parts.
3. Document remains unavailable until scan state is `clean`; mismatch/unsafe files become rejected/quarantined.
4. Analysis is a separate asynchronous request tied to immutable document version.

Signed upload/download URLs are bearer capabilities: short-lived, method/object/size/type constrained, never logged, and issued only after current resource authorization.

## Payment webhook contract

- Public provider-specific URL, no end-user auth. Verify raw payload signature, timestamp tolerance and configured endpoint secret before parsing/acting.
- Reject invalid signature, accept/deduplicate known replays safely, enqueue processing quickly, and do not trust amount/currency/resource mappings without matching internal provider references.
- Unknown event types are recorded minimally and acknowledged/handled per provider contract; transition logic is allowlisted.
- A scheduled reconciliation queries/receives provider truth to resolve lost webhooks. API never marks paid solely from the client redirect.

## Compatibility and versioning

- Backward-compatible additions stay within `/v1`; removals/semantic changes require new version or negotiated deprecation.
- Enum consumers must tolerate unknown values where contract says extensible; servers do not repurpose an existing value.
- Deprecations publish replacement, sunset date, telemetry and migration guidance; security/safety removals may be faster with notice as feasible.
- Events and stored structured AI/document results carry independent schema versions.
- Contract diff and generated schema validation run in CI; implementation request/response tests use the committed OpenAPI.

## Provider adapter checklist

For identity, model, embeddings, OCR/translation, storage/scanning, payments, notifications, lawyer verification and legal sources document:

- Capability and data fields/purpose/location/retention/training/subprocessors.
- Authentication/signature, key rotation, scopes, IP/egress restrictions and sandbox.
- Timeouts, retry safety, idempotency, rate limits, ordering, callback verification and reconciliation.
- Error mapping, availability/degraded mode, observability, cost limits and kill switch.
- Security/privacy/legal/procurement approval, breach/deletion/exit terms and data export/removal test.
- Contract tests with recorded synthetic fixtures that contain no live credentials or personal data.

## API review checklist

- Object/list/search/export authorization including cross-case/tenant tests.
- Classification/minimization, consent/purpose, retention/deletion and audit event defined.
- Idempotency/concurrency/provider state and failure behavior defined.
- Schema/size/range/file/URL validation and output encoding defined.
- AI/legal disclaimer/confidence/escalation semantics preserved.
- Accessibility/localization-relevant messages and safe notification behavior considered.
- SLO, metrics, traces/log redaction, alert/runbook, rate/cost limit, feature flag and rollback ready.
