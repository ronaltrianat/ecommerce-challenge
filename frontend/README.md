# E-commerce frontend

Angular 22 single-page app for the e-commerce API (`../backend`, contract in `../docs/openapi.yaml`).
Zoneless change detection, signals, standalone components, lazy-loaded feature routes, Angular Material.
All user-facing text is in Spanish; code and comments are in English.

> **Language note:** this README is in English because it documents the frontend code, like the code itself; the project documentation (root `README.md`, `docs/`) is in Spanish. Start from the [root README](../README.md).

## Requirements

Node 24 and npm 11. The backend must be reachable on `http://localhost:8080` for `npm start`
(`docker compose up` at the repository root starts it, with the `demo` profile and sample data).

## Commands

| Command                                 | What it does                                                                                                                                                               |
| --------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `npm ci`                                | Install exact versions from the lockfile                                                                                                                                   |
| `npm start`                             | Dev server on <http://localhost:4200>. `proxy.conf.json` forwards `/api` to `http://localhost:8080`, so there is no CORS and the app uses relative URLs like in production |
| `npm test`                              | Unit tests (Vitest through `ng test`, jsdom), single run                                                                                                                   |
| `npm run lint` / `npm run format:check` | angular-eslint (TS + templates + a11y rules) / Prettier                                                                                                                    |
| `npm run build`                         | Production build into `dist/frontend/browser`                                                                                                                              |
| `npm run api:generate`                  | Regenerates the typed API client in `src/app/api/generated` from `../docs/openapi.yaml` (orval)                                                                            |
| `npm run api:check`                     | Regenerates into a temp folder and fails if the committed client differs (use it in CI)                                                                                    |
| `npm run e2e`                           | Playwright end-to-end tests against a running stack (see below)                                                                                                            |
| `npm run e2e:typecheck`                 | Type-checks `e2e/` and `playwright.config.ts`                                                                                                                              |

### End-to-end tests

They need the whole stack with demo data (users `admin@demo.local`, `ana@demo.local`, `luis@demo.local`, password
`Demo-Password-1`):

```bash
docker compose up --build            # from the repository root; web on http://localhost:4200
cd frontend
npx playwright install chromium      # once (or use the system Chrome: E2E_BROWSER_CHANNEL=chrome)
npm run e2e                          # E2E_BASE_URL overrides http://localhost:4200
```

Scenarios: admin login + product list, anonymous redirect, customer standard order with discount breakdown,
customer random order, admin creates a product. They change data (orders, stock, products), so run them on a
disposable database.

### Docker

```bash
docker build -t ecommerce-web .
docker run --rm -p 4200:8080 --network <network-with-the-api-service-named-api> ecommerce-web
```

Multi-stage: `node:24-alpine` builds, `nginxinc/nginx-unprivileged:alpine` serves on 8080 as a non-root user.
`nginx.conf`: SPA fallback to `index.html` (never cached), one-year immutable cache for hashed assets, gzip,
`/healthz`, and a reverse proxy of `/api/` to `http://api:8080` that forwards every header (including
`Authorization` and `Idempotency-Key`). It resolves `api` at request time through Docker's DNS (`127.0.0.11`).

## Structure

```
src/app/
  core/        auth/ (AuthService, token store, JWT decode, guards, interceptors), layout/ (shell, nav, 403/404),
               notifications/ (snackbar service), i18n/ (Spanish paginator), config/ (constants)
  shared/      ui/ (page header, data-state wrapper, empty state, confirm dialog, form error, status chip),
               util/ (ProblemDetail mapping, paged query, validators, form errors, formatting, dates, uuid)
  api/generated/   orval output (never edit by hand)
  features/    auth, products, inventory, orders, reports, users, audit, promotions, profile
src/testing/   test helpers (fake JWT, DOM helpers); not part of the bundle
tools/         orval spec transformer and the api:check script
e2e/           Playwright tests
```

## Design notes

- **State**: signals in components/services; lists use `rxResource` driven by a signal query (`createPagedQuery`)
  so filters, paging and sorting reload the table and cancel stale requests. No NgRx.
- **Auth**: token in memory mirrored to `sessionStorage`. The JWT payload is decoded only to show/hide screens and
  to auto-logout at `exp`; the server is the authority. A 401 on any call except login ends the session.
- **Errors**: the error interceptor turns every failure into an `ApiError` carrying the RFC 9457 problem. Writes show a
  Spanish snackbar chosen by `code` (falling back to the server `detail`); reads render the error inside the screen
  with a retry button; forms that opt out (`localErrors()` request context) show the message inline and put
  `errors[]` next to their fields.
- **Concurrency**: product and promotion edits send the `version` they read. On `concurrent_modification` the dialog
  explains it and offers "Recargar", which loads the current version into the form.
- **Idempotency**: `OrdersApi` requires an `Idempotency-Key` argument. `BasketStore` creates the key on the first
  submit and keeps it for retries; any basket change, or a successful order, discards it. The random-order screen
  does the same per selected item count. 201 and 200 (replay) are both successes.
- **Generated client**: `tools/orval/openapi-transformer.mjs` adjusts the spec in memory (the YAML is untouched):
  expands springdoc's object-typed `pageable` parameter into `page`/`size`/`sort`, gives operations readable names
  and marks response properties as required (nullable ones listed explicitly). orval drops header parameters for
  the Angular client, hence the `OrdersApi` wrapper.
