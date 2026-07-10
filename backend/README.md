# Nyaya Java backend

Java 21 / Spring Boot 3 multi-module backend:

- `gateway-service` (8080): edge routing, CORS, JWT validation, request IDs.
- `identity-service` (8081): enumeration-safe registration acceptance, email
  verification outbox/token consumption, login, account lockout, rotating
  refresh sessions, logout/revocation, session inventory, and TOTP enrollment.
- `platform-service` (8082): tenant-safe citizen, AI chat, document, case,
  lawyer marketplace, learning, moderation, knowledge, privacy, and audit APIs.
- `common`: RFC 9457-style problem responses, JWT actor extraction, trace
  correlation, and OpenAPI configuration.

Both data services use the same PostgreSQL schema and Flyway history. JWTs use
HS256 with a Base64 secret of at least 32 random bytes. In production, inject
the secret from a secrets manager, rotate it through a planned multi-key
strategy, terminate TLS at the ingress, and restrict direct service access.

Registration returns HTTP 202 and enqueues an encrypted, 24-hour email token;
an email dispatcher can consume the notification outbox. For a local first run,
start identity with `SPRING_PROFILES_ACTIVE=dev` and a long random
`DEV_VERIFICATION_KEY`, then call:

```http
POST /api/v1/auth/dev-verification-token
X-Dev-Verification-Key: <DEV_VERIFICATION_KEY>
Content-Type: application/json

{"email":"citizen@example.test"}
```

The controller bean does not exist outside the `dev` profile and still
requires the constant-time-checked key. Production therefore fails closed.
`POST /api/v1/auth/resend-verification` accepts email plus password, responds
generically, and rotates the token only for a pending account after a cooldown.

The AI integration calls `POST /v1/chat/responses` at
`AI_SERVICE_URL` (legacy alias `AI_PROVIDER_BASE_URL`, local default
`http://localhost:8090`) with
`X-Internal-Service-Token: <INTERNAL_SERVICE_TOKEN>`. When unavailable, the
platform stores the question and returns an explicit manual fallback rather
than fabricating an answer. Externally supplied answers are preserved without
adding a second disclaimer; local fallbacks use the contract's exact disclaimer.

Runtime configuration follows the root deployment names:
`SPRING_DATASOURCE_URL/USERNAME/PASSWORD`, `JWT_ACCESS_SECRET`,
`FIELD_ENCRYPTION_KEY`, `WEB_ORIGIN`, and `INTERNAL_SERVICE_TOKEN`.
The JWT and field-encryption values are distinct Base64-encoded 32-byte keys.

OpenAPI JSON is exposed at `/v3/api-docs`, Swagger UI at `/swagger-ui`, and
health probes at `/actuator/health`. Public discovery endpoints are templates,
verified lawyers, and published learning content. Mutation endpoints still
derive tenant/user identity from the validated JWT; no client-supplied tenant
identifier is trusted.

Dockerfiles expect the project root as build context, for example:

`docker build -f backend/identity-service/Dockerfile .`

They compile on the target machine and run as a non-root user. No dependency or
container build is required on the source-authoring machine.
