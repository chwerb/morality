# MORALITY — Wave 2 integration report

Date: 2026-12-04. Repository: https://github.com/chwerb/morality.

**Current final verdict: READY WITH KNOWN LIMITATIONS.** All four completed source deliveries are now integrated, actual Scene counts are wired, and combined unit/build, PostgreSQL/API, browser and restart verification passes. See sections 11–13 for the authoritative final state and PR proposal.

**Historical snapshot:** sections 1–10 preserve the initial blocked audit before the agents finalized their commits. Their uncommitted-source, missing-UI and blocked-test statements describe that earlier state only. The resumed integration below supersedes those readiness statements without erasing the original evidence.

Related deliverables: [test evidence](./WAVE_2_TEST_REPORT.md), [coordination tasks](./WAVE_2_COORDINATION_LOG.md).

## 1. Instructions, handover and worktree isolation

Read [AGENTS.md](../../AGENTS.md), [morality-feature](../../.agents/skills/morality-feature/SKILL.md), its architecture/requirements references, [README](../../README.md), [previous frontend QA report](./FRONTEND_INTEGRATION_REPORT.md), [Studio handoff](../../frontend/src/app/features/studio/HANDOFF.md), [public handoff](../../frontend/src/app/features/experiences/INTEGRATION.md) and [authentication contract](../../backend/AUTHENTICATION.md). No separate repository-wide project-handover document was found. Historical handoffs are context, not current readiness claims.

Also read the draft Experience and Story Builder API contracts in the alignment/builder source worktrees. They are not tracked in the integration baseline and must arrive with their source implementations. The auth draft handoff and discoverable source-session context were inspected read-only. Persistent-Studio and builder source turns ended in error states; auth context reports historical validation but no source commit.

The chat initially opened in the clean `agents/integration-orchestrator-phase-plan` worktree at `fcace16`. To honor the explicit assignment, created `C:/Users/sayar/OneDrive/Bureau/morality-orchestrator` using:

```powershell
git worktree add -b integration/wave-2 C:/Users/sayar/OneDrive/Bureau/morality-orchestrator fcace16
```

All subsequent modifications, generated dependencies/build outputs, test scripts and local commits are confined to that integration worktree. Commands explicitly select it. Other source worktrees were only read; no stashing, resets, source commits, branch deletions, main edits, pushes or remote PRs occurred. Session messaging is supported but no corrective messages were sent to the independent source sessions: their branches were not authorized for modification.

## 2. Initial Git state and source readiness

`git fetch origin` succeeded initially and again before reporting. `origin/main` remained **`fcace16193aeeb187861b0af03fac31ed578d481`**, the merge of previous frontend integration PR #6. Initial integration working tree was clean.

| Source | Latest committed SHA | Compared with initial integration base | Worktree status entries at final audit | Gate |
| --- | --- | --- | --- | --- |
| `feature/api-alignment` | `fcace16193aeeb187861b0af03fac31ed578d481` | 0 ahead / 0 behind | 30 | BLOCKED: implementation/contract/migration uncommitted |
| `feature/auth-ui` | `fcace16193aeeb187861b0af03fac31ed578d481` | 0 ahead / 0 behind | 13 | BLOCKED: auth source/handoff uncommitted |
| `feature/persistent-studio` | `fcace16193aeeb187861b0af03fac31ed578d481` | 0 ahead / 0 behind | 38 | BLOCKED: interrupted/uncommitted delivery; copied auth overlap |
| `feature/story-builder-api` | `fcace16193aeeb187861b0af03fac31ed578d481` | 0 ahead / 0 behind | 8 | BLOCKED: interrupted/untracked implementation/tests/contract |

Counts are `git status --porcelain=v1` entries; an untracked directory is one entry, not one file. `git ls-remote --heads origin` for these four branches and `integration/wave-2` returned no heads. Their new work exists only locally, outside committed refs.

Every source tip is already an ancestor of main because it equals the base. **That does not mean its uncommitted Wave 2 feature is integrated.** The existing backend auth/experience APIs and public/mock Studio frontends were already merged; do not reimport them from their older branches.

### Other local worktrees inventoried

| Worktree basename | Branch | Initial tip |
| --- | --- | --- |
| `morality` | `main` | `fcace16` |
| `morality-api` | `feature/experience-api` | `d153ce3` |
| `morality-auth` | `feature/auth-backend` | `27302f3` |
| `morality-public` | `feature/public-ui` | `2aebc82` |
| `morality-studio` | `feature/studio-ui` | `3aa5179` |
| `frontend-integration-quality-assurance` | `feature/frontend-integration` | `9b1cf28` |
| `integration-orchestrator-phase-plan` | `agents/integration-orchestrator-phase-plan` | `fcace16` |
| `the-docker-containers-doesnt-work-tho` | `agents/the-docker-containers-doesnt-work-tho` | `1bcc63d` |

The four source worktrees are `morality-alignment`, `morality-auth-ui`, `morality-persistence` and `morality-builder`. Local branches also include `feature/design-system`, `feature/docker` and the earlier QA agent branch. A separate Docker-fix worktree contains dirty deployment work; it was not copied or represented as a completed delivery.

## 3. Evidence-based plan and dependencies

The provisional order remains **alignment → auth UI → persistent Studio → story builder**. Actual merge order: **none**, stopped before the first unsafe dependency.

1. Obtain completed, scoped source commits with immutable SHAs, clean status and current test/handoff evidence. Do not stage or copy dirty snapshots from integration.
2. Commit/review this independent audit/deployment patch so the integration tree is clean.
3. Review alignment's DTOs, manual SQL and atomic reorder, then merge and run backend checks.
4. Review auth routes/providers/interceptor/guards, then merge and run frontend/auth checks.
5. Reconcile persistent Studio's copied auth files, map the approved DTOs and preserve fixture-backed tests only in tests; merge and run real persistent CRUD/reload checks.
6. Review graph/media code, preserve both property changes and add real scene-count queries; merge and test relationships/deletion/graph/media behavior.
7. Execute full integrated browser/PostgreSQL/Docker security and regression checks before declaring PR readiness. No push or main merge is authorized.

Key contract decisions and exact per-agent tasks are in the [coordination log](./WAVE_2_COORDINATION_LOG.md). In particular:

- Actual management base is `/api/experiences`, not the old proposed `/api/studio/experiences`. DTOs are flat; the UI adapter must assemble aggregates.
- Backend role/status values are uppercase; UI values are lowercase. Nullable legacy metadata/counts must remain truthful.
- Authentication is bearer JWT through `/api/auth/register`, `/login` and `/me`; no refresh-token endpoint exists. Backend identity owns resources.
- Atomic chapter reorder is one `PUT .../chapters/reorder`, not a sequence of position updates.
- Auth and persistent Studio drafts overlap routes, route tests, providers, dev proxy, core auth and Studio layout. Much copied content is identical, but persistence route tests add explicit fixture providers; preserve those differences.
- Alignment adds strict Jackson number/enum parsing; builder adds multipart overhead allowance/media root in the same properties file. Preserve both.
- Builder introduces real scenes while alignment DTO scene counts remain null. Add DB-derived Experience/Chapter scene counts after builder lands, with create/move/delete tests; never invent counters.
- Protected media needs authenticated Blob fetching. API adapters must normalize both security ApiError and business ProblemDetail responses.

## 4. Merges and conflicts

No Wave 2 merge command was issued and no merge commits or unmerged paths were created. There were **no actual Git conflicts to resolve**. Shared-file draft overlaps above are anticipated integration conflicts, not resolved conflicts. No wholesale ours/theirs selection was used.

For each eventual source merge, require clean status, exact SHA, ancestry/diff review and completed handoff first; inspect every conflict separately, validate the resulting increment and record the merge result before proceeding.

## 5. Concrete bug fixed and changed files

The baseline backend requires a Base64 JWT signing key of at least 32 decoded random bytes, but Compose did not pass `JWT_SECRET` into the container. Fixed only this deployment boundary; no auth/security/business code was changed.

| File | Change |
| --- | --- |
| [docker-compose.yml](../../docker-compose.yml) | Required `JWT_SECRET` pass-through using Compose fail-fast interpolation; no default key |
| [.env.example](../../.env.example) | Empty required key placeholder and generation guidance; no credential value |
| [README.md](../../README.md) | PowerShell secure key generation, existing environment/database preservation and rotation/restart implications |
| [WAVE_2_INTEGRATION_REPORT.md](./WAVE_2_INTEGRATION_REPORT.md) | Audit, plan, outcomes, limitations and proposed PR scope |
| [WAVE_2_TEST_REPORT.md](./WAVE_2_TEST_REPORT.md) | Actual checks and failure/blocker classifications |
| [WAVE_2_COORDINATION_LOG.md](./WAVE_2_COORDINATION_LOG.md) | Dependencies and precise corrective source tasks |

No application source, tests, manifests, lockfiles or dependency versions were modified. Test scripts/logs/build output and generated test credentials are ignored scratch, not deliverables or staged files.

## 6. Verification achieved

- **PASS:** Angular production build/template compilation; app/spec TypeScript checks; 61 tests in 15 files.
- **PASS:** Java 21 Maven `verify`; 106 tests in 8 classes, no failures/errors/skips. JPA integration tests use isolated H2, not PostgreSQL.
- **PASS:** frontend/backend Docker images build. Isolated PostgreSQL 17/backend/Nginx stack starts with external generated test credentials; missing key is rejected before startup.
- **PASS:** 32 real HTTP baseline smoke assertions through Nginx or Swagger's backend origin, including auth, validation, ownership, CRUD and relationship failures.
- **PASS:** account/JWT, experience, chapter and character survive complete test-stack stop/start; database queries show two dedicated writers and one retained experience/chapter/character. Media-mount sentinel survives too, but this is not media endpoint verification.
- **PASS:** baseline public catalogue/details, three layout shells and known Studio placeholder routes render; no browser runtime/console errors in nine route snapshots.
- **FAIL:** unauthenticated browser access to `/studio` and new-experience form is allowed in baseline. `/login` and `/register` fall back home. The needed auth UI is not committed/integrated.
- **BLOCKED:** integrated authenticated persistent Studio/reorder/scene/block/choice/media workflows. Passing backend baseline tests cannot substitute for these.

Full commands, limitations and failed tooling checks are in the [test report](./WAVE_2_TEST_REPORT.md).

## 7. Docker coordination and security/regression review

Existing `morality-*` services belong to the original main worktree; agent test databases occupy ports 55432/55433. They were not restarted, rebuilt under their image names or otherwise controlled. New test images/project/container names use `morality-wave2-audit`; override host ports are loopback 14302/18082/55434. Fixed production container names were overridden because project name alone does not isolate them.

The isolated stack was stopped after verification. Its containers and `morality-wave2-audit_postgres_data` / `morality-wave2-audit_media_data` volumes are retained; no volume deletion occurred. Local ignored environment/fixture files contain generated test-only values and were excluded from commits. Existing application data and main/source refs remain unchanged.

JWT/ownership checks remain authoritative and were not weakened. Baseline code inspection and HTTP tests found no ownership bypass in the exercised APIs. Token origin scoping, Studio guards, scene/media boundaries and upload safeguards in source drafts were inspected but not certified as integrated behavior. A private-key/GitHub/OpenAI-secret pattern search found no matches in searched non-generated files; that limited check is not an exhaustive secrets audit. No real secret is present in the patch.

Existing public previews, player shell and Studio media alias are preserved, not reinterpreted as complete playback/media features. Baseline Studio remains intentionally mock-backed until Agent 3 arrives. Backend/frontend containers have no declared Docker healthchecks; actual HTTP readiness was checked, while PostgreSQL's existing healthcheck was healthy. Unrelated deployment refactoring was not added.

## 8. Database migration implications

This integration patch makes **no schema changes**. The baseline uses Hibernate `ddl-auto=update`; dedicated PostgreSQL verification never touched existing databases.

The alignment draft has additive, repeatable manual SQL with explicit legacy `DRAFT`/`SUPPORTING` backfills. There is no migration runner, so its filename does not mean it executes at startup. Require backup, reviewed execution order, preservation/repeatability tests and documentation before applying it. Builder adds scene/block/choice/media/configuration tables via existing schema-update behavior; its rollout and existing-data compatibility remain unverified. Back up PostgreSQL and media together. Never reset volumes to resolve schema errors.

## 9. Remaining actions and final branch status

1. Each agent must complete its [corrective task](./WAVE_2_COORDINATION_LOG.md), commit its own scoped work and supply exact SHAs plus current evidence. No remote push is required for local integration, and none is authorized here.
2. Reaudit those commits against main, then execute the staged merge plan with individual conflict review.
3. Resolve auth-copy/properties/counts seams; apply reviewed SQL only to backed-up intended databases.
4. Rerun the full integrated test matrix, especially guarded Studio, reload persistence, atomic reorder, ownership and graph/media endpoints.
5. Only then reassess PR readiness; separately obtain approval for remote publication/main integration.

The final integration branch contains only the six-file local audit/JWT patch above on parent `fcace16`; no Wave 2 feature merge. It has no upstream and is not published. The main and all source refs retain their recorded SHAs. Final Git/commit evidence is checked when saving this report; the exact resulting local commit is reported in the coordinator's final response.

For the oral presentation: Angular DI swaps repositories, HttpClient/interceptors carry authenticated requests, guards control navigation but not server access, and Spring services/transactions enforce ownership and ordering. Compose must explicitly pass environment secrets to the Java process. These concepts explain the integration seams without pretending unfinished features are delivered.

Suggested local commit: `fix(integration): audit wave 2 readiness and provision JWT`.

## 10. Recommended Pull Request description

**Do not publish as a completed Wave 2 feature integration.** If a separate audit/deployment PR is desired after authorization:

> **Title:** Audit Wave 2 readiness and wire required JWT configuration
>
> - Record branch readiness, contract dependencies, corrective tasks and reproducible baseline QA.
> - Pass externally provisioned JWT_SECRET through Compose; reject missing configuration without a fallback key.
> - Preserve all source work, main, database/media volumes and existing UI behavior.
>
> **Verification:** Angular production build + 61 tests; Maven verify + 106 tests; Docker image builds; isolated PostgreSQL/Nginx/backend startup; 32 baseline API assertions; restart persistence and public/layout browser smoke checks.
>
> **Blocking limitations:** zero Wave 2 source commits delivered; Studio remains unguarded/mock-backed, login/register UI unavailable, reorder and story/media APIs not integrated. See the three Wave 2 reports. This is not a completed full-stack Wave 2 release.

## 11. Final resumed integration — authoritative outcome

The agents subsequently completed and published their own branches. Fresh fetches, clean source status, immutable source diffs/contracts and independent backend/frontend/security reviews allowed integration to resume. No dirty snapshots were imported. Canonical auth is an ancestor of the Studio delivery; the copied auth draft was intentional approved reuse, not competing services.

### Delivered sources and actual merge sequence

| Order | Source | Exact source SHA | Local merge commit | Post-merge evidence |
| --- | --- | --- | --- | --- |
| 1 | `feature/api-alignment` | `38733d33579fa1e58e0de59fd8956605c0f6ea79` | `ff94b76aea5fea6a03251f9a8d8b89f895fec394` | Maven verify: 151 tests and packaging PASS |
| 2 | `feature/auth-ui` | `5f235ea344a54c4f2acbf31dbeb8c8c81d5b3a06` | `77bee1e6de6cbe7e3b6ba9069379769f86bb9ce1` | Production build, 127 tests and app/spec TypeScript PASS |
| 3 | `feature/story-builder-api` | `b187a107ee4d76e5361808e778cebe8a43692d8b` | `c652e40a5299db69d37ba197d96590034439c3e7` | Combined pre-glue Maven verify: 197 tests PASS |
| — | Integration-owned Scene counts | — | `cf5f3db1d27d5035807cf81f475f9f3b426c199f` | Combined Maven verify: 198 tests, 18 classes, packaging PASS |
| 4 | `feature/persistent-studio` | `7286816dbf4b43e50b3450aa0da4adf68642711d` | `230cc21b8b29cc7d6c7f1aed653b0a5bad72634b` | Final production build, 164 tests / 24 files, app/spec TypeScript PASS |

Builder moved ahead of Studio because Studio was still unfinished when the three other committed deliveries became ready; builder depends on the backend, not the frontend adapter. Studio then arrived with reviewed auth ancestry and a Studio-only diff. Before every merge the integration tree was clean; each source was checked for ancestry and scoped changes. All four source tips are now verified ancestors of integration HEAD.

**Conflicts:** no textual conflicts occurred in any merge. Git auto-merged the shared backend properties; manual inspection confirmed both strict Jackson flags, 10MB file/12MB request limits, persistent media root and existing Swagger configuration survived. Auth providers/routes/layouts have one canonical implementation; Studio's additional HTTP/test fixtures were preserved. No blanket ours/theirs resolution was used.

### Integration-owned fixes and semantics

Besides the earlier required JWT pass-through, the only application glue is the real Scene count mapping. Constructor-injected SceneRepository counts through `Scene -> Chapter -> Experience`, with existing ownership gates before count access. Experience list/get/create/update and Chapter list/get/create/update/reorder all use centralized response mapping. DTOs expose real numeric counts, including zero for empty sets; no count column, fabricated data or additional endpoint was introduced. Compatibility constructors remain for existing Java callers, while production responses always supply repository counts.

Existing null-count tests were strengthened to numeric-zero assertions. Real HTTP/JPA regressions exercise create/move/delete effects, an unrelated empty owned experience, metadata/reorder response paths, foreign-writer denial and wrong-parent rejection. Swagger and both API contracts distinguish the historical standalone alignment null state from the implemented combined state. This task is **closed by code and executed tests**, not merely by merging Scene entities.

### Final functionality and test evidence

- **PASS:** 198 backend tests / 18 classes and packaging; final backend tree is unchanged by the later frontend-only Studio merge.
- **PASS:** final Angular production/template build, both TypeScript checks and 164 tests / 24 files.
- **PASS:** final frontend/backend Docker builds and isolated PostgreSQL 17.12/backend/Nginx startup with externally generated JWT/database test values.
- **PASS:** 51 combined PostgreSQL-backed API assertions: metadata, roles, coercion validation, atomic reorder/rollback, real counts, graph readiness, nested ownership/boundaries, protected PNG upload/download and deletion-reference conflicts, spoof rejection and all 26 story/media/graph OpenAPI operations.
- **PASS:** 26 production-browser assertions with zero console/runtime errors: public/detail/player shell regression, anonymous/post-logout guards, UI registration/login/logout, authenticated `/me` restoration, 320px auth layout, real empty dashboard, experience/chapter/character create/edit, one-request reorder, refresh persistence and confirmed deletes. No Studio mock fallback is present.
- **PASS:** eight checks after complete isolated stack stop/start: account login, graph/start, counts, metadata, chapter edits/order, narrative role, byte-identical PNG and graph readiness.
- **PASS:** manual alignment SQL executed twice transactionally on the existing dedicated baseline PostgreSQL fixture; original IDs/content/ownership/relationships/order/timestamps and users preserved, explicit DRAFT/SUPPORTING defaults applied and legacy metadata retained as null.

The initial unguarded/missing-auth/mock-backed observations are **resolved** in the final combined state. Source alignment's later failed PostgreSQL attempt had missing compiled main resources; a fresh exact-commit Maven lifecycle and the independent final PostgreSQL/API/migration checks passed. Its failed attempt remains recorded rather than relabeled successful. All exact commands and limitations are in the latest section of the [test report](./WAVE_2_TEST_REPORT.md).

### Security, logs and deployment boundaries

Final review confirms one scoped bearer interceptor, restored-session validation, parent/child guards, unchanged backend authorization and owner-scoped real requests. Protected media remains authenticated; cross-experience scene/start/move references fail. Production mock references are absent outside tests; public catalogue fixtures remain intentionally separate from private writer APIs. Limited added-line secret scanning found no matching embedded signing/private/provider key; no generated credentials are tracked.

Own running image IDs matched freshly built tags. JWT presence/Base64/decoded length was inspected without printing the value; database/media writable mounts matched the intended volumes. Nginx syntax, direct health, proxied health, frontend HTML and database readiness all passed. Logs contained three expected foreign-key failures from negative reference tests and seven transient Nginx 502/connect-refused entries during startup/restart, resolved once backend readiness returned 200. Backend/frontend still lack configured Docker healthchecks; current readiness was verified by HTTP, not invented Docker HEALTHY states.

All audit containers are stopped after verification; own test volumes remain. No shared/main/agent database or media volume was deleted or used for new integration fixtures. Main/origin-main remain `fcace16193aeeb187861b0af03fac31ed578d481`; source branches were authored/published by their owners, not modified by this coordinator. Integration is local, has no upstream, and was not pushed or used to create/merge a remote PR.

### Remaining limitations and exact next actions

No unfinished source delivery or failing final integration check remains. Readiness is for **review of this Wave 2 authoring scope**, not a claim that the whole product is complete.

1. Review the integration diff and PR proposal below. Separately authorize remote publication; no push/main merge is assumed.
2. Before deployment to an existing non-test database, back up PostgreSQL and media together, stop writers, apply the reviewed manual alignment SQL and verify retained records. Story tables still use existing Hibernate schema update; review that additive rollout against the backed-up target. The dedicated test migration does not migrate production.
3. Provision stable private JWT and intended database credentials. Use coordinated ports/container names; default fixed names collide with the existing stack. Only PostgreSQL has a declared container healthcheck, so retain readiness/retry checks or schedule a separate health-aware deployment improvement.
4. Keep publication, real player sessions/replay/versioning and public catalogue persistence unavailable until their own contracts/features are delivered. Public previews/player/media-navigation placeholders are preserved; there is no Angular story designer/media library in this backend foundation.
5. Media orphan sweeping, distributed filesystem/database transactions, load/concurrency benchmarks and a full accessibility/cross-browser audit remain outside the completed checks. Actual images, references and restart persistence were verified; broader guarantees are not claimed.

## 12. Final recommended Pull Request description

> **Title:** Integrate authenticated persistent Studio and story-builder APIs
>
> **Summary**
> - Integrate API metadata/roles/atomic ordering, canonical Angular auth, persistent Studio CRUD and secured scene/block/choice/graph/media APIs.
> - Preserve public/player routing and shared design conventions; production Studio uses HTTP exclusively.
> - Wire database-derived Scene counts into every Experience/Chapter response path with ownership and regression coverage.
> - Pass required external JWT configuration through Compose; document migration/storage and integration evidence.
>
> **Verification**
> - Angular production/template build, app/spec TypeScript and 164 tests pass.
> - Maven verify passes 198 tests plus packaging.
> - Both Docker images build; isolated PostgreSQL/Nginx/backend startup and schema preservation pass.
> - 51 combined API, 26 production-browser and eight restart assertions pass, including graph and byte-identical media persistence.
>
> **Known limitations / rollout**
> - Apply reviewed manual metadata SQL to a backed-up target; story-table rollout still uses Hibernate update.
> - Public catalogue remains preview fixtures; publishing, sessions/replay and Angular graph/media editors are not delivered here.
> - Existing fixed deployment names/ports need coordination; backend/frontend healthchecks, orphan sweeping and broader load/accessibility testing are separate work.
>
> Evidence: Wave 2 integration/test/coordination reports. Proposed for review only; no remote publication/main merge performed.

## 13. Complete changed-file inventory

The following tracked inventory is generated from `git diff --name-status fcace16 HEAD` at the final integrated source. It includes imported features, integration glue, contracts and reports. There are 129 changed paths; rename rows retain their original path. Final report-only edits do not add paths. No credential file, generated artifact, dependency manifest or lockfile is included.

| Git status | Path relative to repository root |
| --- | --- |
| M | [.env.example](../../.env.example) |
| M | [README.md](../../README.md) |
| M | [backend/src/main/java/com/morality/backend/chapter/Chapter.java](../../backend/src/main/java/com/morality/backend/chapter/Chapter.java) |
| M | [backend/src/main/java/com/morality/backend/chapter/ChapterController.java](../../backend/src/main/java/com/morality/backend/chapter/ChapterController.java) |
| A | [backend/src/main/java/com/morality/backend/chapter/ChapterReorderRequest.java](../../backend/src/main/java/com/morality/backend/chapter/ChapterReorderRequest.java) |
| M | [backend/src/main/java/com/morality/backend/chapter/ChapterRepository.java](../../backend/src/main/java/com/morality/backend/chapter/ChapterRepository.java) |
| M | [backend/src/main/java/com/morality/backend/chapter/ChapterResponse.java](../../backend/src/main/java/com/morality/backend/chapter/ChapterResponse.java) |
| M | [backend/src/main/java/com/morality/backend/chapter/ChapterService.java](../../backend/src/main/java/com/morality/backend/chapter/ChapterService.java) |
| M | [backend/src/main/java/com/morality/backend/character/Character.java](../../backend/src/main/java/com/morality/backend/character/Character.java) |
| M | [backend/src/main/java/com/morality/backend/character/CharacterController.java](../../backend/src/main/java/com/morality/backend/character/CharacterController.java) |
| M | [backend/src/main/java/com/morality/backend/character/CharacterRepository.java](../../backend/src/main/java/com/morality/backend/character/CharacterRepository.java) |
| M | [backend/src/main/java/com/morality/backend/character/CharacterRequest.java](../../backend/src/main/java/com/morality/backend/character/CharacterRequest.java) |
| M | [backend/src/main/java/com/morality/backend/character/CharacterResponse.java](../../backend/src/main/java/com/morality/backend/character/CharacterResponse.java) |
| A | [backend/src/main/java/com/morality/backend/character/CharacterRole.java](../../backend/src/main/java/com/morality/backend/character/CharacterRole.java) |
| M | [backend/src/main/java/com/morality/backend/character/CharacterService.java](../../backend/src/main/java/com/morality/backend/character/CharacterService.java) |
| M | [backend/src/main/java/com/morality/backend/experience/Experience.java](../../backend/src/main/java/com/morality/backend/experience/Experience.java) |
| M | [backend/src/main/java/com/morality/backend/experience/ExperienceApiExceptionHandler.java](../../backend/src/main/java/com/morality/backend/experience/ExperienceApiExceptionHandler.java) |
| M | [backend/src/main/java/com/morality/backend/experience/ExperienceController.java](../../backend/src/main/java/com/morality/backend/experience/ExperienceController.java) |
| M | [backend/src/main/java/com/morality/backend/experience/ExperienceRepository.java](../../backend/src/main/java/com/morality/backend/experience/ExperienceRepository.java) |
| M | [backend/src/main/java/com/morality/backend/experience/ExperienceRequest.java](../../backend/src/main/java/com/morality/backend/experience/ExperienceRequest.java) |
| M | [backend/src/main/java/com/morality/backend/experience/ExperienceResponse.java](../../backend/src/main/java/com/morality/backend/experience/ExperienceResponse.java) |
| M | [backend/src/main/java/com/morality/backend/experience/ExperienceService.java](../../backend/src/main/java/com/morality/backend/experience/ExperienceService.java) |
| A | [backend/src/main/java/com/morality/backend/experience/ExperienceStatus.java](../../backend/src/main/java/com/morality/backend/experience/ExperienceStatus.java) |
| A | [backend/src/main/java/com/morality/backend/media/MediaAsset.java](../../backend/src/main/java/com/morality/backend/media/MediaAsset.java) |
| A | [backend/src/main/java/com/morality/backend/media/MediaAssetRepository.java](../../backend/src/main/java/com/morality/backend/media/MediaAssetRepository.java) |
| A | [backend/src/main/java/com/morality/backend/media/MediaAssetResponse.java](../../backend/src/main/java/com/morality/backend/media/MediaAssetResponse.java) |
| A | [backend/src/main/java/com/morality/backend/media/MediaController.java](../../backend/src/main/java/com/morality/backend/media/MediaController.java) |
| A | [backend/src/main/java/com/morality/backend/media/MediaExceptionHandler.java](../../backend/src/main/java/com/morality/backend/media/MediaExceptionHandler.java) |
| A | [backend/src/main/java/com/morality/backend/media/MediaService.java](../../backend/src/main/java/com/morality/backend/media/MediaService.java) |
| A | [backend/src/main/java/com/morality/backend/media/MediaStorage.java](../../backend/src/main/java/com/morality/backend/media/MediaStorage.java) |
| A | [backend/src/main/java/com/morality/backend/story/Appearance.java](../../backend/src/main/java/com/morality/backend/story/Appearance.java) |
| A | [backend/src/main/java/com/morality/backend/story/BlockController.java](../../backend/src/main/java/com/morality/backend/story/BlockController.java) |
| A | [backend/src/main/java/com/morality/backend/story/BlockType.java](../../backend/src/main/java/com/morality/backend/story/BlockType.java) |
| A | [backend/src/main/java/com/morality/backend/story/Choice.java](../../backend/src/main/java/com/morality/backend/story/Choice.java) |
| A | [backend/src/main/java/com/morality/backend/story/ChoiceController.java](../../backend/src/main/java/com/morality/backend/story/ChoiceController.java) |
| A | [backend/src/main/java/com/morality/backend/story/ChoiceRepository.java](../../backend/src/main/java/com/morality/backend/story/ChoiceRepository.java) |
| A | [backend/src/main/java/com/morality/backend/story/Scene.java](../../backend/src/main/java/com/morality/backend/story/Scene.java) |
| A | [backend/src/main/java/com/morality/backend/story/SceneBlock.java](../../backend/src/main/java/com/morality/backend/story/SceneBlock.java) |
| A | [backend/src/main/java/com/morality/backend/story/SceneBlockRepository.java](../../backend/src/main/java/com/morality/backend/story/SceneBlockRepository.java) |
| A | [backend/src/main/java/com/morality/backend/story/SceneController.java](../../backend/src/main/java/com/morality/backend/story/SceneController.java) |
| A | [backend/src/main/java/com/morality/backend/story/SceneRepository.java](../../backend/src/main/java/com/morality/backend/story/SceneRepository.java) |
| A | [backend/src/main/java/com/morality/backend/story/SceneType.java](../../backend/src/main/java/com/morality/backend/story/SceneType.java) |
| A | [backend/src/main/java/com/morality/backend/story/StoryApiExceptionHandler.java](../../backend/src/main/java/com/morality/backend/story/StoryApiExceptionHandler.java) |
| A | [backend/src/main/java/com/morality/backend/story/StoryDtos.java](../../backend/src/main/java/com/morality/backend/story/StoryDtos.java) |
| A | [backend/src/main/java/com/morality/backend/story/StoryService.java](../../backend/src/main/java/com/morality/backend/story/StoryService.java) |
| A | [backend/src/main/java/com/morality/backend/storygraph/GraphDtos.java](../../backend/src/main/java/com/morality/backend/storygraph/GraphDtos.java) |
| A | [backend/src/main/java/com/morality/backend/storygraph/StoryConfiguration.java](../../backend/src/main/java/com/morality/backend/storygraph/StoryConfiguration.java) |
| A | [backend/src/main/java/com/morality/backend/storygraph/StoryConfigurationRepository.java](../../backend/src/main/java/com/morality/backend/storygraph/StoryConfigurationRepository.java) |
| A | [backend/src/main/java/com/morality/backend/storygraph/StoryGraphController.java](../../backend/src/main/java/com/morality/backend/storygraph/StoryGraphController.java) |
| A | [backend/src/main/java/com/morality/backend/storygraph/StoryGraphService.java](../../backend/src/main/java/com/morality/backend/storygraph/StoryGraphService.java) |
| A | [backend/src/main/java/com/morality/backend/storygraph/StoryGraphValidator.java](../../backend/src/main/java/com/morality/backend/storygraph/StoryGraphValidator.java) |
| M | [backend/src/main/resources/application.properties](../../backend/src/main/resources/application.properties) |
| A | [backend/src/main/resources/db/migration/manual/V002__align_experience_metadata.sql](../../backend/src/main/resources/db/migration/manual/V002__align_experience_metadata.sql) |
| A | [backend/src/test/java/com/morality/backend/chapter/ChapterReorderIntegrationTest.java](../../backend/src/test/java/com/morality/backend/chapter/ChapterReorderIntegrationTest.java) |
| M | [backend/src/test/java/com/morality/backend/chapter/ChapterServiceTest.java](../../backend/src/test/java/com/morality/backend/chapter/ChapterServiceTest.java) |
| A | [backend/src/test/java/com/morality/backend/character/CharacterRoleIntegrationTest.java](../../backend/src/test/java/com/morality/backend/character/CharacterRoleIntegrationTest.java) |
| M | [backend/src/test/java/com/morality/backend/character/CharacterServiceTest.java](../../backend/src/test/java/com/morality/backend/character/CharacterServiceTest.java) |
| A | [backend/src/test/java/com/morality/backend/experience/ExperienceAlignmentIntegrationTest.java](../../backend/src/test/java/com/morality/backend/experience/ExperienceAlignmentIntegrationTest.java) |
| A | [backend/src/test/java/com/morality/backend/experience/ExperienceMigrationTest.java](../../backend/src/test/java/com/morality/backend/experience/ExperienceMigrationTest.java) |
| M | [backend/src/test/java/com/morality/backend/experience/ExperienceServiceTest.java](../../backend/src/test/java/com/morality/backend/experience/ExperienceServiceTest.java) |
| A | [backend/src/test/java/com/morality/backend/media/MediaIntegrationTest.java](../../backend/src/test/java/com/morality/backend/media/MediaIntegrationTest.java) |
| A | [backend/src/test/java/com/morality/backend/media/MediaServiceTest.java](../../backend/src/test/java/com/morality/backend/media/MediaServiceTest.java) |
| A | [backend/src/test/java/com/morality/backend/media/MediaStorageTest.java](../../backend/src/test/java/com/morality/backend/media/MediaStorageTest.java) |
| A | [backend/src/test/java/com/morality/backend/story/StoryBuilderIntegrationTest.java](../../backend/src/test/java/com/morality/backend/story/StoryBuilderIntegrationTest.java) |
| A | [backend/src/test/java/com/morality/backend/storygraph/StoryGraphIntegrationTest.java](../../backend/src/test/java/com/morality/backend/storygraph/StoryGraphIntegrationTest.java) |
| A | [backend/src/test/java/com/morality/backend/storygraph/StoryGraphValidatorTest.java](../../backend/src/test/java/com/morality/backend/storygraph/StoryGraphValidatorTest.java) |
| M | [docker-compose.yml](../../docker-compose.yml) |
| A | [docs/api/EXPERIENCE_API_CONTRACT.md](../../docs/api/EXPERIENCE_API_CONTRACT.md) |
| A | [docs/api/STORY_BUILDER_API_CONTRACT.md](../../docs/api/STORY_BUILDER_API_CONTRACT.md) |
| A | [docs/reports/PERSISTENT_STUDIO_REPORT.md](../../docs/reports/PERSISTENT_STUDIO_REPORT.md) |
| A | [docs/reports/WAVE_2_COORDINATION_LOG.md](../../docs/reports/WAVE_2_COORDINATION_LOG.md) |
| A | [docs/reports/WAVE_2_INTEGRATION_REPORT.md](../../docs/reports/WAVE_2_INTEGRATION_REPORT.md) |
| A | [docs/reports/WAVE_2_TEST_REPORT.md](../../docs/reports/WAVE_2_TEST_REPORT.md) |
| M | [frontend/angular.json](../../frontend/angular.json) |
| A | [frontend/proxy.conf.json](../../frontend/proxy.conf.json) |
| A | [frontend/src/app/app.auth.spec.ts](../../frontend/src/app/app.auth.spec.ts) |
| M | [frontend/src/app/app.config.ts](../../frontend/src/app/app.config.ts) |
| M | [frontend/src/app/app.routes.spec.ts](../../frontend/src/app/app.routes.spec.ts) |
| M | [frontend/src/app/app.routes.ts](../../frontend/src/app/app.routes.ts) |
| A | [frontend/src/app/core/auth/auth-navigation.spec.ts](../../frontend/src/app/core/auth/auth-navigation.spec.ts) |
| A | [frontend/src/app/core/auth/auth-navigation.ts](../../frontend/src/app/core/auth/auth-navigation.ts) |
| A | [frontend/src/app/core/auth/auth.config.ts](../../frontend/src/app/core/auth/auth.config.ts) |
| A | [frontend/src/app/core/auth/auth.guard.spec.ts](../../frontend/src/app/core/auth/auth.guard.spec.ts) |
| A | [frontend/src/app/core/auth/auth.guard.ts](../../frontend/src/app/core/auth/auth.guard.ts) |
| A | [frontend/src/app/core/auth/auth.interceptor.spec.ts](../../frontend/src/app/core/auth/auth.interceptor.spec.ts) |
| A | [frontend/src/app/core/auth/auth.interceptor.ts](../../frontend/src/app/core/auth/auth.interceptor.ts) |
| A | [frontend/src/app/core/auth/auth.models.ts](../../frontend/src/app/core/auth/auth.models.ts) |
| A | [frontend/src/app/core/auth/auth.service.spec.ts](../../frontend/src/app/core/auth/auth.service.spec.ts) |
| A | [frontend/src/app/core/auth/auth.service.ts](../../frontend/src/app/core/auth/auth.service.ts) |
| A | [frontend/src/app/features/auth/INTEGRATION.md](../../frontend/src/app/features/auth/INTEGRATION.md) |
| A | [frontend/src/app/features/auth/auth-errors.ts](../../frontend/src/app/features/auth/auth-errors.ts) |
| A | [frontend/src/app/features/auth/auth-page.css](../../frontend/src/app/features/auth/auth-page.css) |
| A | [frontend/src/app/features/auth/auth-pages.spec.ts](../../frontend/src/app/features/auth/auth-pages.spec.ts) |
| A | [frontend/src/app/features/auth/auth-validation.ts](../../frontend/src/app/features/auth/auth-validation.ts) |
| A | [frontend/src/app/features/auth/login/login.html](../../frontend/src/app/features/auth/login/login.html) |
| A | [frontend/src/app/features/auth/login/login.ts](../../frontend/src/app/features/auth/login/login.ts) |
| A | [frontend/src/app/features/auth/register/register.html](../../frontend/src/app/features/auth/register/register.html) |
| A | [frontend/src/app/features/auth/register/register.ts](../../frontend/src/app/features/auth/register/register.ts) |
| M | [frontend/src/app/features/studio/HANDOFF.md](../../frontend/src/app/features/studio/HANDOFF.md) |
| M | [frontend/src/app/features/studio/chapters/chapter-manager.html](../../frontend/src/app/features/studio/chapters/chapter-manager.html) |
| M | [frontend/src/app/features/studio/chapters/chapter-manager.ts](../../frontend/src/app/features/studio/chapters/chapter-manager.ts) |
| M | [frontend/src/app/features/studio/characters/character-manager.html](../../frontend/src/app/features/studio/characters/character-manager.html) |
| M | [frontend/src/app/features/studio/characters/character-manager.ts](../../frontend/src/app/features/studio/characters/character-manager.ts) |
| M | [frontend/src/app/features/studio/components/character-form.ts](../../frontend/src/app/features/studio/components/character-form.ts) |
| A | [frontend/src/app/features/studio/components/confirm-dialog.ts](../../frontend/src/app/features/studio/components/confirm-dialog.ts) |
| M | [frontend/src/app/features/studio/components/experience-card.ts](../../frontend/src/app/features/studio/components/experience-card.ts) |
| M | [frontend/src/app/features/studio/components/experience-form.ts](../../frontend/src/app/features/studio/components/experience-form.ts) |
| A | [frontend/src/app/features/studio/components/studio-deletion.spec.ts](../../frontend/src/app/features/studio/components/studio-deletion.spec.ts) |
| M | [frontend/src/app/features/studio/components/studio-forms.spec.ts](../../frontend/src/app/features/studio/components/studio-forms.spec.ts) |
| A | [frontend/src/app/features/studio/components/studio-http.spec.ts](../../frontend/src/app/features/studio/components/studio-http.spec.ts) |
| M | [frontend/src/app/features/studio/dashboard/dashboard.spec.ts](../../frontend/src/app/features/studio/dashboard/dashboard.spec.ts) |
| M | [frontend/src/app/features/studio/dashboard/dashboard.ts](../../frontend/src/app/features/studio/dashboard/dashboard.ts) |
| M | [frontend/src/app/features/studio/models/studio.models.ts](../../frontend/src/app/features/studio/models/studio.models.ts) |
| A | [frontend/src/app/features/studio/services/http-studio-data.spec.ts](../../frontend/src/app/features/studio/services/http-studio-data.spec.ts) |
| A | [frontend/src/app/features/studio/services/http-studio-data.ts](../../frontend/src/app/features/studio/services/http-studio-data.ts) |
| A | [frontend/src/app/features/studio/services/studio-data.ts](../../frontend/src/app/features/studio/services/studio-data.ts) |
| A | [frontend/src/app/features/studio/services/studio-error.ts](../../frontend/src/app/features/studio/services/studio-error.ts) |
| M | [frontend/src/app/features/studio/services/studio-workspace-state.ts](../../frontend/src/app/features/studio/services/studio-workspace-state.ts) |
| R086 | [frontend/src/app/features/studio/services/testing/mock-studio-data.spec.ts](../../frontend/src/app/features/studio/services/testing/mock-studio-data.spec.ts) (from `frontend/src/app/features/studio/services/mock-studio-data.spec.ts`) |
| R088 | [frontend/src/app/features/studio/services/testing/mock-studio-data.ts](../../frontend/src/app/features/studio/services/testing/mock-studio-data.ts) (from `frontend/src/app/features/studio/services/mock-studio-data.ts`) |
| M | [frontend/src/app/features/studio/studio.routes.spec.ts](../../frontend/src/app/features/studio/studio.routes.spec.ts) |
| M | [frontend/src/app/features/studio/workspace/experience-editor.ts](../../frontend/src/app/features/studio/workspace/experience-editor.ts) |
| M | [frontend/src/app/features/studio/workspace/experience-workspace.html](../../frontend/src/app/features/studio/workspace/experience-workspace.html) |
| M | [frontend/src/app/features/studio/workspace/experience-workspace.ts](../../frontend/src/app/features/studio/workspace/experience-workspace.ts) |
| A | [frontend/src/app/layouts/studio-layout/studio-account.ts](../../frontend/src/app/layouts/studio-layout/studio-account.ts) |
| M | [frontend/src/app/layouts/studio-layout/studio-layout.css](../../frontend/src/app/layouts/studio-layout/studio-layout.css) |
| M | [frontend/src/app/layouts/studio-layout/studio-layout.html](../../frontend/src/app/layouts/studio-layout/studio-layout.html) |
| M | [frontend/src/app/layouts/studio-layout/studio-layout.spec.ts](../../frontend/src/app/layouts/studio-layout/studio-layout.spec.ts) |
| M | [frontend/src/app/layouts/studio-layout/studio-layout.ts](../../frontend/src/app/layouts/studio-layout/studio-layout.ts) |
