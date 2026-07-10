# 08 — Threat model, incident response, retention, and continuity

## Threat-model method and scope

Apply data-flow/STRIDE-style analysis at design and before each material change, plus abuse-case analysis for legal/AI/marketplace harms. Scope includes clients, identity, APIs, internal services, databases/objects/indexes/backups, AI models/retrieval/tools, admin consoles, CI/CD, staff endpoints, and every external adapter.

### Assets and adversaries

Critical assets: user identity/contact, case facts/chats/documents, generated drafts, lawyer evidence, payments metadata, source corpus and publish state, authorization/consent, model/tool policy, audit evidence, keys/tokens, availability, and platform trust.

Plausible adversaries include credential stuffers, abusive users, fraudsters/impersonators, opposing parties seeking another user’s data, malicious uploaded/source content, prompt injectors, compromised providers/dependencies, malicious or careless insiders, extortion/ransomware actors, and automated scrapers/spammers.

## Prioritized threat register

Likelihood/impact are initial qualitative labels and require environment-specific review.

| ID | Threat / failure | L | I | Key controls | Detection / response |
|---|---|---:|---:|---|---|
| T01 | Account takeover via credential stuffing/recovery | H | H | Passkeys/MFA, breached-password check, rotating refresh family, enumeration-safe recovery, throttles | Login/reuse/device alerts; revoke sessions and secure recovery |
| T02 | IDOR/cross-case/cross-tenant access | M | Critical | Server and query-layer ABAC/ReBAC, opaque IDs, negative matrix tests, index ACLs | Denied-access anomalies; containment and access-log investigation |
| T03 | Restricted data leaks to logs/analytics/support | M | Critical | Classification, structured allowlist logging, DLP tests, masking, restricted trace tools | Log DLP scans and access alerts; purge/rotate/investigate |
| T04 | Malicious upload/active document content | H | H | Quarantine, MIME/magic/archive limits, malware/CDR policy, safe renderers, sandboxed workers | Scanner signals; isolate object/worker and hunt related hashes |
| T05 | Stored/reflected XSS from model/user/source output | M | H | Structured rendering, escaping/sanitization, CSP, URL allowlist, no model HTML | CSP reports/client monitoring; withdraw affected content/build |
| T06 | Prompt injection exfiltrates secrets or other users’ data | H | Critical | Trust separation, ACL retrieval, no secrets in prompts, egress/tool allowlist, canary/adversarial tests | Tool/egress anomalies, honey tokens; disable route/provider/tool |
| T07 | Hallucinated/obsolete legal assertion causes harm | H | Critical | Approved effective sources, citation verifier, confidence gates, abstention, legal review, no guarantees | Safety metrics/feedback/source withdrawal; notify/review impacted outputs per policy |
| T08 | Corpus poisoning or unauthorized KB publish | M | Critical | Source provenance/checksum, separation of duties, signed/immutable versions, canary tests, rollback | Publish/change alerts; emergency withdraw and index invalidation |
| T09 | Lawyer impersonation/stale verification | M | H | Evidence/provider checks, reviewer separation, expiry/recheck, badge scope wording | Verification anomaly/revocation input; suspend badge/workflows |
| T10 | Appointment/payment fraud or webhook spoof/replay | H | H | Provider-hosted payment, raw-body signature/timestamp, dedupe, state machine, reconciliation | Signature/replay/state mismatch alerts; freeze and reconcile |
| T11 | SSRF through URL/source/import features | M | Critical | No arbitrary fetch, URL parser, DNS/IP checks, egress proxy/allowlist, redirect/size limits | Egress/DNS alerts; block connector/credential and investigate |
| T12 | CSRF/session theft/token leakage | M | H | HttpOnly SameSite cookies, anti-CSRF, CSP, short tokens, rotation, safe URLs/referrers | Token reuse/session anomalies; revoke family/keys |
| T13 | Insider bulk access/export or break-glass misuse | M | Critical | JIT least privilege, purpose/assignment checks, step-up, dual control, immutable audit, export limits | Bulk/query/export alerts; revoke access and preserve evidence |
| T14 | Denial of service/model cost exhaustion | H | H | Layered quotas, concurrency/budget limits, caching, job queues, circuit breakers, graceful degradation | SLO/cost/queue alerts; rate/feature/provider controls |
| T15 | Dependency/build/CI compromise | M | Critical | Protected build, short-lived CI identity, pin/SBOM/signing/scanning, artifact promotion | Provenance/behavior drift alerts; halt deploy, revoke and rebuild trusted |
| T16 | Backup/snapshot/provider residue defeats erasure | M | H | Data map, lifecycle, deletion manifests, crypto-erasure design, processor obligations, restore controls | Erasure reconciliation/drills; remediate store/provider |
| T17 | Ransomware/region or provider outage | M | Critical | Network/identity isolation, immutable backups, multi-AZ, tested restore, provider fallback | Availability/security alerts; activate continuity plan |
| T18 | Notification leaks sensitive legal context | M | H | Neutral templates, authenticated deep links, preference/channel policy, preview suppression | Template tests/complaints; disable template/provider and assess exposure |
| T19 | Abuse: fabricated evidence, harassment, illegal evasion | M | H | Clear policy, safe refusals, evidence provenance, moderation/appeal, no autonomous reporting | Abuse signals/reports; proportionate restriction/review |
| T20 | Translation/OCR alters legally material fact | H | H | Original preservation, span provenance/confidence, user review, no silent fill, language golden sets | Low-confidence and dispute signals; block downstream draft/route review |

Every threat has a named risk owner, implementation ticket, validation test, residual-risk statement, review date, and accepted/mitigated/avoided/transferred status. Product deadlines do not silently accept security or legal risk.

## Incident severity and command

| Severity | Example | Response posture |
|---|---|---|
| SEV-1 | Confirmed/suspected large restricted-data breach, active key compromise, cross-tenant access, unsafe AI behavior with immediate widespread harm, complete critical outage | Immediate paging and incident command; containment and executive/legal/privacy engagement |
| SEV-2 | Limited sensitive exposure, major auth/payment/AI-control degradation, regional failure with workaround | Urgent incident team, scoped containment, frequent updates |
| SEV-3 | Contained low-volume control failure or significant service degradation | Team response within on-call objectives; tracked remediation |
| SEV-4 | Minor defect/no material user or security impact | Normal queue with ownership |

Severity examples are guides; responders may escalate. Notification deadlines and recipients are decided from the current legal/contractual register, not this document.

## Incident workflow

```mermaid
flowchart LR
  DET[Detect / report] --> TRI[Triage, severity, incident commander]
  TRI --> CON[Contain safely]
  CON --> EVI[Preserve scoped evidence + timeline]
  EVI --> ASS[Assess systems, people, data, harm, obligations]
  ASS --> ERAD[Eradicate / patch / rotate / withdraw]
  ERAD --> REC[Restore and verify]
  ASS --> COM[Counsel/privacy-led notification decision]
  COM --> REC
  REC --> PIR[Blameless review + corrective actions]
  PIR --> VER[Verify controls and close]
```

### Required runbook actions

- Establish incident ID, commander, technical lead, communications lead, security, privacy/legal, product, and scribe; use an out-of-band channel if identity/chat is implicated.
- Preserve timestamps, request/event IDs, relevant immutable logs, hashes, configurations, source/model/policy versions, and provider evidence with controlled access and chain-of-custody notes.
- Containment options: revoke sessions/keys, block egress/provider, disable route/tool/template, withdraw knowledge version, quarantine uploads, restrict exports, fail closed, or enter read-only/degraded mode.
- Determine data classes, records/people, jurisdictions, processors, duration, acquisition/access likelihood, safety impact, and ongoing risk. Avoid speculation in user communications.
- Restore from trusted artifacts/data, rotate compromised trust, reconcile asynchronous/provider state, run focused security and AI golden tests, and monitor recurrence.
- Counsel/privacy determines regulator/data-principal/contractual/law-enforcement communications. Record rationale, approver, content, timing, and delivery.
- Post-incident review assigns durable corrective actions and validation; do not close only because service recovered.

## Retention policy model

No numeric period in this blueprint is legally authoritative. A counsel-approved retention register must configure periods by record class, purpose, trigger, jurisdiction/contract, legal hold, user expectation, and storage/derivative. “Keep forever” is prohibited; “delete immediately” must account for integrity, disputes, security, financial, professional, and backup constraints.

| Record class | Default trigger | Deletion/transition behavior |
|---|---|---|
| Pending registration/challenges | Creation/expiry | Delete challenge and unneeded identifier; retain bounded abuse proof only if approved |
| Sessions/tokens/security events | Expiry/revocation/event time | Delete tokens; retain minimized security evidence per security schedule |
| Consent/notice evidence | Supersession/withdrawal/account end | Retain minimum proof/decision history as approved; never retain withdrawn-purpose content by default |
| Chats/AI runs/citations | User deletion/account end or configured inactivity | Delete content/embeddings/caches/provider residue; retain de-identified control metrics only if valid |
| Uploaded/generated documents | User deletion/case close/account end | Revoke links, delete versions/derivatives/indexes/objects subject to hold and approved obligations |
| Complaints/cases | Closure/account end | Apply matter-specific schedule and holds; separate financial/audit subsets |
| Lawyer verification evidence | Decision expiry/profile end | Remove evidence per approved dispute/fraud/professional schedule; public badge updates immediately |
| Appointments/payments | Completion/cancellation | Separate agenda/docs from required transaction/tax/dispute records; no card secrets stored |
| Notifications | Delivery/read/time | Delete message payload/provider residue early; retain minimal delivery evidence if needed |
| Knowledge versions | Supersession/withdrawal | Stop retrieval immediately; retain source/version provenance per content/audit schedule |
| Moderation/audit | Action/event time | Minimize content; retain integrity evidence for approved accountability/security period |
| Backups | Backup creation | Bounded immutable lifecycle; erased data unavailable to normal access and re-erased on restore |

### Deletion orchestration

1. Resolve user/resource keys, legal holds, approved exceptions, and shared-resource rights.
2. Immediately revoke access, shares, sessions as applicable, signed URLs, queued processing, and search visibility.
3. Delete primary rows/content or cryptographic keys according to physical design; delete objects, OCR, thumbnails, embeddings, caches, analytics, evaluation copies, and support exports.
4. Send authenticated processor deletion tasks and reconcile acknowledgements/retries.
5. Mark backup deletion horizon; restore procedures replay deletion tombstones before service use.
6. Verify absence through store-specific checks and create a minimized deletion manifest with errors/exceptions and approver—without copying erased data.

Legal holds are narrow, authorized, expiring/reviewed, non-public, and audited. They block deletion only for in-scope items and never justify ordinary product access.

## Business continuity and disaster recovery

Proposed objectives requiring business approval: core transactional RPO 15 minutes and RTO 2 hours; noncritical analytics/indexes may rebuild more slowly. Legal safety correctness can require failing closed even when availability targets are missed.

- Multi-availability-zone transactional services; infrastructure and configuration reproducible from reviewed code.
- Encrypted, isolated, immutable backup copies with restore credentials separated from primary administration.
- Regular point-in-time database restore, object restore, key recovery, queue reconciliation, search-index rebuild, and full regional/provider failover exercises.
- Provider abstraction for models, OCR, messaging, and payments; fallback is enabled only after equivalent privacy/security/safety tests. Some features intentionally become unavailable rather than use an unapproved provider.
- Degraded modes: read-only account/case access, AI disabled with source browsing, queued notifications, appointment state warning, payment creation paused, admin emergency source withdrawal.
- Maintain offline contact tree, architecture/data maps, clean-room access, vendor escalation, public status process, and user support scripts.

## Exercises and evidence

At least on the risk-approved cadence, conduct table-tops for cross-tenant leak, model/provider data exposure, poisoned knowledge source, compromised admin, ransomware/restore, payment-webhook failure, and rights-request/backup conflict. Track detection and containment time, decision quality, evidence completeness, communications, restore verification, and corrective-action closure.
