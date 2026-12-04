# Wave 2 coordination log

Date: 2026-12-04. Integration branch: `integration/wave-2`. Integration worktree: `morality-orchestrator`.

**Latest status: READY WITH KNOWN LIMITATIONS.** All four deliveries were completed, reviewed and merged; Scene response-count wiring is implemented and verified. The initial audit/tasks below are historical context. The final closure section supersedes their uncommitted/blocked state descriptions.

## Decision and evidence boundary

**BLOCKED: no Wave 2 source implementation is committed and ready to merge.** All four source branch tips and the initial integration baseline are `fcace16193aeeb187861b0af03fac31ed578d481`. Each source comparison with the initial integration baseline returned `0 0` ahead/behind. Their feature implementations are present only as uncommitted or untracked source-worktree changes. Those changes were inspected read-only, not copied, staged, committed or merged by the coordinator. A branch tip equal to the baseline is not evidence that the requested feature is already implemented or merged.

The prior frontend integration is already in this baseline. See the historical [frontend integration report](./FRONTEND_INTEGRATION_REPORT.md), [Studio handoff](../../frontend/src/app/features/studio/HANDOFF.md), [public handoff](../../frontend/src/app/features/experiences/INTEGRATION.md) and [authentication contract](../../backend/AUTHENTICATION.md). Historical test claims do not establish the current Wave 2 state.

Session discovery is supported in this environment: the lead coordinator used `list_sessions` and inspected source-session context. No messages were sent to the independent development sessions, and no permission to modify their branches was assumed. The persistent-Studio and story-builder source sessions were reported in error states, not completed handoffs. Authentication context contained a historical 127-test claim; it is not fresh integration validation or proof of a committed deliverable. Source authors must supply completed, reproducible handoffs before integration.

The coordinator is making only an independent deployment correction: required JWT environment pass-through and associated setup documentation. That correction does not import any agent implementation or unblock the Wave 2 merge gate by itself. Actual executed checks belong in the [test report](./WAVE_2_TEST_REPORT.md).

## Dependency and overlap map

| Producer | Consumer / dependency | Observed draft evidence | Integration consequence |
| --- | --- | --- | --- |
| Agent 2: API alignment | Agent 3: persistent Studio | Draft flat Experience/Chapter/Character DTOs, metadata, uppercase narrative roles, atomic chapter reorder | Integrate the finalized backend contract before the HTTP adapter. |
| Agent 1: authentication UI | Agent 3: authenticated Studio | Draft auth service, guards, interceptor, route/provider/layout wiring | Integrate auth before the persistent adapter; verify one canonical registration of guards/interceptor. |
| Agents 1 and 3 | Shared frontend files | Agent 3 confirms the overlap is an intentional copy of Agent 1-approved auth files for build/live testing, not competing services | Prefer Agent 1's canonical commit as Studio's ancestor, followed by a Studio-only commit; verify ancestry and retain Studio-specific tests. |
| Agent 2 and Agent 4 | Shared backend properties | Alignment adds strict numeric/enum parsing; builder changes multipart allowance and media root | Preserve both independent behaviors when the committed diffs arrive. |
| Agent 4: story builder | Alignment DTOs and Studio totals | Draft scenes exist, while alignment Experience/Chapter scene counts remain null pending Scene implementation | Derive real database counts after builder integration; never invent zero or persist client counts. |
| Agent 4: persistent media | Compose/storage configuration | Metadata stored in PostgreSQL; bytes under configurable storage root | Keep container storage root aligned with the existing persistent media mount. |
| Existing backend auth | All protected features and deployment | Requires environment-supplied signing secret; Compose initially omitted it | Required secret pass-through is a prerequisite for deployed verification. |

### Shared paths requiring individual review

- [Root routes](../../frontend/src/app/app.routes.ts), [route tests](../../frontend/src/app/app.routes.spec.ts), [application providers](../../frontend/src/app/app.config.ts) and [Angular configuration](../../frontend/angular.json).
- [Studio layout](../../frontend/src/app/layouts/studio-layout/), including its component, template, styles and tests.
- [Backend properties](../../backend/src/main/resources/application.properties), [Compose](../../docker-compose.yml) and frontend-to-backend proxy behavior.
- Experience/Chapter response mapping and repository counts after Scene persistence lands; constructor/test changes must be reviewed alongside service changes.

These are potential semantic or textual conflicts in uncommitted drafts. **No merge conflict occurred because no Wave 2 merge was attempted.**

## Contract decisions to preserve

1. **Authentication:** public `POST /api/auth/register` and `POST /api/auth/login`; protected `GET /api/auth/me`. Responses contain `accessToken`, `tokenType`, `expiresIn` and `user`; protected requests use `Authorization: Bearer …`. Derive ownership from the authenticated backend identity, never a submitted owner ID. Do not add an invented refresh endpoint or cookie authentication.
2. **Management paths:** the draft alignment contract uses `/api/experiences`, not the historical Studio proposal `/api/studio/experiences`. IDs are UUIDs. Collection responses are flat arrays; detail responses are individual DTOs, not complete Studio aggregates. The HTTP adapter must assemble and refetch the workspace without fabricating data.
3. **Metadata/lifecycle:** summary, theme and estimated minutes can be null for legacy records. Status/character-role enums are uppercase at the HTTP boundary. Draft metadata updates do not publish; publication controls remain unavailable. Preserve documented null-versus-omitted update semantics.
4. **Chapter reorder:** one `PUT /api/experiences/{experienceId}/chapters/reorder` request with `{ "chapterIds": [...] }`, containing each current chapter once. Do not emulate atomic ordering with multiple chapter-update requests. Reload on stale membership/conflict without hiding the failure.
5. **Nested boundaries:** every scene chapter, connection, choice destination, character and media reference must belong to the route Experience. Child IDs must also belong to the requested scene. Backend ownership remains authoritative even when Angular guards pass.
6. **Errors:** auth/security uses JSON `ApiError` (`status`, `code`, `message`, `fieldErrors`); management/story business errors use `application/problem+json` ProblemDetail (`status`, `detail`, optional `fieldErrors`). Normalize both in the adapter using status and safe messages; do not parse SQL/exception text. Graph `ready: false` is a successful validation response, not an HTTP transport failure.
7. **Media:** protected content URLs require bearer-authenticated Blob requests followed by managed object URLs; bare image `src` requests do not receive an HttpClient interceptor header. Revoke object URLs on replacement/destruction. Keep multipart boundaries browser-generated. Preserve upload validation, ownership, reference protection and rollback/commit-aware cleanup.
8. **Scene counts:** null means unknown before Scene integration, not zero or safe-to-delete. After builder integration, count real scenes by Experience and Chapter, with ownership-scoped responses and create/move/delete regression checks.

## Corrective tasks and acceptance gates

### Agent 1 — `feature/auth-ui`

**State:** branch tip equals baseline; authentication UI implementation remains uncommitted. Historical test context is not a completed source handoff.

**Affected areas:** authentication feature, core auth state/guard/interceptor, root routes/providers/tests, proxy configuration, Studio layout/account actions.

**Required work:**

- Finalize and commit only the intended auth implementation and its handoff; provide exact commit SHA and clean source status.
- Verify request/response fields and endpoint names against the existing backend authentication contract. Expiry handling must agree with the backend JWT `exp` / response `expiresIn`, not a hardcoded lifetime; do not invent a refresh or server logout endpoint.
- Attach bearer tokens only to intended backend API requests; prove unrelated origins do not receive the token. Session expiry/401 handling must clear stale identity and preserve safe intended return navigation without loops or open redirects.
- Protect all Studio child routes; leave public routes usable. Keep backend authorization unchanged.
- Coordinate the shared-file/auth-copy overlap with Agent 3 so integration retains one canonical implementation.

**Required evidence:** production build/template compilation; auth service/component/interceptor/guard and real-router tests; actual registration/login/me and unauthorized Studio browser checks; error and session-expiry behavior. Report PASS/FAIL/BLOCKED/NOT TESTED honestly with commands.

### Agent 2 — `feature/api-alignment`

**State:** branch tip equals baseline; backend implementation, SQL and draft Experience API contract remain uncommitted/untracked.

**Affected areas:** Experience metadata/entity/DTO/service; Character role/entity/DTO/service; Chapter reorder/controller/service/repository; scoped exception advice; backend properties; migration and behavioral tests; draft `docs/api/EXPERIENCE_API_CONTRACT.md` in its source worktree.

**Required work:**

- Finalize and commit the complete backend contract, implementation, manual migration and tests; provide exact SHA and clean status.
- Preserve existing title/description API compatibility, documented nullable metadata and immutable ownership. Reject unsupported publishing rather than silently claiming success.
- Persist narrative roles as text; retain explicit legacy defaults and uppercase DTO values. Character role is not the account's WRITER authorization role.
- Keep reorder validation, temporary/final position writes and rollback in one transaction, with all chapter writes taking the same parent lock. Reject omissions, duplicates and foreign IDs without partial mutation.
- Document/manual-test the additive SQL rollout; no migration runner currently executes it automatically. Never reset persistent volumes.
- Keep standalone alignment scene counts documented as `null` until Scene persistence is integrated. The coordinator owns the cross-branch wiring described below; do not store synthetic counters or treat branch merge alone as implementation.

**Required evidence:** Maven build/tests; authentication/ownership, malformed input, metadata compatibility, character-role and reorder success/failure/rollback tests; manual migration preservation/repeatability on a dedicated PostgreSQL test database; Swagger operation/schema checks. H2 tests must not be described as PostgreSQL validation.

**Finalization update (author-reported, not rerun by integration):** Agent 2 reports the full backend suite passing again with 151 tests; PostgreSQL verification is being rerun. Exact committed SHA and final commands/results are pending. The author reports that the contract explicitly records the pending cross-branch Scene count dependency. Local alignment and builder branch tips remain at the initial baseline in this follow-up check.

### Agent 3 — `feature/persistent-studio`

**State:** initial audit saw an error-state source turn. Agent 3 now reports resumed work and intentional reuse of Agent 1-approved auth files. Local branch tip still equals baseline at this follow-up check; committed delivery remains pending.

**Affected areas:** Studio repository token/HTTP implementation/models/error adapter; dashboard/workspace/chapter/character pages/forms/tests; shared routes/providers/proxy/layout/auth files.

**Required work:**

- Finish the resumed work and produce a scoped, committed handoff with exact SHA and clean status.
- Prefer Agent 1's canonical auth commit as an ancestor, then commit only the Studio diff. No dependency-only branch is required. Verify ancestry with `git merge-base --is-ancestor <auth-sha> <studio-sha>` and review `<auth-sha>..<studio-sha>` for the scoped Studio delta. Preserve Studio-specific route-test fixtures. If the dirty Studio tree prevents a safe fast-forward, preserve it and coordinate a non-destructive alternative; do not discard work or force the operation.
- Use the finalized `/api/experiences` contract; map uppercase enums, nullable metadata, flat responses and `204` deletions. Assemble aggregate pages from actual responses; refetch after nested writes where needed.
- Remove production mock fallback. Surface real backend failures through safe retry/error states while preserving unsaved input; test both ApiError and ProblemDetail.
- Use the single atomic chapter-reorder endpoint; do not simulate ordering via multiple writes. Refresh/reconcile on 400 stale membership or 409 conflict.
- Keep unknown scene totals truthful and rely on backend reference checks for deletion. Do not infer safe deletion from null totals.

**Required evidence:** production build, unit/HTTP adapter/component/router checks; browser registration/login followed by real CRUD/reorder; reload persistence; two-writer ownership failures; backend-error display and no-fallback tests. Use dedicated records and record exact commands.

**Resumed-work update (author-reported, not rerun by integration):** Agent 3 reports an earlier production build and 161 Angular tests passing, plus live PostgreSQL UI CRUD/order/roles/refresh checks. Delete/error checks are still being finished. The author confirms alignment with the finalized `/api/experiences` contract and intends to commit/publish the delivery without a main merge. Request exact auth and Studio SHAs, final test commands/results and the backend alignment SHA used for live checks. These claims do not replace final committed-source integration verification. The integration coordinator has not pushed or modified source branches.

### Agent 4 — `feature/story-builder-api`

**State:** branch tip equals baseline; untracked story/storygraph/media implementation, tests and draft contract; source-session context is error, not completed.

**Affected areas:** Scene/SceneBlock/Choice entities/DTOs/controllers/services/repositories; graph configuration/validator; media metadata/storage/controller; backend properties; draft `docs/api/STORY_BUILDER_API_CONTRACT.md` in its source worktree.

**Required work:**

- Complete the interrupted/error-state work and commit a reproducible handoff, including contract and actual test evidence.
- Preserve ownership-first gates and same-experience/same-parent reference checks across all routes. Validate safe drafts separately from readiness; cycles and incomplete drafts must remain supported where documented.
- Keep block/choice ordering atomic with scene locks and unique constraints. Preserve references on deletion conflicts and retain database/file compensation behavior.
- Preserve appearance allowlisting, plain-text content handling, image signature/dimension/size checks and generated storage keys. Do not enable arbitrary HTML/CSS or untrusted SVG uploads.
- Retain the media root and multipart overhead allowance while integrating Agent 2's strict number/enum parsing settings.
- Verify schema additions and dependency deletion behavior with existing Chapter/Character APIs. Agree truthful Scene counts with Agent 2; update contract documentation once implemented.
- Document persistent media backup/restore and current orphan-cleanup limitations; no volume deletion or unrelated deployment redesign.

**Required evidence:** Maven build and unit/integration suites covering scene/block/choice CRUD, atomic order failures, auth/ownership, cross-experience references, graph validation, deletion dependencies, media persistence/cleanup/upload rejection and Swagger. Execute dedicated PostgreSQL/container checks separately from H2.

### Coordinator — independent deployment and integration gates

- Correct required JWT pass-through only; keep keys external, fail closed when absent, and document stable secret provisioning. Do not commit a generated key.
- Preserve existing PostgreSQL/media volumes. Fixed container names/ports mean the normal Compose stack is not safe for concurrent independent runs; use a reviewed isolated project/override or coordinate exclusive runtime ownership first.
- Do not control the existing shared browser/backend stack as if it represented this integration worktree. Tie runtime evidence to the tested source/commit and use dedicated data.
- Inspect every committed diff and overlap before merging, then validate each stable increment. Never blanket-select incoming/current conflict sides.

### Coordinator-owned follow-up — real Scene counts (CLOSED: `cf5f3db`)

**Prerequisites:** reviewed, committed API alignment and story-builder implementations must both be merged into `integration/wave-2`. Standalone alignment retains its documented unknown (`null`) counts until then. No source branch modification is requested, and merging either or both branches does not close this task.

**Confirmed interface:** the inspected builder draft provides `com.morality.backend.story.SceneRepository.countByChapter_Id(UUID)` and `countByChapter_Experience_Id(UUID)`, both returning `long`. The relationship is `scenes.chapter_id -> chapters.experience_id`; count actual Scene rows through these links, not a nonexistent direct Scene experience field.

**Affected files once dependencies are integrated:**

- `backend/src/main/java/com/morality/backend/experience/ExperienceService.java` and `ExperienceResponse.java`.
- `backend/src/main/java/com/morality/backend/chapter/ChapterService.java` and `ChapterResponse.java`.
- Service constructor/unit-test fixtures and integration tests covering the affected response mappings.
- `docs/api/EXPERIENCE_API_CONTRACT.md` and story-builder contract/count documentation as needed.

**Implementation acceptance:**

1. Inject SceneRepository into ExperienceService and ChapterService using the existing constructor-injection pattern. Keep ownership-first service gates and parent-scoped child lookup unchanged.
2. Centralize each service's response mapping so Experience list/get/create/update and Chapter list/get/create/update/reorder all supply the corresponding database-derived count instead of the alignment mapper's null placeholder. Review every `ExperienceResponse.from` / `ChapterResponse.from` call site, including reorder responses. Do not add a fake body to `204` deletion responses.
3. Return numeric `0` for a verified empty set once the dependency is present. Do not add stored count columns, cached client estimates, synthetic zero fallback or a public count endpoint.
4. Update the finalized contract to distinguish standalone alignment's historical unknown counts from the combined API's implemented counts. Mark this task complete only after code and verification, not after a merge.

**Required tests:** create an empty experience/chapter and assert zero; create/delete scenes and assert the experience total and correct chapter total change; move a scene between owned chapters if the finalized API supports it and verify both chapter counts while the experience total is conserved. Exercise every affected response route, including chapter reorder and metadata updates, without changing counts accidentally. Use two experiences and two writers to prove unrelated records are excluded, non-owner requests remain denied and wrong-parent child routes remain rejected. Run the integrated Maven suite and dedicated PostgreSQL checks; record actual commands/results and any unsupported move behavior. Review constructor/test updates without weakening existing assertions.

## Proposed integration sequence

No actual Wave 2 merges have occurred. Retain the provisional dependency order unless committed evidence requires a change:

1. `feature/api-alignment` — approved committed backend contract, migration and tests.
2. `feature/auth-ui` — canonical auth service/guard/interceptor and shared wiring.
3. `feature/persistent-studio` — adapter matches steps 1–2; copied/shared code reconciled.
4. `feature/story-builder-api` — graph/media APIs, properties reconciliation and real scene-count glue.

Before **each** merge: clean integration tree, immutable source SHA, completed handoff, relevant checks, ancestry/already-integrated review and scoped diff review. After **each** merge: individual conflict inspection, shared-file review, relevant build/test execution, resulting-diff/security review and evidence entry. Stop a blocked dependency chain instead of merging unfinished work.

Final acceptance additionally requires a complete isolated full-stack run: registration/login, protected Studio, persistent experience/chapter/character CRUD, atomic reorder, reload persistence, ownership failures, graph/media endpoints, Swagger, Compose build/health/communication/logs and data retention. Until these gates are met, the correct Wave 2 verdict remains **BLOCKED**, regardless of the independent Compose correction.

## Final delivery and task closure

All above integration gates have now been executed for the delivered Wave 2 scope. Earlier BLOCKED statements describe the initial audit, not the final state.

| Owner | Final immutable delivery | Resolution |
| --- | --- | --- |
| Agent 2 | `38733d33579fa1e58e0de59fd8956605c0f6ea79` | Clean completed alignment merged first; fresh exact-source and post-merge Maven151 PASS; manual SQL preservation/repeatability and final PostgreSQL validation PASS |
| Agent 1 | `5f235ea344a54c4f2acbf31dbeb8c8c81d5b3a06` | Canonical auth merged second; post-merge build127tests/TypeScript PASS; final live UI auth/guard checks PASS |
| Agent 4 | `b187a107ee4d76e5361808e778cebe8a43692d8b` | Builder merged third while Studio finalized independently; combined backend197 PASS; all properties retained |
| Coordinator | `cf5f3db1d27d5035807cf81f475f9f3b426c199f` | Real Scene counts implemented across every mapping, Swagger/contracts updated; full backend198 PASS plus actual PostgreSQL count create/move/delete/isolation checks |
| Agent 3 | `7286816dbf4b43e50b3450aa0da4adf68642711d` | Canonical auth verified as ancestor; Studio-only delivery merged last; final build164tests/TypeScript and production browser persistent CRUD/reorder/refresh/deletes PASS |

No textual merge conflicts occurred. Shared application properties were auto-merged and inspected individually; strict JSON settings, multipart/storage configuration and existing Swagger settings all survive. No duplicate auth implementation was introduced. Production Studio resolves only HTTP; fixtures remain test-only. Independent source branches were not modified by integration.

Final combined verification: 198 backend tests, 164 Angular tests, both image builds, 51 PostgreSQL/API assertions, 26 browser assertions with zero console/runtime errors, eight full-stack restart assertions and transactional SQL repeatability/preservation. See [test report](./WAVE_2_TEST_REPORT.md) for commands and scope. Standalone source PostgreSQL failures caused by missing compiled resources were not counted as passes; fresh normal-lifecycle and combined PostgreSQL checks resolved the integration concern.

Final owner handoffs confirm both published exact SHAs above and clean/synchronized trees. Agent 2 additionally reports 22 targeted PostgreSQL tests passing after resolving generated-resource interference in an isolated source snapshot. That latest author result resolves its earlier environment-run concern; it is kept distinct from integration's own executed PostgreSQL/API checks. Agent 3 confirms no duplicate core/auth/routes/providers/shell diff and the separate finalized alignment dependency. The coordinator implemented and verified the count follow-up on integration only; the independent source contract's pending-wiring statement remains historically correct for that source commit.

**Remaining coordination:** no unfinished agent task or mandatory count wiring remains. Review/publish authorization and target-environment rollout remain with the user: back up database/media, apply reviewed manual SQL, review Hibernate additive story-table updates, provision stable private credentials, and coordinate fixed deployment ports/names. Public fixtures, sessions/publication/versioning, Angular story/media editing, orphan cleanup, health-aware container startup and broad load/accessibility testing remain explicitly separate limitations/work. Own audit containers are stopped and volumes retained; no integration push/main merge occurred.
