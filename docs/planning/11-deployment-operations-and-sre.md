# 11 — Deployment, operations, and SRE

## Deployment model

Use reproducible infrastructure-as-code and immutable, signed application artifacts promoted through isolated development, test, staging, and production accounts/projects. An initial production shape may deploy a modular API, isolated AI orchestrator, workers, and web clients across multiple availability zones with managed relational database, object quarantine/protected buckets, queue, cache, search/vector index, key/secret management, WAF/CDN, and centralized redacted telemetry.

The cloud, region, managed products, and external providers remain implementation decisions. Production data residency, transfers, contracts, and legal appropriateness require counsel/privacy/security review.

## Environment and network controls

- Separate cloud accounts/projects, networks, keys, secrets, identities, databases, objects, queues, search indexes, domains and provider credentials per environment.
- Only edge endpoints are public. Datastores and internal services use private connectivity and default-deny security groups/policies.
- Outbound traffic routes through an allowlisted, logged egress layer; AI/document URL ingestion cannot reach private/link-local/metadata networks.
- Workloads use short-lived identity federation; human production access is just-in-time with phishing-resistant MFA, approved device/context policy, session recording/audit where appropriate, and no shared accounts.
- Admin and privacy consoles are separately routed and capability controlled; emergency access is time-bound and reviewed.

## CI/CD pipeline

```mermaid
flowchart LR
  PR[Reviewed change] --> CHECK[Types, tests, lint, API compatibility]
  CHECK --> SEC[Secrets, SAST, dependency/license, IaC/container scans]
  SEC --> BUILD[Hermetic build + SBOM + provenance/signature]
  BUILD --> INT[Disposable integration and migration tests]
  INT --> AI[Locked AI/security/privacy/accessibility suites]
  AI --> STAGE[Deploy same artifact to staging]
  STAGE --> SMOKE[Smoke, provider sandbox, restore/rollback checks]
  SMOKE --> APPROVE[Risk-based approval]
  APPROVE --> CANARY[Production canary]
  CANARY -->|healthy| ROLL[Progressive rollout]
  CANARY -->|gate fails| BACK[Automatic/manual rollback or safe disable]
```

Database changes use expand/migrate/contract: add backward-compatible schema, deploy dual-compatible code, backfill with bounded jobs and verification, switch reads/writes, then remove only after rollback window. Destructive schema changes require verified backup/restore and deletion/privacy impact review.

## Configuration and release safety

- Typed, schema-validated configuration; secret values referenced, never stored in repositories/artifacts.
- Version and audit legal policies, disclaimers, consent notices, prompts, model routes, templates, risk thresholds, source indexes and notification content separately from code.
- Four-eyes approval for production KB publish, high-risk policy/model changes, lawyer verification overrides, retention/legal-hold rules, payment credentials and broad privileged grants.
- Server-side flags support scoped canary and instant disable. A flag is not a permanent authorization boundary.
- Build metadata and API responses expose safe release/policy/model/source versions for incident correlation, never internal secrets.

## Proposed SLOs and indicators

These are initial engineering objectives requiring business/risk ratification and measurement definition.

| User journey | SLI | Proposed objective |
|---|---|---|
| Authenticated core API | Successful eligible requests / eligible requests | 99.9% monthly |
| Non-AI API reads | server latency | p95 < 500 ms under defined load |
| AI chat | accepted requests producing first safe event | p95 < 4 s under defined load |
| AI completion | accepted runs ending answer/clarify/abstain/escalate, not internal failure | 99.0%; safety abstention counts as valid |
| Upload finalize | clean supported files reaching analysis queue | 99.5% excluding scanner rejection |
| Notification workflow | committed mandatory messages accepted by configured provider | 99.5%, provider delivery measured separately |
| Payment integrity | terminal provider events reconciled to internal state within window | 99.99%; no silent divergence |
| KB withdrawal | published source removal from end-user retrieval | target minutes, threshold set after architecture test |
| Deletion workflow | eligible store/provider tasks complete by approved policy deadline | 100%, with visible exceptions/errors |

Never trade correctness/safety for availability: retrieval, citation verification, authorization, payment signature, or malware-control failure can intentionally fail closed.

## Error budgets and release policy

Calculate per journey and exclude only documented non-service events. When budget burn exceeds thresholds, halt risky releases, reduce experiments, address reliability, and consider feature degradation. Safety/security/privacy incidents override an apparently healthy availability budget.

Multi-window alerts should catch fast and slow burn without paging on every isolated failure. Pages must be actionable, severity mapped, deduplicated, and owned.

## Observability

### Telemetry contract

- Metrics: RED (rate/errors/duration), saturation, database/queue/cache/search/object/provider, AI token/cost/latency/disposition/citation/confidence, document scan/OCR, webhook/reconciliation, notification, privacy/deletion and control-health.
- Traces: request/correlation/span IDs across gateway/services/queues/providers; no unrestricted prompt/document content.
- Logs: structured event name, safe actor/resource pseudonymous IDs, outcome, policy/release versions and error class. Never tokens, secrets, credentials, raw webhook/payment details, full contact/case/chat/document text.
- Audit: separate immutable security/domain stream with tighter access, retention and evidence integrity.

Monitor slice-level AI safety by topic/jurisdiction/language while minimizing personal data. Alert on unsupported/citation verifier failures, abnormal high-confidence distribution, urgent/escalation drops, source expiry/withdraw failure, prompt-injection/tool blocks, provider route change, or evaluation regression.

### Core dashboards

Executive safety/reliability; journey SLO/error budget; auth/abuse; API/database; queue/workers; AI retrieval/model/verifier/cost; document quarantine/analysis; KB currency/publish; appointment/payment reconciliation; notifications; privacy/deletion; security/audit health; release/canary.

## Runbooks

Every page links to symptoms, user/safety impact, dashboards/queries with safe access, recent changes, diagnosis, safe containment, rollback/feature kill, escalation/providers, communication template, verification and follow-up. Required runbooks:

- Authentication/session outage or credential compromise.
- Cross-resource authorization alert or export anomaly.
- AI model/retrieval/citation degradation, harmful output, or provider data concern.
- Poisoned/stale source and emergency KB withdrawal.
- Upload scanner unavailable or malicious-file outbreak.
- Queue/backlog, database saturation/failover, object/search/cache failure.
- Payment webhook/reconciliation divergence and notification outage.
- Erasure/processor failure or audit pipeline failure.
- Key/secret rotation, dependency/CI compromise, ransomware and regional failover.

## Capacity and cost

Model steady/burst users, chat turns/tokens, source/index size, uploads/pages/OCR, object versions, queue redelivery, notifications, appointments/webhooks, audit and privacy jobs. Set per-user/organization/provider quotas, queue admission, concurrency, token/context bounds, timeouts/circuit breakers and spend anomaly alerts. Cost controls must not silently downgrade to an unapproved model/source/provider.

## Backup and restore

- Point-in-time relational backups plus encrypted isolated copies; versioned object backup only where retention permits; configuration/source/template/model policy backed up as versioned artifacts.
- Define dependencies between encrypted data and keys. Test key recovery without weakening separation.
- Restore into isolated environment, validate integrity/authz/deletion tombstones, reconcile queues/webhooks/payments, rebuild indexes from authorized published sources, and run critical journeys/golden suites before cutover.
- Test component restore regularly and full disaster recovery on the risk-approved cadence. Record actual RPO/RTO and corrective work.

## Production readiness checklist

- Architecture/ADR, threat/privacy/AI risk reviews and data/retention maps approved.
- Legal/content approves scope, sources/templates, disclaimers, confidence/escalation and user wording.
- SLOs, load/capacity/cost, dashboards, alerts, runbooks, on-call/support/vendor escalation ready.
- Security gates, penetration/authorization isolation, key/secret, backup/restore, incident tabletop complete.
- Migrations, provider reconciliation, flags/kill switches, rollback and degraded-mode drills pass.
- Accessibility/localization and locked AI golden datasets pass all critical slices.
- Processor contracts/configuration, residency/transfer, deletion and breach routes verified.

## Routine operations

Daily: alerts, failed workflows/reconciliation, source/provider health, abuse/safety queue. Weekly: SLO/error budgets, source freshness, AI slice drift, capacity/cost, vulnerability and failed deletion. Monthly/quarterly as risk dictates: access review, incident/corrective actions, restore/failover, key/secret/provider review, golden refresh, legal-content/retention/processor reassessment and game days.

All cadence values must be assigned in an operational control register; this guide does not assert that an on-call team or live integration already exists.
