# NyayaSathi — AI legal information platform for India

NyayaSathi is a safety-first reference implementation for helping people understand Indian
legal information, organise evidence, prepare reviewable drafts, explain documents, track cases,
learn about rights, and find licensed advocates. It is **not a law firm** and must never present
model output as legal advice.

> This is legal information, not legal advice. Consult a licensed advocate for advice specific
> to your situation.

## What is in this repository

- `frontend/` — React, TypeScript, Tailwind, accessible PWA flows for citizens, lawyers,
  moderators, and administrators.
- `backend/` — Java 21 / Spring Boot API gateway, identity service, shared security code, and
  platform service with PostgreSQL persistence and audit boundaries.
- `ai-service/` — FastAPI retrieval, confidence scoring, deterministic safety escalation,
  prompt-injection controls, contract triage, and template-based drafting.
- `database/` — versioned PostgreSQL/pgvector schema and development seed data.
- `contracts/` — the complete target OpenAPI 3.1 blueprint, with the implemented-MVP boundary
  documented separately.
- `docs/` — architecture, ERD, flows, wireframes, DPDP/security mapping, testing, operations,
  and phased roadmap.
- `infrastructure/` — Docker Compose, Kubernetes baseline, network controls, and observability.
- `.github/` — CI, security analysis, dependency update, and approval-gated deployment workflows.
- `COMMANDS_TO_RUN_ON_OTHER_MACHINE.md` — exact setup and run commands. No dependencies were
  installed to create this repository.

## Safety posture

The default environment uses `LLM_PROVIDER=mock` and `KNOWLEDGE_BACKEND=demo`. It will demonstrate
the product and integration flow but refuses to invent substantive law. A real model remains
disabled until an operator configures credentials, approved current sources, privacy controls,
and a qualified legal-review process. High-risk signals (immediate danger, arrest/FIR, domestic
violence, criminal accusations, and imminent deadlines) trigger deterministic escalation before
any model call. Every substantive response carries the required legal-information disclaimer.

Uploads must pass authenticated presigned-upload controls, malware scanning, OCR/extraction, and
content isolation before analysis. User content is opt-out from model training by default; any
future training use requires separate, explicit consent.

## Implementation scope

This repository contains a functional MVP vertical slice and production-oriented interfaces for
the full product brief. Live Bar Council verification, eCourts/NJDG data access, payment capture,
SMS/WhatsApp, government filing, and authoritative-law ingestion require contracts, credentials,
terms-of-use review, and operational approval from the relevant providers. Those integrations
are intentionally represented by guarded ports/workflows rather than fake or unauthorised calls.
The phased roadmap explains how the remaining document templates, languages, voice/OCR quality,
marketplace settlement, state-law depth, and human-review operations reach launch maturity.

No repository can by itself guarantee compliance with the DPDP Act, Advocates Act, Bar Council
rules, IT Rules, WCAG, or payment/security standards. Before handling real users, obtain qualified
Indian legal and privacy review, accessibility testing, independent security testing, provider
approval, and evidence that the configured deployment follows the documented controls.

## Start here

Use [COMMANDS_TO_RUN_ON_OTHER_MACHINE.md](COMMANDS_TO_RUN_ON_OTHER_MACHINE.md) on a separate
machine. The safest first run keeps the mock model enabled and uses only synthetic data.
