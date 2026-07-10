# 06 — UX architecture and wireframes

## Cross-product shell

All experiences provide language selection, accessible navigation, notification center, help, privacy controls, session/security settings, and a clearly visible legal-information notice on AI/draft surfaces. Restricted values are never placed in URLs, browser analytics, page titles, push previews, or default email/SMS bodies.

Responsive priority: mobile-first citizen flows; desktop-optimized lawyer/admin work queues; full keyboard operation; visible focus; semantic headings/landmarks; 200% zoom/reflow; screen-reader status announcements; reduced motion; non-color-only status; and plain-language errors linked to fields. Target WCAG 2.2 AA must be verified, not merely declared.

## Information architecture

```mermaid
flowchart TD
  HOME[Public landing] --> ASK[Ask legal information]
  HOME --> LEARN[Learn]
  HOME --> FIND[Find a lawyer]
  HOME --> LOGIN[Sign in / register]
  LOGIN --> CPORTAL[Citizen workspace]
  LOGIN --> LPORTAL[Lawyer workspace]
  LOGIN --> APORTAL[Operations consoles]
  CPORTAL --> CHATS[Chats]
  CPORTAL --> DOCS[Documents and drafts]
  CPORTAL --> COMPLAINTS[Complaints]
  CPORTAL --> CASES[Cases]
  CPORTAL --> APPTS[Appointments and payments]
  CPORTAL --> PRIVACY[Consent, privacy requests, sessions]
  LPORTAL --> LINBOX[Enquiries and appointments]
  LPORTAL --> LCASES[Authorized matters]
  LPORTAL --> LPROFILE[Profile, verification, availability]
  APORTAL --> VERIFY[Verification queue]
  APORTAL --> MOD[Moderation queue]
  APORTAL --> KB[Knowledge review/publish]
  APORTAL --> SAFETY[AI safety review]
  APORTAL --> RIGHTS[Privacy requests]
  APORTAL --> AUDIT[Audit and access reviews]
```

## Citizen dashboard wireframe

```text
┌──────────────────────────────────────────────────────────────┐
│ Legal Assist   [Language ▾]       [Notifications] [Profile] │
├──────────────────────────────────────────────────────────────┤
│ General legal information — not a substitute for an advocate│
│                                                              │
│ What would you like help with?                               │
│ [ Ask a question…                                      ][→] │
│ Jurisdiction: [India / State or UT ▾]  Language: [Hindi ▾]  │
├──────────────────────────────┬───────────────────────────────┤
│ Continue                     │ Next actions                  │
│ • Chat: tenancy question     │ [Upload a document]           │
│ • Complaint draft           │ [Create a reviewable draft]   │
│ • Case workspace            │ [Find a lawyer]               │
├──────────────────────────────┴───────────────────────────────┤
│ Appointments | Documents | Learn | Privacy & security        │
└──────────────────────────────────────────────────────────────┘
```

Empty states explain what the feature can and cannot do. Cards show meaningful status (`Draft—not submitted`, `Analysis needs review`, `Appointment requested`) rather than ambiguous progress.

## Citizen chat and escalation wireframe

```text
┌──────────────────────────────────────────────────────────────┐
│ ← Chats   Employment question                 [More ▾]      │
│ India • Karnataka • English   Sources reviewed: 20 Jun 2026 │
├──────────────────────────────────────────────────────────────┤
│ You: [message]                                               │
│                                                              │
│ Assistant: [plain-language summary]                          │
│ Key points                                                   │
│ 1. [claim] [1]                                               │
│ 2. [claim] [2]                                               │
│                                                              │
│ Assumptions / missing facts                                  │
│ • [question affecting the answer]                            │
│                                                              │
│ Confidence: Medium — jurisdiction detail is missing [Why?]  │
│ [View sources] [Correct a fact] [Ask follow-up]              │
│ [Talk to a lawyer]                                           │
│                                                              │
│ ℹ General information, not legal advice. No representation. │
├──────────────────────────────────────────────────────────────┤
│ [Type a follow-up…]                              [Send]      │
└──────────────────────────────────────────────────────────────┘
```

Low confidence replaces the normal answer with a concise limitation, known safe information, missing facts, and escalation. Urgent risk shows a non-dismissable callout with only verified destinations and makes clear the platform is not an emergency service.

## Document analysis and draft flow

```text
Upload → Quarantine/scan → Extract → Review facts → Analysis → Draft → Review/export
```

1. Before upload: purpose, supported formats/size, privacy warning, retention link, and option to redact irrelevant data.
2. During scan: progress and ability to leave; never label as analyzed before scan completes.
3. Fact review: side-by-side page citation; fields show `extracted`, `user confirmed`, or `missing`.
4. Analysis: issues are grouped as observations, questions, and possible next steps; no certainty styling.
5. Draft: unresolved placeholders are prominent and block clean export; AI suggestions are visually distinct.
6. Export: choose version/format, show watermark/review status, disclaimer, included attachments, and audit notice.

```text
┌──────────────────────────────┬───────────────────────────────┐
│ Source page                  │ Extracted facts               │
│ [PDF page image/text]        │ Name [________]  ✓ Confirmed │
│ highlighted span #A12       │ Date [________]  ? Check     │
│                              │ Amount [_______]  Missing    │
├──────────────────────────────┴───────────────────────────────┤
│ [Save draft] [Continue to analysis]                          │
└──────────────────────────────────────────────────────────────┘
```

## Complaint flow

```text
Choose topic → Describe event → Identify respondent → Add evidence
→ Review requested resolution → Generate draft → User review
→ Download OR explicit connected-provider consent/preview → Receipt/status
```

The status page distinguishes internal draft state from external status. Use `Not submitted`, `Ready for your review`, `Sent to configured provider`, `Delivery acknowledged`, and `External status unknown`. Never claim agency acceptance from a network request alone.

## Lawyer discovery/booking flow

Filters include language, topic, jurisdiction, consultation mode, availability, fee information, accessibility, and verification state. Ranking labels explain sponsored/promoted placement if ever enabled; success-rate promises and opaque outcome ranking are prohibited.

Profile shows verification scope and last check, not a blanket endorsement. Booking presents fee/tax/cancellation terms, selected slot/timezone, agenda privacy, document-sharing checklist, and representation disclaimer. Payment completion is based on verified server-side provider state.

## Lawyer workspace wireframe

```text
┌──────────────────────────────────────────────────────────────┐
│ Lawyer workspace   Verification: Active until [date]  [Me] │
├──────────────┬───────────────────────────────────────────────┤
│ Dashboard    │ Today                                         │
│ Enquiries    │ 10:00 Consultation — [minimal client label]   │
│ Appointments │ [Open appointment] [Join when available]      │
│ Matters      │                                               │
│ Documents    │ New enquiries                                 │
│ Availability │ • Topic / jurisdiction / language / conflicts │
│ Profile      │   [Decline] [Request conflicts-safe details]  │
│ Billing      │                                               │
├──────────────┴───────────────────────────────────────────────┤
│ No representation is formed until your defined acceptance   │
│ and conflict/onboarding process is complete.                 │
└──────────────────────────────────────────────────────────────┘
```

Lawyer matter view lists only explicitly shared chats/documents. AI summaries are labeled and link to source facts. Conflict checks happen before broad disclosure. Acceptance/decline and scope/fee engagement remain a lawyer-controlled, auditable flow external to mere booking.

## Admin/reviewer workspace wireframe

```text
┌──────────────────────────────────────────────────────────────┐
│ Operations   [Queue ▾] [Scope ▾]     [Alerts] [Privileged ID]│
├──────────────┬───────────────────────────────────────────────┤
│ Verification │ Queue: Lawyer verification                    │
│ Moderation   │ SLA risk 12 | New 38 | Assigned to me 7       │
│ KB review    │                                               │
│ AI safety    │ Applicant [masked]  Authority check [state]   │
│ Privacy      │ Evidence [open with reason + step-up]          │
│ Audit        │ Decision: [Approve ▾] Reason [required____]    │
│ Access       │ [Request second approver]                      │
├──────────────┴───────────────────────────────────────────────┤
│ Access is audited. Sensitive fields are hidden until needed. │
└──────────────────────────────────────────────────────────────┘
```

Admin consoles are capability-specific. Queues default to metadata and masking. Opening restricted evidence requires purpose, assigned work, and sometimes step-up/dual approval. High-impact action dialogs show target, effect, duration, evidence, policy version, appeal/rollback, and second-approver requirement.

## Knowledge publishing flow

```mermaid
flowchart LR
  D[Draft source metadata] --> I[Acquire + checksum]
  I --> P[Parse/chunk preview]
  P --> R[Legal/editorial review]
  R -->|changes| D
  R -->|approve| A[Independent publish approval]
  A --> X[Index canary + retrieval checks]
  X -->|pass| PUB[Publish effective version]
  X -->|fail| R
  PUB --> MON[Expiry/change monitoring]
  MON --> W[Supersede/withdraw + invalidate]
```

Review UI compares versions, source authority, jurisdiction, effective interval, citations/chunks, translation, impacted golden tests, and rollback version.

## Privacy request flow

`Request → explain scope/identity check → acknowledge → gather system map → review exceptions/holds → preview/secure delivery or erase → processor propagation → completion record → appeal/grievance route`.

The user sees status and plain-language reasons. Staff see deadlines driven by configurable policy rather than hard-coded assumptions. Export links are single-use/short-lived and require step-up.

## Notification design

- In-app is the canonical detailed channel. Email/SMS/push contain a neutral summary and deep link after authentication.
- Security, appointment, payment, privacy, lawyer-verification, complaint, and moderation events use separate user preference/mandatory-service rules.
- Never include case allegations, document text, chat excerpts, lawyer-handoff details, or AI conclusions in lock-screen previews by default.
- Retries and provider delivery state are visible; delivery does not prove a person read the message.

## Key error and safety states

| State | UX response |
|---|---|
| Offline/timeout | Preserve local non-sensitive form state where safe; show retry without duplicate mutation |
| Duplicate request | Return original result and explain no duplicate was created |
| Upload unsafe | Block access, explain allowed next step without exposing malware internals |
| AI unavailable | Honest unavailability and deterministic source search where safe |
| Source conflict/stale | Qualification/abstention and review route |
| Unauthorized | Generic denial; do not reveal target existence |
| Payment pending | Do not show appointment paid/confirmed until webhook/reconciliation verifies |
| Privacy/legal hold exception | Plain-language bounded explanation and grievance route, reviewed by privacy/legal owner |

## UX validation

Test with users across literacy levels, languages/scripts, assistive technologies, low bandwidth, older devices, shared-device/privacy contexts, and high-stress flows. Include comprehension tests for disclaimer, confidence, citation, lawyer verification, representation status, payment state, draft/submission state, consent, and deletion exceptions.
