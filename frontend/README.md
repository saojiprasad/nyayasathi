# NyayaSathi frontend

Accessible, responsive React 18 + TypeScript frontend for the NyayaSathi AI legal-assistance platform. It includes complete citizen, advocate and administrator workspaces, a same-origin API client, PWA support, and realistic demo data for evaluation without a live backend.

## Important: install only on the target machine

No dependencies were installed while this source tree was authored. On the machine where you want to run it:

```powershell
cd frontend
Copy-Item .env.example .env
npm install
npm run dev
```

Then open `http://localhost:5173`. The first `npm install` creates `package-lock.json`; commit that generated lockfile, then use `npm ci` in CI and future reproducible installs.

On macOS or Linux, replace the copy command with `cp .env.example .env`.

## Environment

| Variable | Default | Purpose |
| --- | --- | --- |
| `VITE_API_BASE_URL` | `/api/v1` | Browser API base. Same-origin is recommended. |
| `VITE_ENABLE_DEMO_FALLBACK` | `false` | Enables the visibly labelled local showcase and demo OTP. Never enable in production. |
| `VITE_APP_NAME` | `NyayaSathi` | Deployment display name. |
| `VITE_DEV_API_TARGET` | `http://localhost:8080` | Vite-only `/api` proxy target, set in the shell before starting Vite. |

The production nginx image listens on port `8080` and preserves `/api/...` while proxying to `gateway:8080` on the deployment network.

## Useful commands on the target machine

```powershell
npm run dev
npm run lint
npm run test
npm run test:coverage
npm run build
npm run preview
```

Docker:

```powershell
docker build --build-arg VITE_API_BASE_URL=/api/v1 -t nyayasathi-frontend .
docker run --rm --add-host gateway:host-gateway -p 8081:8080 nyayasathi-frontend
```

Open `http://localhost:8081`. The `--add-host` entry lets nginx resolve its required `gateway` upstream for a UI-only demo; `/api` calls require a gateway listening on host port 8080. In the full Compose/Kubernetes deployment, use the service network where `gateway:8080` resolves directly and omit `--add-host`.

## Demo access

Demo mode is disabled by default. On a local evaluation machine, set `VITE_ENABLE_DEMO_FALLBACK=true` in `.env`, restart Vite, choose **Sign in**, select a workspace, enter any 10-digit mobile number, then any 6-digit OTP. The role switch at the bottom of the authenticated sidebar is explicitly marked as a demo control. With the flag off, the screen uses the backend’s email/password token contract and role switching is unavailable.

Live authentication, registration and email verification are wired to the gateway. The post-login live workspaces are deliberately gated in this source version until every loader and mutation is connected: a real user will never see fictional fixture records without the explicit demo flag. This is a fail-closed product boundary, not an API outage fallback.

- Citizen: dashboard, source-aware AI chat, guided document builder, document explainer, matter tracker, advocate discovery and booking, legal-learning library, profile/privacy and independent consent controls.
- Advocate: practice dashboard, appointments/calendar, AI human-review queue, earnings/payout reporting and public-profile editor.
- Administrator: operations dashboard, advocate verification, safety moderation, knowledge-base management, audit log and privacy-aware analytics.

## API integration

`src/services/api.ts` uses credentials-aware same-origin requests and the backend contracts for:

- `/cases`
- `/templates`
- `/documents` and `/documents/{id}`
- `/conversations` and `/conversations/{id}/messages`
- `/lawyers`
- `/appointments`
- `/learning`

Message bodies use `{ "content": "..." }`. A conversation must be created with a locale before posting a message. When the explicit demo flag is on, the visual showcase responds locally so reviewers can explore it without an account service or AI worker. Live API methods use separate wire DTOs because platform rows are snake_case and must not be confused with camelCase view models. The upload-and-explain experience is intentionally labelled as a demo adapter until a dedicated extraction endpoint is enabled; it does not pretend to post to a nonexistent API route.

## Accessibility and low-bandwidth choices

- Semantic regions, labels, keyboard-visible focus, skip links, meaningful status announcements and touch targets.
- Responsive navigation and tables, reduced-motion and increased-contrast media preferences, and print handling.
- No remote fonts, stock photography, analytics scripts or runtime CDN assets.
- Compact SVG/CSS charts instead of a charting dependency.
- PWA install metadata, update/offline notification, navigation fallback and a conservative knowledge-resource cache.
- Safety content is visible near legal AI interactions; emergency numbers are callable.

Automated tests cover public rendering, protected routes, demo authentication, progress semantics and keyboard dialog dismissal. A production accessibility review should additionally run axe, keyboard-only journeys, screen readers used by the target audience, zoom at 200–400%, and testing in each supported script.

## Languages

The language scaffold includes English, Hindi, Bengali, Telugu, Marathi, Tamil, Gujarati, Kannada, Malayalam and Punjabi. Core navigation has translated strings and English fallback. Legal content must be professionally reviewed before adding complete production translations.

## Security notes

- Authentication and demo mode are off by default; each role route verifies the authenticated role. Production login uses in-memory bearer tokens from the backend email/password contract, while the requested mobile OTP experience is an explicitly labelled demo until a matching server flow is implemented.
- The nginx runtime is explicitly unprivileged (`UID/GID 101`) and uses port 8080.
- nginx emits baseline content, referrer and permissions headers. Align the final CSP with the actual production gateway and observability endpoints.
- Never place API secrets in `VITE_*` variables; they are compiled into browser assets.
- Private legal material should be fetched only after backend authorization and consent checks. Demo records contain fictional names and references.

## Source map

```text
src/
  components/       shared shell, trust/safety and accessible UI
  context/          authentication/demo-role state
  data/             typed fictional demo records
  i18n/             ten-language scaffold
  pages/            public, citizen, advocate and admin experiences
  services/         typed API adapter and demo fallbacks
  test/             Vitest setup and route tests
  types/            domain contracts
```
