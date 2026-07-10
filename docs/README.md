# AI Legal Assistant India — engineering document set

Status: implementation blueprint. These documents describe the intended system; they do not assert that any integration, control, legal interpretation, or regulatory compliance is already operational.

## Planning artifacts

1. [Product scope and principles](planning/01-product-scope-and-principles.md)
2. [System and AI architecture](planning/02-system-architecture.md)
3. [Domain model and ERD](planning/03-data-model-and-erd.md)
4. [Authentication, RBAC, and consent](planning/04-auth-rbac-and-consent.md)
5. [AI, RAG, confidence, and escalation](planning/05-ai-rag-safety-and-escalation.md)
6. [UX architecture and wireframes](planning/06-ux-information-architecture-wireframes.md)
7. [Security, privacy, and DPDP mapping](planning/07-security-privacy-and-dpdp.md)
8. [Threat model, incident response, retention, and continuity](planning/08-threat-incident-retention-and-continuity.md)
9. [Testing and quality strategy](planning/09-testing-and-quality-strategy.md)
10. [Phased roadmap and delivery](planning/10-phased-roadmap-and-delivery.md)
11. [Deployment, operations, and SRE](planning/11-deployment-operations-and-sre.md)
12. [API design and integration contracts](planning/12-api-design-and-integration-contracts.md)

The machine-readable contract is [OpenAPI 3.1](../contracts/openapi.yaml).

## Required review gates

- Indian-qualified legal counsel must approve legal-content taxonomies, disclaimers, escalation triggers, retention schedules, and jurisdiction-specific workflows.
- Privacy counsel or the designated privacy owner must validate the DPDP mapping against the law and rules in force at launch.
- Security must threat-model every material architecture or provider change and approve production readiness.
- Payment, identity, messaging, legal-research, storage, and model-provider integrations remain adapters until credentials, contracts, webhooks, and end-to-end tests are completed.
- AI answers are legal information, not a lawyer-client relationship or a substitute for advice from a qualified advocate.

## Decision-record convention

Material changes should be captured as ADRs with context, options, decision, risks, owner, approval date, and rollback plan. Open questions in these artifacts are requirements to resolve, not implicit implementation choices.
