# Security policy

Do not report security vulnerabilities in a public issue. Send a minimal report to the
security contact configured by the deploying organisation. The production operator must
publish an actively monitored security address and an encryption key before launch.

Never commit credentials, identity documents, legal documents, production logs, database
dumps, or real user data. `.env.example` contains placeholders only.

## Supported state

This repository is a production-oriented reference implementation, not a certification of
security or legal compliance. A launch requires threat-model review, independent penetration
testing, dependency and container scanning, privacy/legal review, configured key management,
and rehearsed incident response. See `docs/planning/07-security-privacy-and-dpdp.md` and
`docs/planning/08-threat-incident-retention-and-continuity.md`.

## Immediate response expectations

Operators should revoke exposed secrets, preserve audit evidence, assess affected data, and
activate the documented incident and personal-data-breach process. Do not place sensitive
payloads in tickets or chat systems.
