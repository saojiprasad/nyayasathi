# 07 — Security, privacy, and DPDP mapping

## Qualification

This is an engineering control map, not a legal opinion or certification of compliance. Indian privacy counsel and the accountable privacy owner must validate applicability, terminology, lawful grounds, notice/consent design, children’s-data rules, significant-data-fiduciary obligations if any, cross-border restrictions, breach reporting, grievance timelines, retention, and processor contracts against the Digital Personal Data Protection Act, 2023 and all rules, notifications, court decisions, and sectoral/professional obligations in force at launch.

## Security architecture

```mermaid
flowchart TB
  U[Untrusted internet / client] --> E[CDN + DDoS + WAF + bot/rate controls]
  E --> G[API gateway / BFF: TLS, auth, CSRF, schema limits]
  G --> P[Policy enforcement point]
  P --> S[Domain services in private network]
  S --> DB[(Private database)]
  S --> O[(Quarantine / protected object stores)]
  S --> Q[(Authenticated queue)]
  S --> AI[Isolated AI orchestrator]
  AI --> X[Outbound allowlist / provider gateway]
  X --> V[Approved providers]
  K[Secrets + KMS/HSM] -. short-lived identities / envelope keys .-> G
  K -.-> S
  K -.-> AI
  T[Central security telemetry] <-- redacted events --> E
  T <-- redacted events --> G
  T <-- redacted events --> S
  T <-- redacted events --> AI
  SOC[Security operations] --> T
```

### Trust zones

| Zone | Controls |
|---|---|
| Public edge | Managed DDoS/WAF, TLS, strict headers, request/body limits, abuse throttles, origin authentication |
| Client | CSP with nonces/hashes, no unsafe model HTML, dependency integrity, cookie sessions, CSRF, privacy-safe telemetry |
| Application | Default-deny network and identity, service authorization, schema validation, timeouts, quotas, egress policy |
| Restricted data | Private endpoints, encryption, object-prefix/database policy, field keys, query-bound ACLs, backup isolation |
| AI/provider | Data minimization, DLP/redaction by policy, prompt-injection isolation, model/tool allowlists, contractual review |
| Administrative | Separate console/identity, phishing-resistant MFA, device posture where appropriate, step-up, just-in-time grants, dual control |
| Security management | Central detections, immutable/tamper-evident audit, secret scanning, vulnerability/configuration management |

## Baseline control requirements

### Data protection

- TLS for all hops; managed certificate rotation; modern protocol/cipher baseline.
- Encryption at rest for databases, objects, indexes, queues, backups, and snapshots. Envelope encryption and separate key policies for restricted legal data.
- Key/secret rotation, access logging, separation of duties, tested recovery, and prohibition on secrets in code/config/logs.
- Quarantine uploads; verify size, checksum, MIME/magic bytes, archive depth, active content, and malware before protected storage.
- Short-lived signed object operations bound to actor/resource/action/content constraints. Never expose internal object paths.
- Redaction and tokenization for logs/analytics. Synthetic or de-identified test data; production copies require exceptional approval.

### Application and supply chain

- Server-side authorization on every object/function; parametrized queries; output encoding; strict parsers; SSRF-safe fetchers; no arbitrary URL retrieval.
- CSP, `frame-ancestors`, HSTS after readiness, referrer/permissions policy, secure cookie settings, anti-CSRF, and safe redirect allowlists.
- Locked dependency versions and hashes where ecosystem supports it, SBOM, provenance/signing, secret/dependency/SAST/IaC/container scans, protected branches and reviewed builds.
- Build once and promote immutable artifacts. CI uses short-lived federation, no broad static cloud keys. Production changes are traceable and reversible.
- Webhooks require provider-specific signature verification over raw bytes, timestamp tolerance, replay cache, event allowlist, idempotency, and asynchronous processing.

### Operations

- Least-privilege staff roles, separate daily/privileged identities, joiner-mover-leaver controls, quarterly-or-risk-based access recertification.
- Break glass is time-bound, reasoned, alerted, independently reviewed, and unavailable for self-approval.
- Backups are encrypted, access-isolated, restore-tested, malware/ransomware considered, and lifecycle-aligned with deletion policy.
- Detections cover identity attacks, anomalous exports/download grants, role/policy changes, KB/source changes, unsafe upload spikes, provider egress anomalies, webhook failures, cross-resource access attempts, and audit pipeline failure.

## Privacy-by-design lifecycle

```mermaid
flowchart LR
  INV[Data inventory + purpose] --> MIN[Minimize fields and access]
  MIN --> NOTICE[Versioned notice / consent where applicable]
  NOTICE --> USE[Purpose-bound processing]
  USE --> SHARE[Approved processor / explicit handoff]
  SHARE --> RET[Retention + legal-hold evaluation]
  RET --> DEL[Verified deletion / de-identification]
  USE --> RIGHTS[Access, correction, erasure, grievance workflow]
  RIGHTS --> RET
  INV --> DPIA[Risk/privacy assessment for high-risk changes]
  DPIA --> MIN
```

Maintain a living record of processing: data category, source, purpose, product surface, user category, system/store/index/cache, recipients/processors, access roles, location/transfer, security controls, retention trigger/period, deletion method, legal ground, notice version, owner, and risk assessment.

## DPDP-oriented engineering map

The legal characterization and exact statutory mapping must be finalized by counsel. The following converts common obligations/principles into testable product work.

| Area to validate | Product/engineering controls | Evidence | Owner / gate |
|---|---|---|---|
| Notice and transparency | Layered, itemized, accessible notices in supported languages; version and purpose displayed at collection; material-change flow | Notice registry, screenshots, consent records, comprehension testing | Privacy + legal approval before collection |
| Consent where relied on | Specific unbundled choices; affirmative action; withdrawal as easy as giving; downstream stop/propagation | Append-only consent events, purpose checks, withdrawal job results | Privacy product owner |
| Other permitted grounds | Policy code separate from consent; narrow eligibility; justification and expiry; no “consent” fabrication | Approved processing policy and decision audit | Counsel/privacy approval |
| Purpose limitation | Service-level purpose claims and authorization; no private-content training by default; handoff preview | Policy tests, access logs, processor configuration | Product/data owner |
| Data minimization | Field reviews, optionality, redaction, source-side filters, minimal notifications and telemetry | Schema/privacy reviews and data-flow scans | Engineering + privacy |
| Accuracy for consequential use | User fact-confirmation, provenance, correction/versioning, provider reconciliation, verification expiry | Correction records, source links, QA evidence | Domain owner |
| Security safeguards | Controls in this document, incident readiness, processor assurance, secure SDLC | Scan/pen-test results, access reviews, restore tests | Security owner |
| Breach response | Detect, triage, preserve evidence, assess affected data/people, counsel-led notification decision and tracked communications | Incident timeline, data map, decision log, notification evidence | Incident commander + counsel/privacy |
| Access/information request | Identity verification, scoped export, redaction of others/security data, secure delivery | Request workflow and delivery receipt | Privacy operations |
| Correction/completion | Editable profile, factual dispute flow, downstream propagation and version history | Change/propagation results | Domain + privacy |
| Erasure | Orchestrated delete across primary, object, index, cache, analytics/processors/backups policy; exceptions/holds reviewed | Deletion manifest and verification | Privacy + data owners |
| Grievance | Accessible intake, tracking, routing, response, appeal/escalation details | Ticket/audit history and response metrics | Grievance owner |
| Children / guardians | Age/eligibility design, guardian verification/authorization if supported, restrictions on tracking/targeting and risky processing | Eligibility tests, guardian records, feature policy | Counsel-approved precondition |
| Processor governance | Due diligence, purpose/security/deletion/breach terms, subprocessor and transfer review, configuration validation | Contract/control register, deletion attestations, tests | Procurement + security + privacy |
| Cross-border processing | Region/recipient inventory and policy gate against current restrictions/contract terms | Data-location map and egress evidence | Counsel/privacy + architecture |
| Significant fiduciary duties, if applicable | Applicability assessment; designated roles, audits/assessments and other configured controls | Formal determination and evidence plan | Executive + counsel/privacy |
| Accountability | Named owners, training, reviews, metrics, risk acceptance, independent assurance | Control register, ADRs, approvals, audit evidence | Executive sponsor |

## Purpose and sharing enforcement

- Each sensitive processing path declares a stable purpose code and minimum fields.
- The policy layer evaluates user state, notice/consent or other approved basis, resource relationship, recipient, and destination region/provider.
- Lawyer handoff, complaint-provider submission, and optional model improvement require separate flows; accepting terms for core service is not blanket permission.
- Processor calls include minimum necessary data and contractually/configurationally appropriate retention/training settings. Validate provider behavior with tests and assurance evidence.
- User withdrawal or erasure produces processor tasks, retries, reconciliation, and a completion/exception record.

## Rights-request architecture

1. Accept request without requiring the user to know internal system names.
2. Authenticate proportionately; never collect excessive identity documents when a logged-in step-up suffices.
3. Freeze automated deletion if a narrowly authorized hold applies; ordinary product teams cannot create holds.
4. Discover records through a maintained data map and subject-key registry, including indexes, objects, providers, and derived artifacts.
5. Review third-party rights, privilege/professional obligations, fraud/security constraints, and legal exceptions with authorized owners.
6. Export in understandable and machine-readable forms where appropriate; transmit via short-lived authenticated delivery.
7. Correct/erase at source, rebuild/delete derivatives, instruct processors, reconcile failures, and close with a minimized evidence record.

Timelines must be configuration backed by a counsel-maintained legal register. The code must not hard-code an assumed statutory period.

## AI-specific privacy

- Private user chats/documents are excluded from model training or generalized improvement unless a separate, valid, revocable program is approved and implemented.
- Retrieval is tenant/resource ACL-aware; embeddings and indexes inherit deletion, legal hold, residency, and retention behavior.
- Provider routing accounts for data class and location. Restricted flows can require private/dedicated models or deterministic processing.
- Prompt/response traces in observability are metadata-first; content access uses restricted case tools and justification.
- Evaluation datasets use synthetic/de-identified examples by default; any real case data needs documented necessity, authority, minimization, access, and expiry.

## Control validation

Security/privacy acceptance requires automated authorization/tenant-isolation tests, DLP/log scans, consent-purpose tests, rights-request drills, processor deletion tests, key rotation, backup restores and erasure behavior, threat-model updates, penetration testing, accessibility/comprehension review, and an incident tabletop. Evidence expires and must be refreshed; passing a test once is not continuing compliance.

## Launch blockers

- Missing approved data inventory, notices, purpose/basis register, retention schedule, rights/grievance workflow, or processor contracts.
- Unresolved critical/high security findings or untested cross-tenant/resource isolation.
- Model/provider settings permit unexpected retention/training or region transfer.
- No way to withdraw consent, erase derivatives, withdraw a KB source, revoke sessions/keys, or reconcile payments/webhooks.
- Lawyer verification or AI wording overstates endorsement, advice, representation, legal currency, or guaranteed compliance.
