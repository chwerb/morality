# Wave 3 integration report

Status: source changes integrated and verified locally. Target: `feature/visualbuild`. Baseline: `main` at `3bde1d18e0cf370056729cb2c53638d23a2ad2f5` (PR #7). The changes were verified in the Wave 3 integration worktree and copied byte-for-byte as uncommitted changes to the feature/visualbuild checkout. No integration commits or Git merges were created.

## Source intake

| Source | Evidence and disposition |
| --- | --- |
| `feature/story-graph-ui` | `d44fc93c6ea6df7a3aa2aa07559aae4750e30530` is a direct child of the baseline and adds only the [canonical story builder DTOs](../../frontend/src/app/features/studio/models/story-builder.models.ts). Adopted that exact blob (`81b397080989241daf94c1ee3602edab561c3a58`) in the integration worktree without moving HEAD or touching the source worktree. Full graph implementation is not integrated. |
| `feature/media-library` | Adopted the exact six blobs from baseline child `cb796046b94ccdb38c6fb7d84922929ba3e4af5d`, then applied the library delta through `58c3fba` and `e64afb0` without replaying the prerequisite. |
| `feature/scene-designer` | Applied `497d66899228797cfc88debf7b10493f8d90a5bd` against its parent `c852286`, then the follow-up delta through remote tip `9592b7a5c9f3300c9ce3d109a26130f104fb5320`. The source ancestry retains both prerequisite SHAs; neither was replayed. |
| `feature/story-graph-ui` implementation | Applied `08d73cf2feaff0d4acc7be8b6efc0302965c03d8` against `d44fc93`; the shared DTO was already present. |

Applied committed deltas in media → designer → graph order. No patch conflicts occurred. Integration fixes: mounted the exported graph routes before the Studio workspace fallback, added the workspace graph link, and reused the graph API's scene GET/PUT in the designer service. The media route/config and guarded Studio ancestor were preserved. Designer settings still refetch graph-owned fields before the full PUT; without a server revision token a concurrent update can still race between the GET and PUT.

The designer follow-up changes only the component, service, and their tests. Its service hunk was reconciled with the integration's shared scene API delegation. The designer compares against the original form snapshot and merges only intentional title and appearance edits, including clears and zero, onto the fresh scene before PUT.

## Shared contracts

- **Graph and scenes:** Agent1 owns the canonical scene and graph DTO module. The graph navigates to `/studio/experiences/:experienceId/scenes/:sceneId`. Scene PUTs from the designer must preserve `positionX`, `positionY`, and `nextSceneId`; use the existing story-builder API rather than a second implementation.
- **Routes:** Reconcile the Studio child routes in the [Studio route array](../../frontend/src/app/features/studio/studio.routes.ts), before the workspace fallback. The graph is `/studio/experiences/:experienceId/graph` via `STORY_GRAPH_ROUTES`; the designer lazy-loads `SceneDesignerComponent` from `./scene-designer/scene-designer.component`. The designer owner may add only its child entry. Leave root routing and auth wiring unchanged.
- **Media API:** `app/core/media/media.service` exports `MediaService` and canonical `MediaAsset` (`id`, `experienceId`, `originalFilename`, `contentType`, `size`, `createdAt`, `contentUrl`). `content(experienceId, mediaId)` returns `Observable<Blob>` and uses the existing HTTP auth pipeline. No standalone prerequisite should require a library page or root provider changes.
- **Picker:** `app/shared/media-picker/media-picker.component` exports standalone `MediaPickerComponent` (`app-media-picker`): required `experienceId: string`; optional `selectedMediaId: string | null`; `mediaSelected: EventEmitter<MediaAsset>` and `cancelled: EventEmitter<void>`.
- **Authenticated image and renderer:** `app/shared/media-image/media-image.component` exports standalone `MediaImageComponent` (`app-media-image`): required `experienceId` and `mediaId`; optional `alt` defaults to `''`. It owns object URL creation and revocation. Never bind protected `contentUrl` directly to an image or persist blob URLs. The reusable `SceneRendererComponent` is independent of authenticated HTTP and receives resolved image URLs.
- **Block writes:** Wave 2 `BlockRequest` accepts only `type`, `position`, `content`, `characterId`, `mediaAssetId`, and `appearance`. Do not send `props` or `altText`.

## Verification and limitations

- Passed standalone strict TypeScript checking on the adopted DTO file using the installed TypeScript compiler from the story graph worktree. Confirmed byte-for-byte source blob identity. This is not an Angular build or application test.
- Independently ran `npm test -- --watch=false --include='**/media*.spec.ts'` in the clean media source worktree: 3 tests passed across 2 files. The media owner separately reported 167 tests passing across 26 files and a successful production build. Those full checks have not been repeated in the integration worktree.
- Final MOR-046 handoff (source-owner evidence): tip `e64afb0a2428f8218e1cdcbf98dec26aa6ed3824`, verified against `origin`; 170 frontend tests (28 files), production build, 13 targeted H2 media tests, and mocked desktop/mobile Edge checks for selection and drop, search, bearer-authenticated Blob preview, Escape, and confirmed deletion with 409 handling. This supplements, but does not replace, the integrated PostgreSQL browser run. The guarded lazy `/studio/media` route and `withXhr()` alongside the auth interceptor are retained.
- Final MOR-040–042 handoff (source-owner evidence): tip `08d73cf2feaff0d4acc7be8b6efc0302965c03d8`, verified against `origin`; 170 Angular tests passed, and a disposable production build with the graph mounted emitted its lazy chunk. No live browser or backend check was reported on the source branch; the integrated PostgreSQL run below exercised the workspace-to-graph navigation and graph-to-designer link for a saved scene.
- Integration Angular suite passed after media (170 tests, 28 files), designer (178 tests, 31 files), and final graph/routing/API integration (184 tests, 32 files). The Angular production build passed at the designer stage; the final production frontend image also built successfully.
- After the designer follow-up, the integrated Angular suite passed again (185 tests, 32 files), and the production build passed. Regression tests cover leaving untouched fields alone and preserving explicit clears and zero values.
- Backend `mvnw.cmd -B verify` passed: 198 tests, zero failures, errors, or skips, and a packaged Spring Boot JAR. The automated backend suite uses H2; it is not PostgreSQL verification.
- Isolated Compose images built and started successfully under `morality-wave3-verification`, with separate PostgreSQL 17.12 and media volumes and loopback-only ports. No existing PostgreSQL or media volumes were deleted.
- Chromium/Edge browser check against the Compose frontend: registered and logged in as a writer, created the **Roots of Evil** draft (`a4251daa-7993-4c25-aa96-77411e30a16f`), added the chapter *The Missing Harvest* and character Mara, uploaded `harvest.png`, and created a decision scene with two choices leading to separate ending scenes. Added text, dialogue, and an image through the designer, selected the start scene, and validated the graph (`ready: true`, no issues). Reload confirmed both choices, the selected start scene, dialogue content, and a successfully decoded preview image. All draft data was written through Studio, not SQL.
- In a separate browser context, a signed-out Studio graph URL redirected to login. Anonymous reads of graph, scene, block list, and media content returned 401. A different registered writer received 403 for the same reads and for a start-scene update.
- After the designer follow-up, rebuilt and recreated only the isolated frontend container. Repeated the full Studio authoring, reload, graph validation, and ownership smoke against the same isolated PostgreSQL stack. The repeat draft (`8b3d8d61-e471-46a1-9d61-7f66a7041484`) validated with `ready: true` and no issues.
- The isolated stack and its volumes were left in place for review. Earlier browser setup attempts left incomplete test drafts belonging to separate test accounts in the isolated database. The browser check used headless Edge; other browsers, simultaneous editors, and persistence across a container restart were not exercised.
- Publishing and narrative sessions are outside Wave 3 scope.

## Product backlog verification

| Items | Verified status |
| --- | --- |
| MOR-040–042 — story graph | Integrated and verified locally: scene creation, branching choices, start scene, readiness validation, and refresh persistence. |
| MOR-043–045 — scene designer and preview | Integrated and verified locally: text, dialogue, and image block writes; preview after reload; common scene API and independent renderer. |
| MOR-046 — media | Integrated and verified locally: upload in the library, selection in the designer, authenticated image rendering, and anonymous/non-owner denials. |
| Publishing and narrative sessions | Deferred; unchanged. |

The local [product backlog](./MORALITY_PRODUCT_BACKLOG%20(1).md) in the feature/visualbuild checkout was updated to distinguish verified work from remaining checks and deferred player reuse. No external tracker item was edited.
