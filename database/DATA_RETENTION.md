# Data retention and deletion policy notes

These are implementation defaults, not legal advice. Document the purpose,
lawful basis, retention trigger, legal hold process, and approved exception for
each class. Review against Indian law and rules in force at launch.

| Data | Proposed trigger and action |
| --- | --- |
| Access JWT | Expires after 15 minutes; never persist the token value. |
| Refresh sessions | Purge token hashes and metadata 90 days after expiry/revocation. |
| Email verification | Tokens expire after 24 hours; purge hashes and encrypted outbox token ciphertext within 48 hours. Successful verification removes ciphertext immediately. |
| Security telemetry | Retain 180 days, longer only for an active investigation. |
| Conversations and AI runs | User-controlled deletion; default purge 30 days after an approved request. |
| Draft documents and files | Purge 30 days after approval; quarantine malware immediately. |
| Cases and appointments | Retain while active, then erase unless subject to legal hold. |
| Complaints and evidence | Retain through the authority process and applicable limitation period; erase uploaded evidence when no longer necessary or after an approved request unless held. |
| Payment records | Keep minimum statutory records; never store card or bank authentication data. |
| Payouts and subscriptions | Retain minimum accounting/tax evidence; remove provider/customer references when their operational and statutory purpose ends. |
| Consent ledger | Retain evidence using minimised identifiers after erasure. |
| Audit events | Append-only online retention for 12 months, then encrypted archive as required. |
| Backups | Rolling 35-day encrypted retention; reapply erasures after restoration. |

Erasure is a workflow, not a direct cascading delete. Verify the requester,
freeze sessions, check legal holds, erase object-storage assets, pseudonymise
records that must be retained, record completion, and notify the requester.
