# 01 — Product scope and principles

## Product intent

Build a multilingual, India-focused platform that helps people understand general legal information, organize their facts and documents, create reviewable drafts, submit service complaints where an enabled integration exists, learn about legal processes, and find or schedule a verified lawyer. Lawyers receive matter-management and appointment tools. Administrators receive verification, moderation, knowledge-base, audit, and safety controls.

The platform must never imply that an AI response is a court prediction, a guaranteed outcome, a filing-ready document, or advice from an advocate. AI experiences display a persistent legal-information notice and use explicit escalation when uncertainty or harm risk is material.

## Actors and outcomes

| Actor | Primary outcome | Guardrail |
|---|---|---|
| Citizen/consumer | Understand options and next steps | Plain language, citations, uncertainty, and urgent-help routing |
| Lawyer | Receive suitable enquiries and manage appointments/cases | Independent conflict, identity, and professional checks remain required |
| Administrator | Keep users, content, providers, and knowledge sources safe | Least privilege, dual control for high-impact actions, immutable audit |
| Content/legal reviewer | Approve jurisdictional content and templates | Versioned sources, effective dates, review expiry, rollback |
| Support/safety operator | Resolve service issues and safety escalations | No unnecessary access to legal documents; audited break-glass access |
| Auditor/privacy owner | Demonstrate control operation and handle rights requests | Evidence, minimization, legal-hold-aware workflows |

## In scope

- Account, authentication, profile, consent, export/erasure request, notification preferences.
- AI chat with cited retrieval, language selection, confidence bands, feedback, safety policy, and lawyer escalation.
- Secure uploads, malware/quarantine workflow, OCR abstraction, structured analysis, and deletion.
- Reviewable document generation with source/fact provenance, versioning, export watermark, and lawyer-review state.
- Consumer/service complaint workspace with drafts, evidence checklist, status, and provider adapters.
- Case/matter workspace, notes, tasks, events, participants, documents, and access control.
- Searchable lawyer directory, verification workflow, availability, appointments, and payment intent/refund state.
- Legal-learning resources, quizzes/progress, notifications, moderation, knowledge-base publishing, and audits.

## Explicitly out of scope for initial launch

- Acting as an advocate; automatically accepting representation; giving privileged or fiduciary assurances.
- Autonomous filing, service of process, signing, notarization, police/court/government submissions, or deadline guarantees.
- Unreviewed outcome prediction, automated eligibility denial, or ranking lawyers by promised success.
- Holding client money or representing payment settlement as complete before provider verification.
- Training foundation models on private user content by default.
- Stating that a lawyer is “verified” solely because a self-declared identifier was supplied.

## Product principles

1. **Safety before fluency.** A useful abstention with an escalation path is better than confident invention.
2. **Source-bound legal information.** Every material AI proposition should map to a retrievable, versioned source; absence or conflict lowers confidence.
3. **Human agency.** Users can inspect facts, citations, and drafts before any external action.
4. **Jurisdiction and time are data.** State/UT, forum, language, publication date, effective interval, and source authority are stored and evaluated.
5. **Privacy by default.** Minimize collection, isolate sensitive content, redact telemetry, enforce purpose and retention, and avoid model training by default.
6. **Accessible and multilingual.** Plain-language content, keyboard and screen-reader support, text scaling, clear transliteration boundaries, and preserved legal names/citations.
7. **Reversible operations.** Version content, soft-delete where justified, support rollback, and audit high-impact changes.
8. **Provider neutrality.** Models, OCR, storage, notifications, payments, identity, and research sources sit behind tested adapters.

## Functional acceptance themes

- A user can ask a question and see language, jurisdiction, “as of” date, citations, confidence, disclaimer, and a recommended next action.
- A low-confidence or high-risk interaction does not masquerade as a complete answer and can create a consented handoff package.
- A generated draft distinguishes user facts, AI suggestions, unresolved placeholders, and lawyer-reviewed content.
- Access is deny-by-default and both role- and resource-scoped; changes appear in audit history.
- Deletion/erasure requests produce a traceable workflow that respects legal holds and explains exceptions without exposing internal security controls.

## Non-functional targets to ratify before build

These are proposed product SLO inputs, not current guarantees:

| Quality | Initial target |
|---|---|
| Availability | 99.9% monthly for core authenticated APIs, excluding published maintenance |
| API latency | p95 under 500 ms for non-AI reads; AI time-to-first-token p95 under 4 s under defined load |
| Recovery | RPO 15 minutes and RTO 2 hours for core transactional data |
| Accessibility | WCAG 2.2 AA design and test baseline |
| AI grounding | 100% of substantive legal assertions require citation coverage in evaluation; unsupported assertions fail release gates |
| Security | Critical/high production findings blocked or explicitly risk-accepted by accountable owners |

## Open decisions

- Launch jurisdictions, supported languages, legal topics, age eligibility, and whether representatives/guardians are supported.
- Whether complaint submission is draft-only or includes any authorized external provider.
- Lawyer-verification authority, refresh interval, disciplinary-status handling, and public badge wording.
- Payment commercial model, tax/invoicing responsibility, cancellation/refund policy, and marketplace obligations.
- Data residency and approved subprocessors per data class.

Each decision requires product, engineering, security/privacy, and Indian legal review before release.
