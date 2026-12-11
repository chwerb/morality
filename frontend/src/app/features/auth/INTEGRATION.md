# Authentication UI handoff

## Wave 5 reader-access integration

- The shared login takes `/login?returnUrl=<encoded internal route>`. Participant
  destinations are `/experiences`, `/experiences/:experienceId`, `/journey`, and
  `/play/:sessionId`. The registration link preserves that destination and uses
  `POST /api/auth/register-reader`. The existing Studio registration still uses
  `POST /api/auth/register`. No role is sent in either request.
- Keep `participantGuard` from [auth.guard.ts](../../core/auth/auth.guard.ts)
  on `/play/:sessionId` and `/journey` when reconciling the player routes.
  Both roles may participate; only WRITER can access Studio. Reader login
  never redirects into Studio. No start request is replayed after sign-in.
- Begin and journey history use the same-origin JWT interceptor and Agent 1's
  `POST/GET /api/narrative/sessions` contract. Keep the existing interceptor
  registration and narrative backend ownership checks. Integrate narrative
  engine V004 and reader account V005 on existing installations.
- The material below records the original writer-only UI handoff.

Branch: `feature/auth-ui`. The user authorized finalization, commit and publication to `origin/feature/auth-ui`. No merge into main or remote PR is part of this handoff.

## Publication verification (2026-12-04)

- Re-ran the production build: passed, no budget warnings (327.29 kB initial bundle).
- Re-ran the complete unit suite: **127 tests across 21 files passed**.
- Rechecked the running backend directly: registration **201**, login **200**, bearer current-account lookup **200** with the expected account; duplicate registration **409**; invalid login, invalid bearer and missing bearer each **401**. Tokens were not printed or saved in files. A second disposable verification writer was created under an `auth-ui.final.*@example.invalid` address; no Studio content was created.
- JWT timer expiry, malformed/expired storage, stale-response protection, parent/child guards, safe return URLs and interceptor destination restrictions are covered by the executed tests. The earlier browser checks below additionally exercised protected deep links, reload and tampered-signature rejection.
- Agent 3 overlap: reconcile **all** shared files in the table below rather than replacing its persistent Studio implementation. Keep its `STUDIO_DATA` provider and route-test fixtures, combine providers/interceptors once, retain this branch's parent/child guards, standalone auth routes and account/logout shell UI. The committed proxy targets port 8080; alternative live-test ports belong in temporary proxy configuration only.

## Delivered behavior and backend contract

The implementation was based on the actual [AuthController](../../../../../backend/src/main/java/com/morality/backend/auth/AuthController.java), [request/response DTOs](../../../../../backend/src/main/java/com/morality/backend/auth/dto), authentication service, JWT service and security configuration. No backend source or Studio CRUD component was changed.

| Method | URL                  | Request                            | Response consumed                                                |
| ------ | -------------------- | ---------------------------------- | ---------------------------------------------------------------- |
| POST   | `/api/auth/login`    | `{ email, password }`              | `{ accessToken, tokenType, expiresIn, user }`                    |
| POST   | `/api/auth/register` | `{ email, displayName, password }` | Same auth response; registration signs the writer in immediately |
| GET    | `/api/auth/me`       | Bearer header                      | `{ id, email, displayName, role: 'WRITER' }`                     |

Email is normalized, display name is trimmed, and passwords are sent unchanged. The registration UI's Figma **Username** is `displayName`, not a new backend field. Confirmation is validated locally and never sent. No refresh, password reset or server logout endpoint is assumed.

The forms enforce the backend limits: email 254 characters; login nonblank password up to 128; registration nonblank display name up to 80 and password 8–128. The custom group validator checks matching passwords, while `notBlank` rejects whitespace-only values. Backend validation remains authoritative. Accessible field errors, loading status, duplicate-submit prevention, server validation/conflict/credential errors and retryable connection errors are included.

## Shared integration changes (already applied here)

| File                                           | Required integration                                                                                                                                                                                                      |
| ---------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| [app.config.ts](../../app.config.ts)           | Register `provideHttpClient(withInterceptors([authInterceptor]))` once at application level. Preserve all other providers and combine any existing interceptors. Do not create a second, un-intercepted child HttpClient. |
| [app.routes.ts](../../app.routes.ts)           | Top-level lazy `/login` and `/register` routes, outside PublicLayout/StudioLayout. Apply `authGuard` and `authChildGuard` to the existing Studio parent. Preserve all Studio/public/player children and ordering.         |
| [Studio shell](../../layouts/studio-layout)    | Import/render `StudioAccount`; show writer name, email, role and Sign out. Header wraps on narrow screens. CRUD components are untouched.                                                                                 |
| [angular.json](../../../../angular.json)       | Serve builder uses `proxyConfig: 'proxy.conf.json'`.                                                                                                                                                                      |
| [proxy.conf.json](../../../../proxy.conf.json) | Proxy `/api/**` to `http://localhost:8080`. Restart the dev server after changing proxy configuration.                                                                                                                    |
| [app.routes.spec.ts](../../app.routes.spec.ts) | Existing route-composition tests use an authenticated AuthService stub. Preserve the persistent Studio branch's explicit `STUDIO_DATA` fixture providers when reconciling this file.                                      |
| [app.auth.spec.ts](../../app.auth.spec.ts)     | Separate real-service/router/interceptor integration tests cover anonymous deep links, login, logout, bearer `/me` restoration and rejected sessions.                                                                     |

Copy new [core/auth](../../core/auth), this auth feature (including tests), the new [StudioAccount](../../layouts/studio-layout/studio-account.ts), and reconcile the shared files above. There are no dependency or global CSS changes. Do not overwrite persistent Studio services/components or test fixtures with this branch's older versions. Existing [Nginx config](../../../../nginx.conf) already forwards `/api/` to the backend and needs no authentication edit.

### API configuration and Studio HTTP contract

```ts
import { API_BASE_URL } from './core/auth/auth.config';
// Default: '/api'. Override only if deployment requires another API origin/base.
{ provide: API_BASE_URL, useValue: '/api' }
```

Studio services should inject `HttpClient` and `API_BASE_URL` and use normal API requests. They must not read storage, attach their own bearer tokens or set `withCredentials`. The interceptor attaches `Authorization: Bearer <JWT>` only to the exact configured API origin/path boundary; it excludes login/register POSTs and never sends credentials to image assets, unrelated origins or prefix-lookalike paths. An absolute API base requires server-side CORS configuration; use the existing same-origin reverse proxy by default.

For disposable backend verification on another port, create a temporary proxy config outside the committed configuration and run `npm start -- --proxy-config <temporary-config> --port <preview-port>`. Keep `/api` as the frontend base and point the proxy target at that backend. No source or backend authentication changes are needed.

`AuthService` exposes:

- Read-only Signals: `account`, `authenticated`, `loading`, `sessionNotice`.
- `login(LoginRequest)` / `register(RegisterRequest)`: `Observable<Account>`; store the returned session.
- `ensureSession()`: `Observable<boolean>`; validate stored sessions through `/auth/me`, sharing concurrent reads. Guards invoke this before Studio entry; restoration is guard-driven, not an application-wide bootstrap request.
- `refreshAccount()`: `Observable<Account>` for explicitly refreshing account information.
- `logout()`: clear client state/storage and replace navigation with `/login`.
- `getAccessToken()`, `isApiUrl()` and `invalidateSession(expectedToken?)`: infrastructure helpers; Studio CRUD should not need them.

Protected API `401`s invalidate the matching session and redirect active Studio pages to login, preserving a sanitized Studio-only return URL. Old-token failures cannot clear a newer login. `403`, validation/conflict and server errors propagate unchanged for the data service to handle; a forbidden resource is not interpreted as logout. Failed restoration never grants entry; connection failures retain the token and show a retryable verification notice. Late login or account responses cannot restore state after logout. Persistent Studio services should clear writer-specific caches when `account` changes, especially on logout/account switching; that remains owned by the persistence integration.

## JWT storage and expiry policy

- Store only the JWT under `morality.auth.accessToken` in **sessionStorage**. Do not persist passwords or account JSON. Account state is in memory and is obtained from login/register or revalidated `/me` after reload.
- This survives reload within the browsing session but is not a persistent “remember me” login. Independent tabs are not synchronized. If browser storage is unavailable, authentication falls back to memory until reload.
- JavaScript storage is readable by same-origin scripts: XSS can steal a bearer token. Session storage limits persistence, not XSS exposure. Preserve Angular escaping and avoid unsafe HTML/scripts. An HttpOnly-cookie architecture would require a coordinated backend contract change and is not silently introduced here.
- JWT payload decoding checks syntax and `exp` only as an expiry hint; it does **not** verify a signature or grant server authorization. The backend verifies signatures and writer ownership. A restored token must pass `/me`.
- A timer clears idle expired sessions; request/guard token reads also check expiration for delayed background timers. Malformed/expired storage and server-invalidated sessions are cleared with a sign-in notice. There is no silent refresh because the API does not provide one.
- Logout is client-side only. A copied token remains valid at the backend until expiration; no server revocation is claimed.

## Design and accessibility

Figma `get_design_context` and screenshots were successfully inspected for [login node 5:17](https://www.figma.com/design/PXkRMYOjxLtOeDQGCfr4eu?node-id=5-17) and [registration node 5:35](https://www.figma.com/design/PXkRMYOjxLtOeDQGCfr4eu?node-id=5-35). Both designs contain text/form controls, not bitmap/vector assets requiring downloads. Angular templates reuse the existing global tokens, fonts, buttons and form classes; scoped CSS implements the composition. No global CSS was changed.

Associated labels, autocomplete, error descriptions, invalid/busy state, live notices, keyboard-accessible links/buttons and responsive widths are included. No animation was added; existing reduced-motion rules remain intact. Browser checks measured 360px desktop inputs, the registration 760px heading, the expected 56px Cormorant heading and Studio background. Both forms fit at 390px and 320px widths without document overflow. This is a focused manual check, not a complete accessibility audit or automated pixel-diff certification.

## Verification executed

Locked versions installed: Angular core 22.3.2, Angular build 22.3.0, TypeScript 6.0.3, Vitest 5.1.2. Manifests and lockfile unchanged.

From `frontend/`:

| Check                                            | Result                                           |
| ------------------------------------------------ | ------------------------------------------------ |
| `npm ci --no-audit --no-fund`                    | Passed, installed existing lockfile dependencies |
| Baseline `npm test -- --watch=false`             | 61 tests / 15 files passed                       |
| `npm run build`                                  | Passed production build; no budget warnings      |
| `npm test -- --watch=false` after implementation | 127 tests / 21 files passed                      |
| `npx tsc --noEmit --project tsconfig.app.json`   | Passed                                           |
| `npx tsc --noEmit --project tsconfig.spec.json`  | Passed                                           |
| Prettier on changed/new frontend files           | Passed                                           |
| `git diff --check`                               | Passed (only Git's Windows line-ending notices)  |

The 66 additional tests cover service state/DTOs/storage/expiry/races, interceptor boundaries and HTTP errors, guard/return URL behavior, component validation/loading/errors/cancellation, shell account/logout, and actual route/service/interceptor composition. Test HTTP responses are mocked; the following browser checks separately exercised the running backend via the development proxy:

- Anonymous `/studio/experiences/new` redirects to login with a return destination.
- Invalid credentials return 401 and a safe readable error; empty form errors are associated with inputs.
- Writer registration succeeds, shows current account and returns to the protected deep link. One test writer `auth-ui.20261204.1615@example.invalid` was created and remains in the running database; no Studio content was created or deleted.
- Reload sends bearer-authenticated `/api/auth/me`, returns 200 and restores the account.
- A deliberately tampered signature is rejected by `/me` with 401; token/account are cleared and login shows the invalid-session notice.
- Valid login succeeds with the registered writer; Sign out clears browser storage and returns to login.
- Both auth pages were checked at desktop and small widths, including keyboard tab navigation. Timer expiration, network failure, 400/409/403 paths and delayed-response races are covered by unit tests rather than a changed backend.

No backend test suite, disposable database build or full Docker deployment was run for this frontend change. Studio remains mock-backed in this branch: authentication does not itself replace Studio persistence. No refresh/revocation/reset endpoints were invented.

## Oral-presentation summary

Standalone components declare their own form/router dependencies. Reactive FormGroups hold values and validation; the group validator compares password controls. Dependency injection shares one HttpClient-backed service. Writable private Signals expose read-only account/loading state to the shell. A functional interceptor adds scoped bearer authentication, while functional parent/child guards control navigation and preserve safe deep links. Backend authorization still protects every actual request. HTTP testing verifies contracts without needing a database, and router integration tests verify that the pieces work together.

Suggested commit message: `feat(auth): add writer authentication UI and guarded Studio sessions`
