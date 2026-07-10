# Kubernetes baseline

This base assumes an NGINX ingress class, a metrics server, four populated least-privilege
service Secrets (`nyayasathi-gateway`, `nyayasathi-identity`, `nyayasathi-platform`, and
`nyayasathi-ai`), and managed data services. Replace every `.invalid` endpoint,
registry path, image tag, and ingress hostname in the `staging` or `production` overlay. The
deployment workflow deliberately fails while any `.invalid` or `replace-me` value remains.

Before applying it:

1. Pin signed container digests produced by CI and verify provenance.
2. Create the four service-specific runtime Secrets through an approved secrets manager, never
   from a committed file or from the example manifest.
3. Add cert-manager or an equivalent TLS certificate flow.
4. Replace every `0.0.0.0/0` managed-service egress rule with exact private endpoint or
   authenticated egress-proxy CIDRs.
5. Configure managed PostgreSQL/pgvector, Redis, Kafka, S3-compatible storage, search, backups,
   encryption keys, log redaction, audit retention, and restore testing.
6. Run policy, manifest, image, and penetration checks in a non-production environment.

Render without changing a cluster:

```bash
kubectl kustomize infrastructure/kubernetes/base
```

Apply only after an environment-specific review:

```bash
kubectl apply --server-side -k infrastructure/kubernetes/overlays/staging
```
