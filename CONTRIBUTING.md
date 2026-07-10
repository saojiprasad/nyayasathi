# Contributing

Changes affecting legal content, safety rules, escalation, citations, consent, retention,
authentication, payments, or lawyer verification require both engineering review and review by
the designated legal/privacy owner. A passing build is not sufficient approval.

## Pull-request requirements

1. Do not include real user data, legal documents, credentials, production logs, or copied
   proprietary material.
2. Update the OpenAPI contract and migration when an API or persistent model changes.
3. Add tests for authorization boundaries, negative cases, audit events, and accessibility.
4. For AI behavior, add de-identified golden cases and adversarial cases; never weaken a safety
   threshold merely to improve an aggregate helpfulness score.
5. For knowledge sources, record authority, canonical URL, jurisdiction, effective dates, hash,
   version, reviewer, and supersession status. Automated ingestion cannot self-approve.
6. Use conventional commits and keep unrelated changes separate.

Run the commands in `COMMANDS_TO_RUN_ON_OTHER_MACHINE.md` before opening a pull request.

