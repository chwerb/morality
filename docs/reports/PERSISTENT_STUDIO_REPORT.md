# Persistent Studio integration and verification

Branch: `feature/persistent-studio`. Date: 2026-12-04.

## Canonical dependencies and integration order

- **Agent 1 authentication:** commit [`5f235ea344a54c4f2acbf31dbeb8c8c81d5b3a06`](https://github.com/chwerb/morality/commit/5f235ea344a54c4f2acbf31dbeb8c8c81d5b3a06), `feature/auth-ui`, is the branch's ancestor. Approved auth files were initially copied for joint verification, then reconciled by fast-forwarding to the canonical published commit. The subsequent Studio commit does not redefine services, guards, interceptors, providers, routes or the account shell. Shared test changes remove obsolete fixture assumptions and exercise actual authenticated HTTP.
- **Agent 2 API:** requires [`38733d33579fa1e58e0de59fd8956605c0f6ea79`](https://github.com/chwerb/morality/commit/38733d33579fa1e58e0de59fd8956605c0f6ea79), `feature/api-alignment`, and its reviewed additive migration. The [finalized contract](https://github.com/chwerb/morality/blob/38733d33579fa1e58e0de59fd8956605c0f6ea79/docs/api/EXPERIENCE_API_CONTRACT.md) is authoritative. Backend changes are deliberately not duplicated here. The baseline backend in this branch does not implement added metadata/counts/reorder; combine/deploy alignment before enabling this frontend against the shared server.
- **Scene counts:** alignment returns null for Experience/Chapter counts. The coordinator owns actual Scene repository wiring after story-builder integration. This UI supports both null and numeric counts; zero is valid only when returned as a real count.
- API configuration comes from canonical [API_BASE_URL](../../frontend/src/app/core/auth/auth.config.ts), default `/api`. Development uses the canonical [proxy](../../frontend/proxy.conf.json), production the existing Nginx proxy. No cookies, owner IDs, hardcoded JWTs or application authorization bypasses are introduced.

## Implementation

[HttpStudioDataService](../../frontend/src/app/features/studio/services/http-studio-data.ts) implements the existing [StudioRepository](../../frontend/src/app/features/studio/models/studio.models.ts), preserving routes, forms and component interfaces.

| Behavior          | Real REST mapping                                                                                    |
| ----------------- | ---------------------------------------------------------------------------------------------------- |
| Writer dashboard  | `GET /api/experiences`; total/draft/published statistics derive from API records                     |
| Create experience | `POST /api/experiences`; allowlisted metadata, never owner/status/count assignment                   |
| View workspace    | `GET /api/experiences/{uuid}` plus `/chapters` and `/characters`, composed from flat responses       |
| Edit experience   | `PUT /api/experiences/{uuid}`, then fresh aggregate read                                             |
| Delete experience | `DELETE /api/experiences/{uuid}`, 204; empty-only, never cascading                                   |
| Create chapter    | Read current children, POST with `max(position)+1`; position gaps remain safe                        |
| Edit chapter      | GET current child, PUT preserving its position                                                       |
| Delete chapter    | Scoped DELETE, then fresh aggregate read; server reference checks remain authoritative               |
| Atomic reorder    | One `PUT /api/experiences/{uuid}/chapters/reorder`, `{chapterIds}`; never sequential position PUTs   |
| Character CRUD    | Scoped GET/POST/PUT/DELETE `/api/experiences/{uuid}/characters[/{uuid}]`; persistent narrative roles |

Server UUIDs are opaque safely encoded path strings; fixture slugs remain test-only. Uppercase lifecycle/role enums map to existing lowercase UI types. Nullable summary/theme/description become empty text controls, not invented persisted content. Unknown duration stays unset and required on edit; unknown role stays unselected. Scene counts display â€œNot availableâ€/â€œScenes unavailableâ€, not zero.

Existing reactive forms, validation, signals, navigation, filters and dark styling remain. Native confirmation dialogs provide safe initial focus, restoration, Escape/cancel handling and busy-state duplicate protection for all deletes. Positive scene counts disable chapter removal; null does not bypass backend constraints.

### Errors and persistence

- Loading, empty, validation, action-error and retry states are retained. Failed writes preserve entered values; no backend error becomes mock data or a false empty success.
- [Error normalization](../../frontend/src/app/features/studio/services/studio-error.ts) accepts ApiError `message`, ProblemDetail `detail` and fieldErrors. It covers network/400/401/403/404/409 and hides internal 5xx payloads.
- Agent 1's interceptor supplies bearer credentials only within the configured API boundary. Protected 401 clears the matching session and redirects Studio to sign-in. 403/conflicts do not log out the writer.
- Child writes refetch the aggregate so counts/order/timestamps come from the server. A successful write followed by a failed read explicitly says it was saved and offers a read retry, hiding the save form to prevent duplicate POSTs. A successful creation with an incompatible response also acknowledges the saved record and shows only collection navigation, not another POST or reset-to-new retry.
- Chapter conflicts offer reload; stale route response handlers are cancelled. Backend ownership checks are never replaced by client filtering.
- Demonstration persistence moved into [services/testing/](../../frontend/src/app/features/studio/services/testing/), explicitly injected in tests. Production always resolves HTTP.

## Executed Angular checks

`npm ci --no-audit --no-fund` installed the existing lockfile; manifests/versions unchanged. Installed Angular 22.3.2, CLI 22.3.0, TypeScript 6.0.3, Vitest 5.1.2.

| Command from frontend                           | Result                                                                     |
| ----------------------------------------------- | -------------------------------------------------------------------------- |
| `npm run build`                                 | Passed production; initial 324.97 kB, no budget warnings                   |
| `npm test -- --watch=false`                     | **164 passed / 24 files**, after canonical auth integration and Escape fix |
| `npx tsc --noEmit --project tsconfig.app.json`  | Passed                                                                     |
| `npx tsc --noEmit --project tsconfig.spec.json` | Passed                                                                     |
| Scoped Prettier and `git diff --check`          | Passed                                                                     |

Service tests cover CRUD, flat composition, enums/nulls, metadata allowlists, chapter gaps/current positions, single-request reorder, 204 deletes, incompatible servers, configurable base URL, status codes and saved-write/failed-read handling. Component tests cover real HttpClient loading/counts/errors/retry, retained values, navigation, confirmations, failed deletes, keyboard/busy behavior and stale responses. Auth integration exercises canonical guards/interceptor with actual Studio HTTP, not an application auth bypass.

## PostgreSQL verification actually executed

Target: isolated aligned Spring Boot **127.0.0.1:8082**, PostgreSQL **17.12**, **127.0.0.1:55432/alignment_live**, schema **public**, container `morality-api-alignment-test-badbf84b`. `alignment_test` is a separate automated-test database, not this live target. Shared 8080/4200 and persistent volumes were untouched.

Angular **127.0.0.1:4303**, with an ignored temporary proxy to 8082, was exercised through the browser: registration/guarded entry, initial empty dashboard, experience create/view/edit, chapter create/edit/atomic swap, character create/name/role edit, dashboard statistics, nonempty-delete conflict and confirmation cancellation. Full browser reloads retained UUID resources, edited metadata, order and roles while authentication restored through `/auth/me`.

Direct PostgreSQL reads later confirmed the original browser-created data survived the interrupted session:

```text
Persistent promise verified | Justice and loyalty | 27 | DRAFT
Mara Updated | ANTAGONIST
The final response | chapter_position 1
The arrival | chapter_position 2
```

Separate live REST checks registered two throwaway writers:

| Check                                                 | Observed                                                               |
| ----------------------------------------------------- | ---------------------------------------------------------------------- |
| Experience create/update/fresh GET/writer list        | 201/200; summary/theme/duration persisted                              |
| Chapter create across position gap/update/atomic swap | 201/200; fresh GET retains contiguous ordered positions                |
| Duplicate reorder                                     | 400; subsequent GET confirms unchanged order                           |
| Character create/update/fresh GET                     | 201/200; ANTAGONIST role retained                                      |
| Actual derived totals                                 | 2 chapters, 1 character, sceneCount null                               |
| Other writer isolation                                | Empty list; foreign experience read/update/delete and nested lists 403 |
| Missing UUID and wrong owned-parent child             | 404                                                                    |
| Unauthenticated list                                  | 401                                                                    |
| Invalid metadata                                      | 400                                                                    |
| Nonempty experience deletion                          | 409                                                                    |
| Character/chapter/empty-experience deletes            | 204; deleted experience GET 404 and writer list empty                  |
| Direct PostgreSQL query before cleanup                | Edited metadata, role and chapter order confirmed in actual tables     |

Only this work's verification records were cleaned through authenticated scoped DELETEs. Account rows remain because there is no account-delete API. No database volume was removed; Spring/H2 tests are not presented as PostgreSQL verification.

### Design and verification limits

Figma screenshots `5:60`, `5:114`, `5:181`, `5:253` were retrieved and inspected. Existing Studio/global styles were preserved, without redesign or asset substitutions. Computed workspace widths 390/1440 had no horizontal document overflow. Browser checks confirmed safe modal focus and explicit cancellation. The browser bridge became unavailable on resume: final successful deletions were verified by live REST/component tests, not claimed as additional browser automation. Final component tests cover explicit Escape handling; no full accessibility audit or fresh pixel-perfect comparison is claimed.

Publishing, public catalogue persistence, scene designer, media uploads and journey-history protections are not implemented/verified by this private Studio CRUD task. Keep missing functionality with its owning coordinator; never hide an unaligned backend behind fixtures.

## Oral presentation concepts

Dependency injection selects an HTTP repository without rebuilding the UI. HttpClient/RxJS compose flat resources and cancel stale subscriptions; signals expose asynchronous loading/data/errors. Reactive forms retain input and validate missing legacy metadata. Explicit Input/Output decorators connect forms/dialogs and parent pages. Guards improve navigation and interceptors supply credentials, but the server enforces ownership. PostgreSQLâ€”not Angular memory or browser storageâ€”retains metadata across reloads.

Commit subject: `feat(studio): persist writer workspace through REST API`.
