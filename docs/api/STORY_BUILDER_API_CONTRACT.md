# MORALITY story-builder API contract

## Scope and model

This is the implemented backend contract for a future Angular story graph and scene designer. Writers create narrative content as database records, without modifying application source code. It extends the existing Experience, Chapter and Character management API; the earlier [Studio handoff](../../frontend/src/app/features/studio/HANDOFF.md) contains frontend proposals, not the routes implemented here.

The relationships are:

- An Experience owns Chapters, Characters and MediaAssets.
- A Scene belongs to one Chapter. Its chapter may change only within the same Experience.
- A Scene contains ordered SceneBlocks and, when its type is DECISION, ordered Choices.
- A SceneBlock may reference a Character, a MediaAsset, both, or neither. References must belong to its Experience.
- A Choice belongs to its source decision Scene and optionally points to a destination Scene in the same Experience.
- A non-decision, non-ending Scene may have a default `nextSceneId` connection.
- A separate StoryConfiguration associates an Experience with its start Scene. This avoids changing Experience metadata or overlapping the API alignment work.

Chapter order and graph-node coordinates do **not** define narrative traversal. Connections do. Cycles and converging branches are supported. This foundation does not implement publishing, narrative sessions, historical snapshots, moral contradiction detection, scoring or analytics.

## Authentication and general conventions

Every operation below requires `Authorization: Bearer <accessToken>` and ownership of the Experience in the route. Existing registration/login details are in [AUTHENTICATION.md](../../backend/AUTHENTICATION.md). There is no public graph or public media route.

- IDs are UUID strings. Ownership comes from the authenticated writer, never a request-body owner ID.
- JSON requests use `Content-Type: application/json`. Uploads use multipart form data.
- `POST` creation returns `201`, the created DTO and a relative `Location` header.
- `PUT` replaces all writable fields; it is not a patch. Required fields must be supplied again. Omitted nullable fields are cleared, just like explicit `null`.
- Lists return arrays, including `[]`; there is no pagination in this foundation.
- Scene lists are sorted by UUID, **not** narrative order. Blocks and choices are sorted by ascending position, then UUID. In a graph response, group blocks/choices by `sceneId` before rendering each scene.
- `DELETE` returns `204` without a body.
- Schemas and operations are available at `/api-docs`; Swagger UI is `/swagger`.

## DTOs for Angular

These TypeScript declarations describe the JSON wire format, not JPA entities. Response nullable properties should be treated as `null`/absent defensively; request optional properties may be omitted or sent as `null`.

```ts
type UUID = string;
type SceneType = 'NARRATIVE' | 'DECISION' | 'REVEAL' | 'REFLECTION' | 'ENDING';
type BlockType = 'TITLE' | 'TEXT' | 'DIALOGUE' | 'IMAGE' | 'QUOTE' | 'DIVIDER';
type Alignment = 'LEFT' | 'CENTER' | 'RIGHT';

interface Appearance {
  backgroundColor?: string | null; // Exactly #RRGGBB, case-insensitive hex
  textColor?: string | null;       // Exactly #RRGGBB
  alignment?: Alignment | null;
  fontSize?: number | null;        // Integer, 10..96
  spacing?: number | null;         // Integer, 0..128
}

interface SceneInput {
  chapterId: UUID;
  title: string;                   // Nonblank, max 160; stored stripped
  type: SceneType;
  positionX: number;               // Required, finite, -100000..100000
  positionY: number;               // Required, finite, -100000..100000
  nextSceneId?: UUID | null;
  appearance?: Appearance | null;
}
interface SceneResponse {
  id: UUID;
  experienceId: UUID;
  chapterId: UUID;
  title: string;
  type: SceneType;
  positionX: number;
  positionY: number;
  nextSceneId: UUID | null;
  appearance: Appearance | null;
}

interface BlockInput {
  type: BlockType;
  position: number;                // Required positive integer, unique in scene
  content?: string | null;        // Plain text, max 20000; optional in drafts
  characterId?: UUID | null;
  mediaAssetId?: UUID | null;
  appearance?: Appearance | null;
}
interface BlockResponse {
  id: UUID;
  sceneId: UUID;
  type: BlockType;
  position: number;
  content: string | null;
  characterId: UUID | null;
  mediaAssetId: UUID | null;
  appearance: Appearance | null;
}

interface ChoiceInput {
  label: string;                  // Nonblank, max 500; stored stripped
  position: number;               // Required positive integer, unique in scene
  destinationSceneId?: UUID | null;
}
interface ChoiceResponse {
  id: UUID;
  sceneId: UUID;
  label: string;
  position: number;
  destinationSceneId: UUID | null;
}

interface OrderInput { ids: UUID[]; } // All current IDs exactly once, max 10000
interface StartSceneInput { startSceneId?: UUID | null; }
interface StartSceneResponse { experienceId: UUID; startSceneId: UUID | null; }
interface GraphResponse {
  experienceId: UUID;
  startSceneId: UUID | null;
  scenes: SceneResponse[];
  blocks: BlockResponse[];
  choices: ChoiceResponse[];
}
interface ValidationIssue {
  code: string;
  sceneId: UUID | null;            // Null for a story-wide issue
  relatedId: UUID | null;          // Relevant choice, block or destination
  message: string;
}
interface ValidationResponse { ready: boolean; issues: ValidationIssue[]; }

interface MediaAssetResponse {
  id: UUID;
  experienceId: UUID;
  originalFilename: string;        // Sanitized display/download filename
  contentType: 'image/png' | 'image/jpeg' | 'image/gif';
  size: number;                   // Bytes
  createdAt: string;              // ISO-8601 instant
  contentUrl: string;             // Relative, authenticated download route
}
```

Appearance is a closed allowlist: unsupported properties are rejected, even if the value is null. Raw CSS, arbitrary URLs, HTML and script attributes are not accepted as appearance. Properties are optional and nullable so the future renderer can use its own defaults; no rendering defaults are stored implicitly.

`content`, titles and labels are plain text, not trusted HTML or Markdown. In Angular, use interpolation such as `{{ block.content }}` or text bindings, **not** `[innerHTML]` or `bypassSecurityTrustHtml`. Map supported appearance fields to specific style bindings; do not concatenate them into arbitrary CSS. Type-specific content completeness is not enforced yet: an IMAGE block may exist without media while being edited.

## Endpoints

In this table, `E` means `/api/experiences/{experienceId}`, `S` means `E/scenes/{sceneId}`. All placeholders are UUIDs. `id` is a block, choice or media ID as appropriate.

| Method | Route | Request | Success |
| --- | --- | --- | --- |
| GET | `E/scenes` | — | `200 SceneResponse[]` |
| POST | `E/scenes` | `SceneInput` | `201 SceneResponse` |
| GET | `S` | — | `200 SceneResponse` |
| PUT | `S` | `SceneInput` | `200 SceneResponse` |
| DELETE | `S` | — | `204` |
| GET | `S/blocks` | — | `200 BlockResponse[]` |
| POST | `S/blocks` | `BlockInput` | `201 BlockResponse` |
| GET | `S/blocks/{id}` | — | `200 BlockResponse` |
| PUT | `S/blocks/{id}` | `BlockInput` | `200 BlockResponse` |
| DELETE | `S/blocks/{id}` | — | `204` |
| PUT | `S/blocks/order` | `OrderInput` | `200 BlockResponse[]` in new order |
| GET | `S/choices` | — | `200 ChoiceResponse[]` |
| POST | `S/choices` | `ChoiceInput` | `201 ChoiceResponse` |
| GET | `S/choices/{id}` | — | `200 ChoiceResponse` |
| PUT | `S/choices/{id}` | `ChoiceInput` | `200 ChoiceResponse` |
| DELETE | `S/choices/{id}` | — | `204` |
| PUT | `S/choices/order` | `OrderInput` | `200 ChoiceResponse[]` in new order |
| GET | `E/story-graph` | — | `200 GraphResponse` |
| GET | `E/story-graph/start-scene` | — | `200 StartSceneResponse` |
| PUT | `E/story-graph/start-scene` | `StartSceneInput` | `200 StartSceneResponse` |
| POST | `E/story-graph/validate` | No body | `200 ValidationResponse`, even when not ready |
| GET | `E/media` | — | `200 MediaAssetResponse[]`, upload time then UUID |
| POST | `E/media` | Multipart `file` | `201 MediaAssetResponse` |
| GET | `E/media/{id}` | — | `200 MediaAssetResponse` |
| GET | `E/media/{id}/content` | — | `200` original image bytes, detected image MIME |
| DELETE | `E/media/{id}` | — | `204` |

There is no media metadata update endpoint; upload a replacement as a new asset, update referencing blocks and delete the unused old asset.

## Editing rules, ordering and deletion

Saving drafts does not require a start scene, complete paths, two decision choices or reachable nodes. A decision may have zero or one choice; a choice destination may be null. A narrative/reveal/reflection may have no next scene. Empty text/media blocks are allowed. Readiness is a separate read-only operation.

Structural safety still applies while editing:

- Choices can only be created/updated on DECISION scenes. ENDING and DECISION scenes cannot have a default next connection. Remove all choices before converting a decision to a different type.
- Chapter, next scene, choice destination, character and media references must belong to the route Experience. Missing/foreign references return `404`, without disclosing another Experience's content. A missing/foreign start scene returns `400` instead.
- A child ID cannot be read or changed through another parent scene. Cross-writer operations return `403` after authentication.
- Block and choice positions are positive integers, independently unique within their scene; gaps are allowed. A conflicting position on create/update returns `409`.
- To swap/reorder, send **all** current IDs exactly once to `/order`. Positions are atomically reassigned to `1..n`. Missing, duplicate, foreign or stale IDs return `400` without a partial reorder. An empty list is valid only when the collection is empty. Refetch after a stale reorder failure.
- Scene-level write locking serializes edits/reorders for a scene; database unique constraints also protect position uniqueness. There are no revision/ETag optimistic-concurrency guarantees for stale metadata forms.
- Deleting a block/choice does not renumber siblings. Deleting a Scene removes its own blocks and outgoing choices and clears start configuration if it was the start. External incoming default connections or choices cause `409`; disconnect them explicitly first. A scene's own self-connections do not prevent its deletion.
- Existing Chapter and Character delete endpoints are protected by database references: a chapter containing scenes or a character used by a block returns `409` rather than silently deleting story data. Referenced media similarly returns `409` and retains its bytes.

## Readiness validation

`POST E/story-graph/validate` does not mutate or publish anything. It returns `ready: true` only when no issues remain. Clients should use stable `code` values for navigation, not parse the human message.

| Code | Meaning |
| --- | --- |
| `INVALID_START_SCENE` | Start is missing or not a scene in this graph. |
| `INVALID_CHOICE_SOURCE` | A choice source is outside this graph or not DECISION. |
| `MISSING_CHOICE_DESTINATION` | Draft choice has no destination. |
| `INVALID_CHOICE_DESTINATION` | Destination is outside the graph/Experience. |
| `ENDING_HAS_OUTGOING_CONNECTION` | An ending has a default connection or choices. |
| `DECISION_NEEDS_CHOICES` | Decision has fewer than two choices. |
| `DECISION_HAS_DEFAULT_CONNECTION` | Decision has a default next scene instead of only choices. |
| `MISSING_NEXT_SCENE` | A non-decision/non-ending scene has no default next scene. |
| `INVALID_NEXT_SCENE` | Default destination is outside the graph/Experience. |
| `INVALID_BLOCK_SCENE` | Block's source scene is outside this graph. |
| `INVALID_CHARACTER_REFERENCE` | Block's character belongs to another Experience. |
| `INVALID_MEDIA_REFERENCE` | Block's media belongs to another Experience. |
| `UNREACHABLE_SCENE` | No valid directed path from the configured start reaches this scene. |

Reachability is checked only when the start is valid; otherwise its root-cause issue is returned without labeling every scene unreachable. Traversal handles cycles without infinite loops. Invalid legacy/direct-database relationships are reported even though normal write endpoints reject their creation. This check does not require every path to terminate, require an ending to exist, or prove narrative quality.

Example incomplete-draft response:

```json
{
  "ready": false,
  "issues": [
    {"code":"INVALID_START_SCENE","sceneId":null,"relatedId":null,"message":"Select a start scene belonging to this experience."},
    {"code":"DECISION_NEEDS_CHOICES","sceneId":"22222222-2222-4222-8222-222222222222","relatedId":null,"message":"A ready decision scene needs at least two choices."}
  ]
}
```

## Example authoring flow

Assume the writer has already created an Experience and Chapter using their existing APIs. UUIDs below are illustrative; use IDs returned by the server. Set the bearer header on every request.

1. `POST E/scenes` to create an ending; retain its returned ID as `endingId`.

```json
{
  "chapterId": "11111111-1111-4111-8111-111111111111",
  "title": "A shared future",
  "type": "ENDING",
  "positionX": 600,
  "positionY": 100,
  "nextSceneId": null
}
```

2. `POST E/scenes` to create a decision; retain its returned ID as `decisionId`.

```json
{
  "chapterId": "11111111-1111-4111-8111-111111111111",
  "title": "At the crossing",
  "type": "DECISION",
  "positionX": 100,
  "positionY": 100,
  "appearance": {"backgroundColor":"#161624","textColor":"#F5F1E8","alignment":"LEFT","fontSize":20,"spacing":24}
}
```

3. `POST E/scenes/{decisionId}/blocks` to add dynamic content. Reference an existing Character only if it belongs to E.

```json
{
  "type": "DIALOGUE",
  "position": 1,
  "content": "What do we owe to a stranger?",
  "characterId": "44444444-4444-4444-8444-444444444444",
  "appearance": {"fontSize":24}
}
```

4. `POST E/scenes/{decisionId}/choices` twice, with these separate bodies. Both paths intentionally converge on the same ending; different same-Experience destinations are equally supported.

```json
{"label":"Stay and help","position":1,"destinationSceneId":"33333333-3333-4333-8333-333333333333"}
```

```json
{"label":"Ask others to help","position":2,"destinationSceneId":"33333333-3333-4333-8333-333333333333"}
```

To save an unfinished choice, send `"destinationSceneId": null`. To insert a preceding narrative/reveal/reflection, create it with `"nextSceneId": "<decisionId>"`; the UUID must be from this Experience.

5. `PUT E/story-graph/start-scene`:

```json
{"startSceneId":"22222222-2222-4222-8222-222222222222"}
```

Send `{"startSceneId":null}` to clear. `GET E/story-graph` returns the start ID, scenes with coordinates/connections, and flattened block/choice arrays. `POST E/story-graph/validate` returns `{"ready":true,"issues":[]}` for this connected example when the actual returned IDs are used and no extra unreachable/incomplete scenes exist.

6. Reorder choices with `PUT E/scenes/{decisionId}/choices/order`, substituting their actual IDs:

```json
{"ids":["66666666-6666-4666-8666-666666666666","55555555-5555-4555-8555-555555555555"]}
```

The response is the ordered ChoiceResponse array with positions `1` and `2`. Use the identical shape at `/blocks/order` for blocks.

## Media upload, reference and display

Uploads accept only signature-verified, decodable **PNG, JPEG and GIF**. SVG, WebP, HTML and other file types are rejected. Client MIME/extension are not trusted. Maximum image bytes are 10 MiB, maximum width/height are 8192 each, and maximum first-frame pixel count is 16,000,000. Multipart file limit is 10 MB and request limit is 12 MB to allow multipart overhead. Invalid dimensions/empty upload return `400`, unsupported/undecodable images `415`, and oversized uploads `413`.

The original filename is stripped of paths/control characters and limited to 160 characters for display/download. Actual storage uses a generated UUID key, never a client path. Storage keys and filesystem locations are not returned to clients.

Angular upload example, assuming the authentication interceptor attaches the bearer header:

```ts
const form = new FormData();
form.append('file', selectedFile);
this.http.post<MediaAssetResponse>(`/api/experiences/${experienceId}/media`, form)
  .subscribe(asset => {
    // Use asset.id as mediaAssetId in an IMAGE block.
  });
// Do not set Content-Type manually: the browser must add its multipart boundary.
```

An IMAGE block referencing the uploaded asset:

```json
{"type":"IMAGE","position":2,"content":"A bridge at dusk","mediaAssetId":"77777777-7777-4777-8777-777777777777"}
```

`contentUrl` requires bearer authentication. A bare `<img src="...">` request will not attach an interceptor's authorization header. Fetch bytes as a Blob and display a generated object URL:

```ts
this.http.get(asset.contentUrl, { responseType: 'blob' }).subscribe(blob => {
  this.imageUrl = URL.createObjectURL(blob);
});
// Revoke the previous URL on replacement/component destruction:
// URL.revokeObjectURL(this.imageUrl);
```

Downloads use the detected image Content-Type, attachment disposition, `X-Content-Type-Options: nosniff`, restrictive CSP and `Cache-Control: no-store`. Missing stored content returns `404`; unavailable storage operations may return `500` without exposing filesystem details.

File writes are compensated on a failed/rolled-back metadata upload. Media deletion flushes foreign-key checks and commits metadata before deleting bytes; a failed delete leaves referenced bytes intact. A cleanup I/O failure can leave an unreferenced file and logs a warning; this implementation has no background orphan-file sweeper. Database and filesystem are not a distributed transaction.

### Persistence and deployment

Metadata is persisted by JPA in PostgreSQL; media bytes live under `app.media.storage-root`, configured through `MEDIA_STORAGE_ROOT`, defaulting to `./uploads` relative to the backend process. The existing backend container uses `/app` as its working directory and already mounts `media_data:/app/uploads`, so the default path is persistent there. Keep an explicit override aligned with the mounted directory. Local Maven runs use the local working directory's uploads folder unless configured otherwise.

Back up/restore PostgreSQL and the media directory/volume together to preserve references. Never delete persistent volumes to apply this feature. Schema management remains the repository's existing `spring.jpa.hibernate.ddl-auto=update`; this change does not introduce a migration framework or claim a reviewed production migration. Review/back up a real database before applying automatic schema updates.

## Errors

| HTTP status | Meaning |
| --- | --- |
| `400` | Invalid fields/UUID/JSON, unsupported appearance property, invalid source/ending connection, invalid reorder, invalid start scene or invalid image dimensions. |
| `401` | Missing, expired or invalid bearer token; includes `WWW-Authenticate: Bearer`. |
| `403` | Authenticated writer does not own the Experience. |
| `404` | Experience/resource/reference missing from the requested parent, or media bytes unavailable. |
| `409` | Duplicate position, incoming/reference dependency, or database relationship race. |
| `413` | Media size/request limit exceeded. |
| `415` | Unsupported/undecodable uploaded image; unsupported request media types also use normal framework handling. |
| `500` | Storage operation unavailable. |

Story/graph/media validation and business errors use ProblemDetail (`application/problem+json`). Field validation adds `fieldErrors`; other failures need not include it. Example:

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "Invalid request fields",
  "fieldErrors": {"title":"must not be blank"}
}
```

Authentication/ownership failures instead use the existing ApiError (`application/json`):

```json
{"status":403,"code":"FORBIDDEN","message":"Access denied","fieldErrors":{}}
```

Normalize these two shapes in the Angular HTTP adapter. Do not treat `ready: false` as an HTTP error; its `200` response is an actionable draft report.

## Verification and presentation handoff

### Compatibility and alignment handoff

The standalone story-builder source leaves existing Experience, Chapter and Character entities, DTOs and endpoints unchanged and reuses their JWT ownership gate. The combined `integration/wave-2` branch additionally connects management scene-count responses as described below. Database foreign keys and the existing conflict handler make deleting a chapter containing scenes, a referenced character, or an experience with media return `409`; integration tests exercise these behaviors.

Actual count queries are available on `SceneRepository`:

```java
long countByChapter_Id(UUID chapterId);
long countByChapter_Experience_Id(UUID experienceId);
```

They derive counts from scene rows (including zero), not a stored counter. **Response wiring is implemented on combined `integration/wave-2`:** ExperienceService/ChapterService use these queries for every list, detail, create/update and chapter-reorder response after ownership validation. HTTP regression tests cover actual scene creation, movement between chapters, deletion, all response paths and cross-writer/wrong-parent isolation. See the [Experience API contract](./EXPERIENCE_API_CONTRACT.md#9-scene-integration-status) and [Wave 2 test report](../reports/WAVE_2_TEST_REPORT.md) for semantics and executed evidence. Historically, the independent API alignment source returned `sceneCount: null`; merely adding Scene entities without this integration wiring did not change its responses.

### Shared configuration changes

The only shared runtime file changed is [application.properties](../../backend/src/main/resources/application.properties):

```properties
spring.servlet.multipart.max-file-size=10MB
spring.servlet.multipart.max-request-size=12MB
app.media.storage-root=${MEDIA_STORAGE_ROOT:./uploads}
```

The file-size setting is unchanged; the request-size limit increased from 10MB to 12MB for multipart overhead. Retain all three settings when combining branches. The runtime user needs read/write permission to the media directory; use a persistent filesystem/volume, not an ephemeral container layer. Existing Compose `media_data:/app/uploads` matches the backend `/app` working directory. No database credentials, JWT settings, security policies, Compose definitions or dependencies were changed. There are no database volume resets.

### H2/unit verification

Commands run from [backend/](../../backend/): `./mvnw test` and `./mvnw verify` (Windows: `.\mvnw.cmd`). The earlier full test run passed 147 tests; the subsequent packaged verification passed 151 after additional lifecycle cases. Final `mvnw.cmd verify`, including the count-query regression test, executed **152 tests with zero failures, errors or skips**. Its packaging phase initially failed because Windows held the verification server's running JAR open. After stopping only that server, `mvnw.cmd verify -DskipTests` successfully packaged the same compiled code; that packaging-only rerun did not execute tests. Tests use isolated H2 databases in PostgreSQL compatibility mode, real JPA relationships, JWT authentication and MockMvc, alongside validator and media unit tests. H2 is not proof of PostgreSQL behavior.

### PostgreSQL-specific live verification

Separately from H2, the packaged application was started on port 8083 against a disposable **PostgreSQL 17.12** container on loopback port 55433, with its own database and a temporary media directory. Shared application/database containers were not modified.

- **43 HTTP checks passed**, with additional payload assertions: registration/authentication, existing Experience/Chapter/Character creation, scene creation/default edges, block and choice CRUD-related updates, two-phase atomic reordering and duplicate positions, draft readiness then complete readiness, unreachable nodes, ending constraints, incoming-reference deletion conflicts, missing-token/non-owner access, cross-experience choice/character/start rejection, appearance allowlist, actual raster upload/download, referenced-media deletion conflict, spoofed SVG rejection, complete graph retrieval and OpenAPI.
- After stopping and restarting the API with the same PostgreSQL database and media directory, **four further HTTP checks passed**: fresh login, persisted graph (three scenes, three blocks, two choices and start configuration), byte-identical PNG retrieval, and ready validation. Restart used a new ephemeral JWT key, so login obtained a fresh token.
- This was a live smoke test, **not** the full JUnit suite running on PostgreSQL, a full Docker Compose deployment, a browser story-builder test, or a load/concurrency benchmark. PostgreSQL count-query HTTP response wiring remains the combined-branch task described above.
- The verification API and its disposable PostgreSQL container were stopped afterward. No persistent database/media volumes were deleted, and shared services were left running.

Final `git diff --check` and source review cover new files as well as tracked edits. Publishing, sessions, historical snapshots and moral rules remain deliberately out of scope. Before those features are added, define immutable published versions/history preservation; current authoring deletion semantics apply only to drafts without journey records. Media supports PNG/JPEG/GIF only; there is no distributed database/filesystem transaction or automatic orphan cleanup. Schema updates still use the existing Hibernate mechanism rather than a new migration framework.

For an oral presentation: controllers translate HTTP requests, Bean Validation checks DTOs, services enforce ownership/graph rules inside transactions, and Spring Data repositories persist entities. Foreign keys preserve relationships; scene locks and unique constraints support atomic ordering. The graph validator separates safe draft editing from structural readiness. Media metadata and persistent bytes have separate storage lifecycles. Angular will consume these DTOs through HttpClient rather than hardcoding stories.

Suggested commit message: `feat(story-builder): add secured dynamic narrative graph and persistent media API`.
