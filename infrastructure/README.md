# Infrastructure

`compose.yaml` is the reproducible local/integration environment. `kubernetes/` is a secure
baseline for a real cluster, where PostgreSQL, Redis, Kafka, object storage, search, secrets,
certificates, and backups should normally be managed services.

Compose binds databases and administration tools to loopback only. Its credentials are still
development credentials and must not be reused. The `full` and `observability` profiles add
resource-heavy optional services.

Image tags are deliberately explicit. A release process must update and pin approved image
digests after vulnerability and provenance checks; never promote an unscanned mutable tag.

