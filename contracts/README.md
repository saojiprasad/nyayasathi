# API contracts

`openapi.yaml` is the complete **target product contract** requested by the engineering brief. It
defines the stable API that Phase 0–4 implementations are expected to converge on; provider-backed
operations remain guarded until their integrations are approved. It is not a claim that every
operation is implemented by the current MVP.

The runnable Java MVP currently exposes its implementation contract from each service at
`/v3/api-docs` and uses the `/api/v1` prefix. The implemented vertical slice includes identity and
sessions, profile/consent/erasure requests, conversations and feedback, template/document records,
manual case tracking, verified-lawyer discovery/application, appointments/reviews, payment intents,
learning, moderation, knowledge-source workflow, and audit retrieval. The broader target contract
adds the asynchronous upload/OCR, provider webhook, full complaint, subscription, notification,
court-data-partner, and marketplace operations planned in the roadmap.

Before a public release, CI must export the runtime Spring/FastAPI descriptions, diff them against
the target contract, and either implement the difference or publish an explicitly versioned MVP
contract. A client must never assume a target-only operation exists merely because it appears in
the blueprint.

