# Commands to run on another machine

Nothing in this project requires or authorises dependency installation on the laptop where the
files were created. Run the following only on a separate development machine you control.

## 1. Prerequisites on the other machine

For the simplest path, install:

- Docker Engine/Desktop with Compose v2 (allocate about 8 GB RAM and 15 GB free disk)

For running services outside containers, also install Java 21 + Maven 3.9, Node.js 22 + npm,
and Python 3.12. Kubernetes deployment additionally needs `kubectl` and access to a non-production
cluster. Version numbers are baselines; use versions approved by your organisation's security
process.

Git is not required to run the project. Copy the complete folder to the other machine using your
preferred secure transfer method.

## 2. Copy the repository and create local configuration

Linux/macOS (run from the repository root):

```bash
cp .env.example .env
```

Windows PowerShell:

```powershell
Copy-Item .env.example .env
```

Open `.env` in a text editor. Replace every `change-this...` and `replace-with...` value. Keep:

```dotenv
LLM_PROVIDER=mock
KNOWLEDGE_BACKEND=demo
```

for the first run. Do not use personal or client information in the demo.

One way to generate local-only random values on Linux/macOS is:

```bash
openssl rand -hex 32
openssl rand -hex 32
openssl rand -base64 32
openssl rand -hex 32
```

Run it once per secret and paste each result into the corresponding `.env` entry. Do not paste
secrets into shell history on a shared machine and never commit `.env`.

## 3. Validate and start the complete local stack

These commands download/build dependencies **on the other machine**:

```bash
docker compose --env-file .env -f infrastructure/compose.yaml config
docker compose --env-file .env -f infrastructure/compose.yaml build
docker compose --env-file .env -f infrastructure/compose.yaml up -d
docker compose --env-file .env -f infrastructure/compose.yaml ps
```

Follow startup logs if a health check is still pending:

```bash
docker compose --env-file .env -f infrastructure/compose.yaml logs -f --tail=200 gateway identity-service platform-service ai-service web
```

Expected local endpoints:

- Web application: `http://localhost:5173`
- API gateway health: `http://localhost:8080/actuator/health`
- MinIO console (development only): `http://localhost:9001`

Backend API documentation is disabled or internal by default. The reviewed contract is
`contracts/openapi.yaml`.

Stop without deleting local data:

```bash
docker compose --env-file .env -f infrastructure/compose.yaml down
```

Deleting all local volumes is destructive and removes the development database and objects:

```bash
docker compose --env-file .env -f infrastructure/compose.yaml down --volumes
```

## 4. Optional developer mode (without application containers)

Start only data services:

```bash
docker compose --env-file .env -f infrastructure/compose.yaml up -d postgres redis redpanda minio
```

Frontend terminal:

```bash
cd frontend
npm install --no-audit --no-fund
npm run dev
```

Backend terminal:

```bash
cd backend
mvn --batch-mode --no-transfer-progress spring-boot:run -pl identity-service
```

In separate terminals, replace the module with `platform-service` and `gateway-service`.
Supply the root `.env` values through your IDE or shell environment; Spring does not automatically
read the root dotenv file.

AI terminal (Linux/macOS):

```bash
cd ai-service
python -m venv .venv
source .venv/bin/activate
python -m pip install --upgrade pip
python -m pip install -e ".[dev]"
uvicorn app.main:app --reload --host 127.0.0.1 --port 8090
```

AI terminal (Windows PowerShell):

```powershell
Set-Location ai-service
py -3.12 -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install --upgrade pip
python -m pip install -e ".[dev]"
uvicorn app.main:app --reload --host 127.0.0.1 --port 8090
```

## 5. Run quality checks

```bash
cd frontend
npm install --no-audit --no-fund
npm run lint
npm run test
npm run build

cd ../backend
mvn --batch-mode --no-transfer-progress verify

cd ../ai-service
python -m pip install -e ".[dev]"
ruff check app tests
mypy app
pytest -q

cd ..
docker compose --env-file .env -f infrastructure/compose.yaml config
kubectl kustomize infrastructure/kubernetes/base > rendered-manifests.yaml
```

Delete `rendered-manifests.yaml` after review; it is generated output.

## 6. Optional observability and search profiles

These use more memory:

```bash
docker compose --env-file .env -f infrastructure/compose.yaml --profile observability up -d prometheus grafana
docker compose --env-file .env -f infrastructure/compose.yaml --profile full up -d opensearch
```

Prometheus and Grafana bind to loopback in this development configuration. Do not expose them to
the internet.

## 7. Enabling a real model and knowledge base

Do this only in an isolated non-production environment after privacy, security, and qualified
legal-content review:

1. Ingest current official sources with provenance and content hashes into the pending review
   queue.
2. Have an authorised reviewer approve each source and verify jurisdiction/effective dates.
3. Configure a provider contract that prohibits training on submitted user data and defines
   retention, location, subprocessors, deletion, and incident terms.
4. Put model credentials in a secret manager, not `.env` in a shared or production environment.
5. Set `KNOWLEDGE_BACKEND=postgres`, `LLM_PROVIDER=openai_compatible`, `LLM_BASE_URL`,
   `LLM_API_KEY`, and `LLM_CHAT_MODEL`.
6. Run the AI golden, adversarial, citation, multilingual, privacy, and high-risk escalation suite.
7. Require legal/safety approval before enabling any real-user traffic.

The platform will continue to return low-confidence escalation when reviewed sources are absent
or weak. Do not lower the threshold simply to make more questions receive an answer.

After the first reviewed frontend install, inspect the resolved dependency tree and security
scan, commit the generated `frontend/package-lock.json`, change Docker/CI/developer commands from
`npm install` to `npm ci`, and require lockfile updates through reviewed dependency pull requests.

## 8. Kubernetes release outline

The checked-in manifests are a baseline, not a turnkey production environment:

```bash
kubectl kustomize infrastructure/kubernetes/base
kubectl apply --dry-run=server -k infrastructure/kubernetes/base
```

Before a real apply, follow `infrastructure/kubernetes/README.md` and
`docs/planning/11-deployment-operations-and-sre.md`:
replace all placeholder hosts/images, pin signed digests, create secrets through a managed secret
store, use managed databases and queues, configure private networking/TLS/backups, complete a DPIA
and legal review, run restore/load/security/accessibility tests, and obtain an approval-gated release.

The GitHub deployment workflow expects protected `staging`/`production` environments,
`KUBE_CONFIG_B64`, and `CONTAINER_REGISTRY`. Prefer cloud workload identity/OIDC over a long-lived
kubeconfig when adapting it for your provider.
