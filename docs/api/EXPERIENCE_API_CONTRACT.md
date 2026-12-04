# MORALITY writer Experience API contract

Implementation branch: `feature/api-alignment`. This is the backend contract for the frontend integration agent. It supersedes the proposed `/api/studio/experiences` routes in the [Studio handoff](../../frontend/src/app/features/studio/HANDOFF.md): the implemented base is **`/api/experiences`**.

**Combined Wave 2 integration:** on `integration/wave-2`, the story-builder Scene persistence is connected to the management response mappings. Experience and Chapter `sceneCount` values are now non-null numbers derived from actual rows, including zero for empty sets. The standalone alignment commit historically returned null before this wiring; section 9 records the distinction.

## 1. Scope and conventions

- Development backend origin: `http://localhost:8080`. Paths below are relative to that origin; use the application's same-origin/proxy configuration when integrating Angular.
- JSON requests: `Content-Type: application/json`. Successful bodies: `application/json`. Deletions return `204` without a body.
- IDs are UUID strings, not fixture slugs. Timestamps are ISO 8601 UTC instants; clients must not depend on a fixed number of fractional digits.
- Collections are flat JSON arrays, possibly `[]`; there is no pagination, search query contract or collection envelope in this version.
- All Experience, Chapter and Character endpoints below require JWT bearer authentication **and experience ownership**. These are writer management endpoints, not a public catalogue.
- This alignment alone adds no narrative engine, public catalogue, playback/session creation, publication workflow or published snapshot/versioning. The combined Wave 2 branch also includes the separately documented [story-builder and media API](./STORY_BUILDER_API_CONTRACT.md), including Scene persistence and asset upload.
- Swagger UI: `/swagger` (redirects to Swagger UI); OpenAPI JSON: `/api-docs`.

## 2. Authentication and authorization

Use the existing authentication API to obtain a token:

```http
POST /api/auth/login
Content-Type: application/json
```

```json
{"email":"writer@example.com","password":"example-password"}
```

Successful `200` response (token text is illustrative):

```json
{
  "accessToken": "<signed JWT>",
  "tokenType": "Bearer",
  "expiresIn": 3600,
  "user": {
    "id": "10000000-0000-0000-0000-000000000001",
    "email": "writer@example.com",
    "displayName": "Alex",
    "role": "WRITER"
  }
}
```

Send `Authorization: Bearer <accessToken>` on **every** management request. Authentication is stateless and header-based, not a cookie login. There is no refresh-token endpoint in this contract. Token lifetime comes from `expiresIn`, not a frontend hardcoded value.

Related existing endpoints:

| Endpoint | Access / success | Request / constraints | Failures |
| --- | --- | --- | --- |
| `POST /api/auth/register` | Public; `201` authentication response above | `{ "email": "writer@example.com", "displayName": "Alex", "password": "example-password" }`; email required, valid email, max 254; displayName required, nonblank, max 80; password required, 8–128 characters | `400` invalid input; `409` email registered |
| `POST /api/auth/login` | Public; `200` authentication response | Email required, valid, max 254; password required, max 128 | `400` invalid input; `401` invalid credentials |
| `GET /api/auth/me` | Bearer required; `200` `user` object above | No body | `401` missing/invalid/expired token or unavailable account |

Registration/login normalize email by stripping surrounding whitespace and lowercasing. Registration always assigns `WRITER`; clients cannot select an account role. A Character's narrative `role` is unrelated to this account role.

Authorization rules:

1. Writer list returns only experiences owned by the authenticated account.
2. New experiences take their owner from authentication, never from the request body. Ownership is immutable through this API.
3. All item and nested operations check the parent Experience's owner. An existing experience owned by another writer returns `403`; a missing experience returns `404`.
4. A chapter/character ID under the wrong **owned** experience returns `404`, even if that child exists under another experience. Reorder IDs must match the complete chapter set of the owned parent or return `400`.
5. Missing/invalid/expired bearer tokens return `401` before domain operations. No client-side guard replaces these checks.

## 3. Persistent fields and request validation

### Experience request

Used by both create and update:

```json
{
  "title": "The last crossing",
  "description": "A story about loyalty and responsibility.",
  "summary": "One crossing forces a choice between justice and loyalty.",
  "theme": "Justice & loyalty",
  "estimatedMinutes": 25
}
```

| Field | API validation | Creation / update semantics |
| --- | --- | --- |
| `title` | Required nonblank string, max 160; surrounding whitespace stripped | Replaced on every `PUT`; required even when changing only metadata |
| `description` | Optional/nullable string, max 10000; empty string allowed | Replaced on `PUT`; omitted/null clears it, preserving existing API behavior |
| `summary` | Optional/nullable; when supplied, trimmed length 10–280 | Nullable for legacy records/clients; omitted/null on `PUT` preserves existing value |
| `theme` | Optional/nullable; when supplied, trimmed length 3–80 | Free text philosophical theme, not a closed enum; omitted/null on `PUT` preserves existing value |
| `estimatedMinutes` | Optional/nullable whole number, 1–240 | Author's estimate, not measured runtime; omitted/null on `PUT` preserves existing value |
| `status` | Optional `DRAFT` or `PUBLISHED` enum, uppercase | Normally omit. `DRAFT` is accepted for compatibility but does not perform a transition. Requesting `PUBLISHED` returns `409`; publishing is unavailable |

Legacy `{"title":"Existing client","description":"Still supported"}` requests remain valid. Missing metadata is **not** synthesized from descriptions or fictional duration values. Empty or whitespace-only summary/theme is invalid, not a clear operation. There is no metadata-clear operation for the newly added nullable fields in this version.

Read-only response fields (`id`, `ownerId`, timestamps, counts) must not be sent as mutable data. Only declared request fields can affect persistent state; owner/count values supplied by clients never assign ownership or stored counts.

### Experience response

The same flat DTO is returned by create, get, update and each list element:

```json
{
  "id": "20000000-0000-0000-0000-000000000001",
  "title": "The last crossing",
  "description": "A story about loyalty and responsibility.",
  "ownerId": "10000000-0000-0000-0000-000000000001",
  "createdAt": "2026-12-04T16:00:00Z",
  "updatedAt": "2026-12-04T16:05:00Z",
  "summary": "One crossing forces a choice between justice and loyalty.",
  "theme": "Justice & loyalty",
  "estimatedMinutes": 25,
  "status": "DRAFT",
  "chapterCount": 2,
  "characterCount": 1,
  "sceneCount": 0
}
```

`chapterCount`, `characterCount` and `sceneCount` are read-only counts of actual related records, not persisted client estimates. On the combined Wave 2 branch, `sceneCount` is computed through the scene's Chapter and Experience relationships, with numeric zero only when no matching scenes exist. Counts do not replace backend deletion/reference checks. No manually maintained scene-count column exists. A client interoperating with the earlier standalone alignment API must still treat its historical null as unavailable, never silently as zero.

`createdAt` and `updatedAt` describe Experience persistence events. Do not treat `updatedAt` as an aggregate revision or optimistic concurrency token; this API does not expose ETags/revision preconditions. Refetch after nested mutations when assembling a workspace.

### Lifecycle semantics

- New experiences are persisted as `DRAFT`.
- Previously existing experiences are backfilled to `DRAFT`; no old record is automatically made public.
- `PUBLISHED` is a reserved persisted/read enum for a future real publication lifecycle. Its presence in the schema does **not** mean publication is implemented.
- Metadata writes do not publish or unpublish. A `PUBLISHED` status request is rejected with `409`, not silently ignored or treated as successful publication. `DRAFT` in a metadata request does not demote a persisted published record.
- There is no `/publish` or `/unpublish` endpoint, publication validation, public visibility toggle, snapshotting or player readiness guarantee. Keep publishing controls unavailable in the frontend.
- These management endpoints do not enforce an immutable published snapshot model; that policy belongs to the future publication/versioning feature. They remain private, ownership-protected management operations.

### Chapter request and response

Create/update request:

```json
{"title":"The arrival","description":"The ferryman offers a bargain.","position":1}
```

| Field | Validation / semantics |
| --- | --- |
| `title` | Required nonblank string, max 160; surrounding whitespace stripped |
| `description` | Optional/nullable string, max 10000; omitted/null on update clears it |
| `position` | Required positive 32-bit integer; unique within its parent Experience; gaps allowed |

Response:

```json
{
  "id": "30000000-0000-0000-0000-000000000001",
  "experienceId": "20000000-0000-0000-0000-000000000001",
  "title": "The arrival",
  "description": "The ferryman offers a bargain.",
  "position": 1,
  "sceneCount": 0
}
```

`sceneCount` counts actual scenes belonging to this Chapter on the combined Wave 2 branch. Neither chapter CRUD nor reorder changes scene graph links. A chapter cannot be moved to another Experience through metadata updates.

### Character request and response

Create/update request:

```json
{"name":"Mira","description":"The ferryman's apprentice.","role":"PROTAGONIST"}
```

| Field | Validation / semantics |
| --- | --- |
| `name` | Required nonblank string, max 120; surrounding whitespace stripped |
| `description` | Optional/nullable string, max 10000; omitted/null on update clears it |
| `role` | Optional enum: `PROTAGONIST`, `SUPPORTING`, `ANTAGONIST` only; uppercase and case-sensitive. Omitted/null creates `SUPPORTING`; omitted/null on update preserves existing role |

Response:

```json
{
  "id": "40000000-0000-0000-0000-000000000001",
  "experienceId": "20000000-0000-0000-0000-000000000001",
  "name": "Mira",
  "description": "The ferryman's apprentice.",
  "role": "PROTAGONIST"
}
```

Existing Character rows receive `SUPPORTING` as an explicit compatibility default matching the Studio form's default, not an inferred narrative classification. Writers can correct this role. The role is persisted as text, not an enum ordinal. A Character cannot be moved to another Experience through this API.

## 4. Endpoint catalogue

For the tables below, `{experienceId}`, `{id}` and `{chapterId}` are UUIDs. All endpoints inherit `400` malformed JSON/UUID or invalid body, `401` authentication failure and `403` ownership failure where applicable. `404` covers missing parent/item; list endpoints under a missing parent also return `404`, not `[]`.

### Experiences

| Method / endpoint | Body | Success | Other domain failures |
| --- | --- | --- | --- |
| `GET /api/experiences` | None | `200` array of Experience responses; own records only; `updatedAt` descending then ID ascending | No item `404`; empty writer list is `[]` |
| `POST /api/experiences` | Experience request | `201` Experience response; `Location: /api/experiences/{id}` | `409` publication request or persistence conflict |
| `GET /api/experiences/{id}` | None | `200` Experience response | `404` missing Experience |
| `PUT /api/experiences/{id}` | Experience request | `200` Experience response | `404` missing; `409` publication request or persistence conflict |
| `DELETE /api/experiences/{id}` | None | `204`, empty body | `404` missing; `409` Experience still has chapters/characters or database-dependent records |

List example:

```http
GET /api/experiences
Authorization: Bearer <accessToken>
```

```json
[
  {
    "id":"20000000-0000-0000-0000-000000000001",
    "title":"The last crossing",
    "description":null,
    "ownerId":"10000000-0000-0000-0000-000000000001",
    "createdAt":"2026-12-04T16:00:00Z",
    "updatedAt":"2026-12-04T16:00:00Z",
    "summary":null,
    "theme":null,
    "estimatedMinutes":null,
    "status":"DRAFT",
    "chapterCount":0,
    "characterCount":0,
    "sceneCount":0
  }
]
```

Create using the complete Experience request in section 3. Get the returned `Location` to reload the persisted DTO. Update example preserving omitted new metadata:

```http
PUT /api/experiences/20000000-0000-0000-0000-000000000001
Authorization: Bearer <accessToken>
Content-Type: application/json
```

```json
{"title":"The final crossing","description":"Revised long description."}
```

The `200` response has the new title/description, unchanged owner/status and preserved summary/theme/estimatedMinutes. Delete example:

```http
DELETE /api/experiences/20000000-0000-0000-0000-000000000001
Authorization: Bearer <accessToken>
```

Returns `204` only when dependencies permit. Deletion does not cascade-delete chapters, characters or account data; explicitly delete owned children first. No persistent volume reset is involved.

### Chapters

Base: `/api/experiences/{experienceId}/chapters`.

| Method / endpoint | Body | Success | Other domain failures |
| --- | --- | --- | --- |
| `GET {base}` | None | `200` Chapter response array, ascending `position` | `404` missing parent |
| `POST {base}` | Chapter request | `201` Chapter response; `Location: {base}/{id}` | `404` parent; `409` occupied position or persistence conflict |
| `GET {base}/{id}` | None | `200` Chapter response | `404` parent or child not in parent |
| `PUT {base}/{id}` | Chapter request | `200` Chapter response | `404` parent/child; `409` occupied position or persistence conflict |
| `DELETE {base}/{id}` | None | `204`, empty body | `404` parent/child; `409` dependent database references |
| `PUT {base}/reorder` | Reorder request below | `200` all Chapter responses in their new order | `400` non-permutation; `404` parent; `409` persistence/concurrent-write conflict |

Create/update use section 3's chapter JSON; update must include `position` even when only the title changes. `GET {base}` wraps those response objects in an array; `GET {base}/{id}` returns one object. `DELETE {base}/{id}` has no body and returns no DTO. Individual create/update/delete do not renumber other chapters; gaps are legal. To swap occupied positions, use reorder, not sequential individual PUTs.

#### Atomic chapter reorder

```http
PUT /api/experiences/20000000-0000-0000-0000-000000000001/chapters/reorder
Authorization: Bearer <accessToken>
Content-Type: application/json
```

```json
{
  "chapterIds": [
    "30000000-0000-0000-0000-000000000002",
    "30000000-0000-0000-0000-000000000001"
  ]
}
```

Successful `200` body:

```json
[
  {
    "id":"30000000-0000-0000-0000-000000000002",
    "experienceId":"20000000-0000-0000-0000-000000000001",
    "title":"The bargain",
    "description":null,
    "position":1,
    "sceneCount":0
  },
  {
    "id":"30000000-0000-0000-0000-000000000001",
    "experienceId":"20000000-0000-0000-0000-000000000001",
    "title":"The arrival",
    "description":"The ferryman offers a bargain.",
    "position":2,
    "sceneCount":0
  }
]
```

- `chapterIds` is required and non-null; each element must be a non-null UUID.
- Send every current chapter of this Experience **exactly once**, in desired order. Duplicates, foreign/unknown IDs, omissions and stale membership lists return `400` without committed changes.
- `[]` is valid only for an Experience currently containing no chapters; returns `[]`.
- Positions become contiguous `1..N`; titles, descriptions, identities and parent links are preserved.
- Validation and both position-write stages share one database transaction; failure rolls the entire reorder back, including temporary positions. The existing immediate uniqueness constraint remains active and swaps do not require deleting/recreating chapters.
- The first, uncommitted write stage temporarily uses negative positions. Keep the unique constraint; do not add an immediate database `CHECK (chapter_position > 0)` without redesigning that staging strategy. HTTP create/edit requests still require positive positions, and successful reorders commit only `1..N`.
- Chapter mutations for a parent serialize with a parent pessimistic lock. This protects against create/update/delete races through these service operations. It is not an ETag-based stale-order check: two valid reorder requests with unchanged membership can both succeed sequentially; the last completed order wins.
- On `400` stale membership or `409`, reload the chapter list, preserve the user's intended action where possible and offer retry. Do not emulate reorder using multiple HTTP calls.

### Characters

Base: `/api/experiences/{experienceId}/characters`.

| Method / endpoint | Body | Success | Other domain failures |
| --- | --- | --- | --- |
| `GET {base}` | None | `200` Character response array, name ascending then ID ascending | `404` missing parent |
| `POST {base}` | Character request | `201` Character response; `Location: {base}/{id}` | `404` parent; `409` parent/persistence conflict |
| `GET {base}/{id}` | None | `200` Character response | `404` parent or child not in parent |
| `PUT {base}/{id}` | Character request | `200` Character response | `404` parent/child; persistence constraints can return `409` |
| `DELETE {base}/{id}` | None | `204`, empty body | `404` parent/child; `409` dependent database references |

Create/update use section 3's character JSON; list returns an array of those response objects, item GET returns one. Update requires `name`; it replaces description and changes role only when non-null. Delete requires no body and returns no DTO. Character names need not be unique.

## 5. Error responses

Do not parse exception messages or depend on localized validation wording. Use HTTP status first and the documented shape below; display approved user-facing text in the frontend adapter. SQL statements, credentials and rejected sensitive values are not returned.

### Domain API errors: `application/problem+json`

`400`, `404` and `409` from Experience/Chapter/Character controllers use Spring `ProblemDetail`. `type`, `title`, `status`, `detail` and request `instance` identify the failure; field validation additionally supplies `fieldErrors`.

Validation example (`400`):

```json
{
  "type":"about:blank",
  "title":"Bad Request",
  "status":400,
  "detail":"Invalid request fields",
  "instance":"/api/experiences",
  "fieldErrors":{"title":"must not be blank"}
}
```

Malformed JSON, invalid enum/integer values and malformed UUIDs return `400` without guaranteed `fieldErrors`, for example:

```json
{
  "type":"about:blank",
  "title":"Bad Request",
  "status":400,
  "detail":"A valid JSON body and UUID path parameters are required",
  "instance":"/api/experiences"
}
```

Missing Experience (`404`):

```json
{
  "type":"about:blank",
  "title":"Not Found",
  "status":404,
  "detail":"Experience not found",
  "instance":"/api/experiences/20000000-0000-0000-0000-000000000099"
}
```

Conflict example (`409`):

```json
{
  "type":"about:blank",
  "title":"Conflict",
  "status":409,
  "detail":"The change conflicts with existing content. Check chapter positions and dependent records.",
  "instance":"/api/experiences/20000000-0000-0000-0000-000000000001/chapters"
}
```

Business conflicts can have a more specific `detail` (occupied chapter position, nonempty Experience, publication unavailable). The frontend must not require a particular English sentence for branching.

### Authentication/authorization errors: `application/json`

`401` management response includes `WWW-Authenticate: Bearer`:

```json
{"status":401,"code":"UNAUTHORIZED","message":"A valid bearer token is required","fieldErrors":{}}
```

`403` ownership response:

```json
{"status":403,"code":"FORBIDDEN","message":"Access denied","fieldErrors":{}}
```

Authentication endpoints also use `ApiError` (`status`, `code`, `message`, `fieldErrors`) rather than domain `ProblemDetail` for their input/credential/conflict errors. Normalize both shapes in the integration adapter; do not assume all errors have `message` or all have `detail`.

## 6. Frontend mapping and integration gaps

### Studio models

Source: [Studio models](../../frontend/src/app/features/studio/models/studio.models.ts). Existing Angular files are not changed by this backend task.

| Studio field / operation | Backend mapping | Integration responsibility |
| --- | --- | --- |
| Experience `id`, `title`, `description`, `summary`, `theme`, `estimatedMinutes`, `updatedAt` | Same names | Metadata can be null for legacy records; do not invent persisted content. Optional descriptions can be normalized to empty strings for text controls |
| `status: 'draft' \| 'published'` | Uppercase `DRAFT` / `PUBLISHED` | Explicit enum mapping on read; do not send status in metadata forms |
| `chapterCount`, `characterCount` | Same names, derived from actual records | Display returned totals/refetch after mutations |
| Experience/Chapter `sceneCount: number` | Actual database-derived count on combined Wave 2; earlier standalone alignment returned null | Display the actual count; retain explicit unavailable handling if interoperating with the historical standalone API |
| `StudioExperience.chapters` | Separate `GET /api/experiences/{id}/chapters` | Compose workspace from metadata plus child lists; backend detail is not a nested aggregate |
| `StudioExperience.characters` | Separate `GET /api/experiences/{id}/characters` | Same composition rule |
| Chapter `id`, `title`, `description`, `position` | Same names; response also has `experienceId` | Preserve current position on edit; choose unused positive position on create (e.g. current max + 1), then handle `409` by refetching |
| `CharacterInput.role` lowercase enum | Uppercase `PROTAGONIST` / `SUPPORTING` / `ANTAGONIST` | Map both directions explicitly; never confuse with account `WRITER` role |
| `reorderChapters(experienceId, chapterIds)` | `PUT .../chapters/reorder`, **not** `/order` | Body `{chapterIds}`; returns Chapter array, not StudioExperience; refetch/compose aggregate |
| Studio create/update/delete methods return `StudioExperience` | Backend returns individual DTOs or `204` | Adapter composes/reloads; do not assume a delete response has JSON |

Studio currently validates more narrowly than the compatibility API: Experience title 3–120, description max 5000; Chapter title 3–120, description max 1000; Character name 2–80, description required 10–2000. These frontend rules may remain as product-form constraints. Existing backend data accepted under wider historic limits must not be truncated during reads or silently overwritten. Summary/theme/duration are optional in the backend only to preserve existing records/requests; Studio can continue requiring them for new form submissions.

The current `ExperienceInput` requires non-null summary/theme/duration while legacy backend rows may lack them. Surface missing values as incomplete metadata and ask the writer to supply them on edit; a form's unsaved default duration is not evidence of an existing persisted estimate. The frontend agent should report/update incompatible types and empty-state behavior, not manufacture persisted values.

### Public models

Source: [public Experience model](../../frontend/src/app/features/experiences/experience.ts) and [public integration notes](../../frontend/src/app/features/experiences/INTEGRATION.md).

| Public field | Backend candidate / limitation |
| --- | --- |
| `id`, `title` | Same names, but backend IDs are UUIDs rather than fixture slugs |
| `subtitle` | `summary` is the short-summary candidate; nullable legacy values need a UI fallback, not invented stored text |
| `description` | `description`, nullable |
| `durationMinutes` | `estimatedMinutes`, nullable; estimate, not measured duration |
| `chapters` | Derived `chapterCount` |
| `themes: ExperienceTheme[]` | Backend `theme` is **one free-text** string, not the public closed enum array; requires an explicit future taxonomy/display decision, not an unchecked cast |
| `synopsis`, `question` | No dedicated persistent API field/structured contract |
| `image`, `imageAlt`, `contentNote`, `featured` | No corresponding fields/asset contract in this alignment |

**The private writer list must not be used as a public published catalogue.** There is no unauthenticated published-only list/detail API here. Public fixtures and disabled playback cannot be replaced completely by this contract; public catalogue, publication, taxonomy/media and start-session contracts remain separate work.

## 7. Database migration and preservation

The repository currently uses Hibernate `spring.jpa.hibernate.ddl-auto=update`, not an installed Flyway/Liquibase runner. The checked-in SQL migration is **manual**, despite its versioned filename:

[V002__align_experience_metadata.sql](../../backend/src/main/resources/db/migration/manual/V002__align_experience_metadata.sql).

For an existing PostgreSQL database:

1. Take a backup/snapshot and stop application writers before applying schema changes. Never remove/reset the persistent database volume.
2. Apply the SQL with the database's normal administration tooling before starting the aligned application. Use a transaction/stop-on-error execution; the script is intended to be safe to rerun.
3. Restart the backend and verify retained row counts, IDs, relationships and owner-scoped reads. Verify null legacy metadata and default lifecycle/roles before enabling the HTTP adapter.

Implications:

- Add nullable `experiences.summary` (280), `theme` (80), `estimated_minutes` (integer). Existing descriptions/titles are retained; no invented summaries/themes/durations are backfilled.
- Add persisted string `experiences.status`, default/backfill `DRAFT`, and Character string `role`, default/backfill `SUPPORTING`; no automatic publication occurs.
- Existing IDs, owners, timestamps, chapter positions, chapter/character parent links and record contents are preserved. There is no table/record recreation or cascade deletion.
- No scene count column is added; counts are not supplied by clients. Existing chapter uniqueness remains in force.
- Entity column defaults also support additive Hibernate update in local development, but reviewed explicit SQL is the controlled existing-database deployment path. Do not assume merely placing SQL under resources executes it.
- Old clients remain usable through optional added fields and preserved routes/DTO keys. Avoid running old and new writers concurrently during schema/deployment changes. Rolling back code is safer than dropping populated columns; no destructive down migration is included.

## 8. Integration acceptance checklist

- Obtain a real JWT, then load the writer-only list and compose workspace metadata/chapters/characters.
- Verify create/edit/reload retains summary, theme, duration and role; legacy omissions preserve newly stored fields/roles.
- Handle uppercase API enums, nullable legacy metadata and actual scene counts explicitly; do not synthesize counts from fixture data.
- Use single-request atomic reorder and handle invalid/stale membership plus position conflicts.
- Preserve form values after failed saves; normalize both error shapes and `204` deletion responses.
- Verify foreign-owner operations fail and wrong-parent child routes cannot access/mutate children.
- Keep publication and playback unavailable; do not invent missing public endpoints or narrative readiness.

Backend validation execution and environment-specific migration results belong to the implementation handoff; this contract describes behavior and does not claim that a persistent deployment was migrated.

## 9. Scene integration status

**Historical standalone alignment commit:** returned `sceneCount: null` and had no Scene dependency. This remains the correct description of that independent source commit, not the combined branch.

**Implemented on combined `integration/wave-2`:** `ExperienceService` and `ChapterService` use the story-builder repository's `countByChapter_Experience_Id(UUID)` and `countByChapter_Id(UUID)`. Scene membership follows `scenes.chapter_id -> chapters.experience_id`. Every list, detail, create and update mapping includes actual counts; chapter reorder responses use the same mapping. Existing ownership gates execute before the queries. Counts are not persisted separately.

HTTP regression coverage exercises empty/new records, scene creation, movement between Chapters of the same Experience, deletion, metadata update responses, chapter reorder responses and owner/parent isolation. Actual executed test results are recorded in the [Wave 2 test report](../reports/WAVE_2_TEST_REPORT.md), not inferred from this contract. Production PostgreSQL/deployment verification remains a separate requirement.
