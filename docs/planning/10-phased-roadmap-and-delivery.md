# 10 — Phased roadmap and delivery

## Delivery approach

Phases are capability and evidence gates, not calendar promises. Do not advance because a demo works; advance when acceptance evidence, ownership, runbooks, legal/privacy/security review, and rollback are complete. A small jurisdiction/topic/language pilot is safer than superficially broad launch.

## Phase 0 — Decisions, foundations, and governance

Deliver:

- Confirm launch users, jurisdictions, topics, languages, age eligibility, complaint model, lawyer model, and business/payment responsibilities.
- Obtain Indian counsel review of product boundaries, disclaimers, urgent/escalation rules, templates, lawyer-verification wording, notices, DPDP/sectoral applicability, retention and grievance workflows.
- Approve data inventory/flows, purpose/legal-ground register, processor shortlist, residency, threat model, security baseline, AI risk taxonomy and evaluation rubric.
- Establish repository, ADRs, API conventions, design system/accessibility, CI security/provenance, environments, identity, audit, telemetry redaction, key/secret hierarchy and incident process.

Exit: accountable owners approve scope and unresolved legal/provider questions are explicit launch blockers; baseline controls and synthetic CI work without production data.

## Phase 1 — Safe legal-information pilot

Deliver:

- Registration/login/MFA/session/consent/privacy settings.
- Citizen AI chat for one tightly bounded, counsel-approved topic/jurisdiction/language set.
- Reviewed knowledge ingestion/version/publish/withdraw, hybrid retrieval, citations, confidence/abstention, disclaimer and feedback.
- Admin KB and AI-safety review queues; immutable audit; rate/abuse controls.
- Golden datasets, accessibility/localization baseline, dashboards/runbooks and provider-disabled fallback.

Excluded: consequential external actions, autonomous filing, broad document analysis, payments.

Exit: locked AI/security/privacy/accessibility suites pass slice thresholds; source withdrawal and model/provider shutdown drills work; legal reviewers approve pilot content and wording.

## Phase 2 — Documents, drafts, complaints, and privacy operations

Deliver:

- Quarantined uploads, malware/type controls, OCR adapter, span-provenant extraction and user fact review.
- Versioned generated drafts with unresolved-field checks, citations, watermarks and export.
- Complaint and case workspaces with participant/resource authorization; complaint draft-only by default.
- Rights/grievance intake, export/correction/erasure orchestration, legal hold, processor deletion and backup deletion replay.
- Expanded topic/language set only when each slice passes review.

Exit: infected/adversarial documents cannot escape quarantine; extraction golden sets pass; cross-case tests pass; erasure drill covers all stores/providers; drafts cannot present as filing-ready.

## Phase 3 — Lawyer marketplace and appointments

Deliver:

- Lawyer profile and evidence workflow with independent verification, expiry/revocation and accurate public badge language.
- Search/filter with explainable ordering, conflict-safe enquiries, scoped handoff consent and resource sharing.
- Availability, concurrency-safe booking/reschedule/cancel, appointment notifications and representation-status messaging.
- Lawyer matter workspace and reviewed AI summaries that preserve provenance.

Exit: verification authority/provider and refresh policy are approved/tested; unverified/expired users cannot access lawyer capabilities; conflict-safe disclosure and appointment race tests pass.

## Phase 4 — Payments and selected integrations

Deliver:

- Provider-hosted payment intent, signed/replay-safe webhook, internal state machine, reconciliation, refunds/cancellations, receipts/tax fields per approved commercial model.
- Approved notification channels and optional complaint/legal-source/verification integrations behind provider adapters.
- Provider failure/degraded modes, contracts, security/privacy assurance, support/reconciliation ownership.

Exit: no card secrets enter platform; webhook disorder/replay/failure tests pass; finance reconciliation and user dispute/refund runbooks are approved; external status is never overstated.

## Phase 5 — Controlled scale and breadth

Deliver:

- Incremental topics, jurisdictions, languages, templates, providers and organization features driven by golden-set/legal-review capacity.
- SLO/capacity/cost tuning, multi-region/DR only where justified, continuous access reviews and processor reassessments.
- Fairness/comprehension monitoring, source currency automation with human publish control, responsible experiments, independent security/privacy/AI assurance.

Exit: each expansion has data/source ownership, review cadence, test coverage, incident support and rollback; aggregate growth does not conceal language/jurisdiction safety regressions.

## Workstreams and accountable outcomes

| Workstream | Accountable outcome |
|---|---|
| Product/design/accessibility | Comprehensible, accessible journeys and honest state/limitations |
| Indian legal/content | Approved scope, source precedence/currency, templates, wording, escalation, review expiry |
| Privacy/governance | Inventory, notices/purpose, rights/retention/processor controls and evidence |
| Security/platform | Identity, authorization, encryption, secure SDLC, detection, incident/DR and assurance |
| Backend/data | Transactional domain, API/idempotency, workflows, deletion, audit and reconciliation |
| AI/search | Source pipeline, retrieval, generation/verifier, confidence, evaluation and kill switches |
| Web/mobile | Accessible/localized citizen, lawyer and operations clients with safe rendering |
| Operations/support | Queues, runbooks, communications, quality review and escalation staffing |
| Finance/marketplace | Commercial policy, provider reconciliation, disputes/refunds and reporting |

## Dependency order

```mermaid
flowchart LR
  GOV[Scope + legal/privacy/security decisions] --> FOUND[Identity, policy, audit, data classification]
  FOUND --> KB[Reviewed knowledge lifecycle]
  KB --> AI[Bounded RAG + evaluation]
  FOUND --> DOC[Secure document lifecycle]
  AI --> DRAFT[Generated drafts]
  DOC --> DRAFT
  FOUND --> RIGHTS[Rights/retention orchestration]
  FOUND --> VERIFY[Lawyer verification]
  VERIFY --> BOOK[Handoff + appointments]
  BOOK --> PAY[Payments + reconciliation]
  AI --> SCALE[Topic/language expansion]
  RIGHTS --> SCALE
```

## Rollout controls

- Feature flags are server-authoritative, audited, scoped by cohort/jurisdiction/language and default off.
- Internal synthetic → invited expert → limited user pilot → percentage canary → broader availability.
- Separate kill switches for AI generation, each tool/provider, uploads/OCR, exports, KB version, lawyer handoff, booking and payments.
- Rollback includes code, schema compatibility, configuration/policy, model/prompt, corpus/index, templates and provider routing.
- User-impact communications distinguish service outage from legal-source/safety correction.

## Program metrics

Track safety and user outcomes ahead of growth: unsupported assertion/citation defects, correct abstention/escalation, source expiry, unresolved draft fields, access denials/anomalies, erasure completion/exceptions, verification staleness, payment reconciliation gaps, accessibility failures, incident/control corrective actions, user comprehension and successful human handoffs. Never optimize engagement by suppressing disclaimers or escalation.

## Definition of done

A capability is done only when implementation, tests, migrations, contract, threat/privacy review, legal/content approval where needed, accessibility/localization, observability, SLO/capacity, runbook/on-call/support, data/retention map, audit, feature flag, rollback, and user documentation are complete.
