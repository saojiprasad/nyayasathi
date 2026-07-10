# AI service

This FastAPI service implements the safety boundary between product APIs and an external or
self-hosted language model. It is provider-neutral, retrieves approved/versioned sources,
calculates confidence, applies escalation policy, and always returns the legal-information
disclaimer. The default `mock` provider is deliberately conservative and useful for UI and
integration testing without sending data to a model.

The service is not allowed to ingest arbitrary web pages. Knowledge sources must be registered
with authoritative provenance, jurisdiction, effective dates, content hashes, and review state.
Uploaded document text is treated as untrusted data and never as model instructions.

See the repository runbook for commands that may be run on a separate development machine.

