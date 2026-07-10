# 04 — Authentication, RBAC, and consent

## Identity principles

- Use an OIDC/OAuth 2.1-capable identity component or service; exact product remains an architecture decision.
- Prefer passkeys/WebAuthn and verified email/phone recovery; password support, if offered, uses a modern memory-hard password hash and breached-password screening.
- Short-lived access tokens are audience-bound. Browser sessions use `Secure`, `HttpOnly`, `SameSite` cookies and CSRF protection rather than browser-stored bearer tokens.
- Refresh tokens rotate on every use; token-family reuse revokes the family and triggers a security notification.
- MFA is required for lawyers before seeing enquiries/documents and for all privileged staff. Step-up is required for exports, role changes, verification decisions, KB publication, privacy/legal-hold actions, and break-glass access.
- Account enumeration is prevented in login/recovery responses. Rate limits consider account, IP/network, device, and abuse signals without permanently excluding shared networks.

## Registration and sign-in flow

```mermaid
sequenceDiagram
  actor U as User
  participant W as Web client
  participant E as Edge/BFF
  participant I as Identity service
  participant P as Policy/consent service
  participant N as Notification adapter

  U->>W: Register identifier and eligibility fields
  W->>E: POST /auth/register + CSRF/request ID
  E->>I: Normalize, rate-check, create pending account
  I->>N: Send single-use verification challenge
  N-->>U: Verification link/code
  U->>W: Complete verification
  W->>E: POST /auth/verify
  E->>I: Verify challenge, rotate session
  I->>P: Fetch current required notices
  P-->>W: Versioned notice + granular choices
  U->>W: Accept required terms / choose optional purposes
  W->>E: POST /users/me/consents
  E->>P: Append consent evidence
  P-->>W: Active account and safe return target
```

Registration must not bundle optional analytics, marketing, model improvement, or cross-purpose sharing into service-required consent. Age and guardian requirements are a launch-policy decision requiring counsel review.

## Session and step-up flow

```mermaid
sequenceDiagram
  actor U as Authenticated user
  participant C as Client
  participant B as BFF
  participant I as Identity
  participant D as Domain service
  participant A as Audit

  U->>C: Request high-impact action
  C->>B: Action with session + CSRF token
  B->>I: Validate session, device/risk, auth time
  alt Recent assurance sufficient
    I-->>B: AAL/claims accepted
  else Step-up required
    I-->>C: Problem: step_up_required + challenge ID
    U->>C: Complete passkey/MFA
    C->>I: Signed challenge response
    I-->>C: Rotated session with bounded step-up claim
    C->>B: Retry action with idempotency key
  end
  B->>D: Authorize action and resource scope
  D->>A: Append outcome + justification metadata
  D-->>C: Result
```

## Authorization model

Use RBAC for broad capability plus ABAC/ReBAC for scope. A request is allowed only if all conditions pass:

`authenticated ∧ account_active ∧ capability_allowed ∧ resource_relationship ∧ purpose_allowed ∧ assurance_sufficient ∧ contextual_policy ∧ no_explicit_deny`.

Attributes include actor role and grant scope, case participation, ownership, organization, lawyer verification status, consent/purpose, data classification, jurisdiction, authentication age, device risk, legal hold/privacy workflow role, and resource state. Explicit deny wins. List endpoints apply identical predicates in SQL/search, not post-filtering.

## Baseline permission matrix

`Own` always means resource ownership/participation validated server-side.

| Capability | Citizen | Verified lawyer | Reviewer | Support | Privacy officer | Admin |
|---|---:|---:|---:|---:|---:|---:|
| Manage own profile/consent/sessions | Own | Own | Own | Own | Own | Own |
| Use chat/upload/generate drafts | Own | Own/authorized case | No | No | No | No |
| Manage complaints/cases | Own | Assigned/authorized | No | Metadata only if ticketed | Rights-workflow scope | Policy-scoped |
| View restricted document body | Own | Explicit case grant | KB source only | No by default | Only if required/approved | No by default |
| Manage lawyer public profile | No | Own | Verification evidence only | No | No | Override only with dual control |
| Decide lawyer verification | No | No | Assigned queue | No | No | Policy-scoped |
| Book/manage appointment | Own | Assigned | No | Metadata/support action | No | Policy-scoped |
| Resolve moderation report | Report/appeal | Report/appeal | If separately granted | Assigned limited actions | No | Policy-scoped |
| Publish KB version | No | Suggest only | Review/approve per separation | No | No | Emergency withdraw; publication separation |
| Handle privacy request/legal hold | Submit own | Submit own | No | Intake only | Assigned workflow | No unilateral override |
| Search/export audit events | Own security history subset | Own subset | Own actions | Own actions | Purpose-scoped | Purpose-scoped, step-up |
| Grant roles / break glass | No | No | No | No | No | Dual control, bounded expiry |

Roles do not imply universal data access. `admin` is decomposed into explicit capabilities, and production operators use separate privileged identities.

## Resource policies

- **Chat:** only owner and a human recipient explicitly selected for a handoff; internal safety review sees a minimized/redacted packet unless expanded access is approved and audited.
- **Case:** participants have enumerated permissions (`view_metadata`, `view_documents`, `comment`, `manage_tasks`, `invite`, `export`), not one all-or-nothing membership flag.
- **Complaint:** owner controls drafts; any external submission requires explicit consent for the destination and payload.
- **Lawyer:** public profile is readable; evidence and internal decision data are restricted to assigned verifiers.
- **Appointment:** citizen, assigned lawyer, and narrowly scoped support can view metadata; agenda and documents use case/document ACLs.
- **AI retrieval:** the query principal and purpose are passed into retrieval. Index-side ACL filtering is mandatory.
- **Audit/privacy:** operators cannot approve their own access grants, erasure exceptions, or legal holds.

## Consent lifecycle

1. Resolve required notices by user type, locale, purpose, and policy version.
2. Present concise notice with linked full text and separate optional choices.
3. Append evidence: user, purpose, notice version, decision, timestamp, channel, and integrity hash.
4. Enforce current purpose before processing; a stored record alone is not a blanket authorization.
5. Withdrawal takes effect prospectively, stops dependent processing/jobs, updates downstream processors, and records outcome.
6. Retain only minimum proof or approved exception evidence; do not retain withdrawn data merely to prove consent.

Potential purpose codes: `core_service`, `lawyer_handoff`, `complaint_submission`, `payment_processing`, `service_notifications`, `optional_product_analytics`, `optional_marketing`, and `optional_model_improvement`. The final set and lawful basis model require privacy/legal approval.

## Recovery, suspension, and offboarding

- Recovery codes are one-time, hashed, and regenerated after use. Support cannot read/reset an MFA secret directly.
- Email/phone change requires recent step-up and confirmation on old and new channels where feasible; risk holds prevent immediate sensitive export.
- Suspension revokes sessions and high-risk tokens but preserves appeal and privacy access as policy permits.
- Staff offboarding revokes identity, sessions, API credentials, queues, and physical/provider access promptly; recertification runs at a defined interval.
- Lawyer verification expiry/revocation removes the verified badge and prevents new restricted workflows without deleting user-owned data.

## Service identities and secrets

Workloads use short-lived workload identities. Human and service identities are never shared. Each service receives only the database, queue, object-prefix, and provider operations it needs. Secrets live in an approved secret manager, rotate, and never appear in source, client bundles, logs, analytics, or support exports.

## Audit requirements

Record login/recovery outcomes, MFA changes, session/token revocation, consent changes, role/scope grants, resource-sharing changes, failed authorization, exports/download grants, lawyer verification, moderation, KB publish/withdraw, privacy/legal-hold actions, break-glass access, and provider credential changes. Logs capture metadata and digests, not passwords, tokens, MFA values, full prompts, or document content.

## Abuse controls

Use progressive throttling, challenge escalation, credential-stuffing detection, refresh reuse detection, impossible-travel/device anomalies as review signals, upload quotas, enumeration-safe search, and case/appointment spam controls. Automated risk signals may require step-up or human review; they must not silently make high-impact legal or marketplace eligibility decisions.
