# Nyaya PostgreSQL database

`migrations/V1__initial_schema.sql` is the production baseline used by both
Java services through Flyway. It models identity and sessions, privacy and
consent, AI conversations and citations, generated legal documents, case
tracking, lawyer verification and discovery, appointments/reviews/payment
intents/payouts, complaints and evidence, plans/subscriptions, legal categories
and FAQs, learning, moderation, the knowledge base, files, notifications, and
immutable audit events. RBAC reference data is normalised into roles,
permissions, role-permissions, and per-user role grants.

## Applying migrations

The service artifacts package `database/migrations` as
`classpath:db/migration`, so normal application startup applies and validates
production migrations. Use one database and one Flyway history table for
identity and platform services; Flyway serialises concurrent migrations.

For local development, both data-service builds package `database/dev` as
`classpath:db/dev`; the `dev` Spring profile adds that Flyway location. The
seed contains catalogue content only and deliberately creates no users or
passwords. Production profiles never add the development location.

## Tenant isolation

Every user-owned aggregate carries `tenant_id`, and service queries constrain
both tenant and owner. `optional/enable_rls.sql` is defence in depth. Do not
run it until the connection pool sets `SET LOCAL app.tenant_id` on every
transaction; otherwise normal traffic will see no tenant data. Migration and
controlled background roles should be separate from application roles.

## Vector search

The portable baseline stores embeddings as `real[]` and supports full-text
search without an extension. `optional/enable_pgvector.sql` checks server
capabilities and, when available, adds a 1536-dimension vector and HNSW cosine
index. Knowledge chunks have a generated `search_vector` and optional
`provision`; source lifecycle records version, review, retirement and
supersession. Source URI, publisher, and version are mandatory; the database
forbids ACTIVE sources without an approver/review timestamp, and the admin
workflow also requires at least one chunk before activation. Change
the vector dimension to match the chosen model before running the optional
script.

## Backups and operations

- Encrypt PostgreSQL volumes, backups, object storage, and database connections.
- Use point-in-time recovery, test restoration quarterly, and keep backup
  credentials separate from application credentials.
- Monitor failed migrations, connection saturation, slow ownership queries,
  refresh-token reuse, erasure deadlines, and audit export failures.
- Never place citizen data, tokens, payment secrets, or lawyer documents in
  seed migrations.

See `DATA_RETENTION.md` for the proposed deletion schedule. It must be reviewed
by Indian privacy/legal counsel before production use.
