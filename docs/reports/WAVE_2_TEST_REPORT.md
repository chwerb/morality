# MORALITY — Wave 2 test report

Date: 2026-12-04. Branch/worktree: `integration/wave-2` / `C:/Users/sayar/OneDrive/Bureau/morality-orchestrator`.

**LATEST STATUS: READY WITH KNOWN LIMITATIONS.** All four source implementations are now committed and merged. Final integrated checks passed: **198 backend tests, 164 frontend tests, 51 PostgreSQL/API assertions, 8 restart-persistence assertions and 26 production-browser assertions with zero captured browser errors**. See [section 7](#7-final-integrated-verification-supersedes-the-initial-audit) for the authoritative final results, tested commits and limitations.

**Historical initial audit only — sections 1–6:** tested `fcace16193aeeb187861b0af03fac31ed578d481` plus the independent Compose JWT correction. At that time the acceptance verdict was **BLOCKED** because all four source refs equaled the base and the implementations were uncommitted. Those initial failures/blockers are retained as chronological evidence, **not current unresolved results**. The missing authentication, persistent Studio, alignment and story/media implementations were subsequently delivered and verified in section 7.

Vocabulary: **PASS** = executed expectation met; **FAIL** = executed expectation unmet; **BLOCKED** = prerequisite absent; **NOT TESTED** = not executed. Inspection findings are labeled as such.

## 1. Tooling and baseline commands (historical initial audit)

Commands ran in the integration worktree; frontend/backend commands use their respective subdirectories. Versions: Node 24.18.0, npm 11.16.0, Java 21.0.13.1, Maven wrapper 3.10.2; Angular core 22.3.2, CLI 22.3.0, TypeScript 6.0.3, Vitest 5.1.2. Docker engine 29.9.3; Compose v5.7.0. No dependency version changes.

| Command | Status | Actual result |
| --- | --- | --- |
| `git fetch origin` (initial and final audit) | PASS | main stayed `fcace16` |
| `git status --short --branch`, `git branch -avv`, `git worktree list`, `git log` | PASS | Clean initial integration tree; inventoried source/other worktrees |
| `git rev-list --left-right --count fcace16...<source>` (all four sources) | PASS | Each `0 0`; no Wave 2 source commits |
| `git merge-base --is-ancestor <source> origin/main` (all four) | PASS | Exit 0 because source tips equal base; not feature-completion proof |
| `git ls-remote --heads origin feature/api-alignment feature/auth-ui feature/persistent-studio feature/story-builder-api integration/wave-2` | PASS | No matching remote heads |
| `npm ci --no-audit --no-fund` | PASS | 299 packages installed from existing lockfile; warning about four package install scripts, no installation/build failure |
| `npm run build -- --configuration production` | PASS | Exit 0; production/template compilation; initial bundle 298.05 kB, no budget warning |
| `npm test -- --watch=false` | PASS | 61 tests, 15 files; exit 0 |
| `npx tsc --noEmit --project tsconfig.app.json` | PASS | Exit 0 |
| `npx tsc --noEmit --project tsconfig.spec.json` | PASS | Exit 0 |
| `npm ls @angular/core @angular/cli typescript vitest --depth=0` | PASS | Versions above |
| `.\mvnw.cmd verify` | PASS | BUILD SUCCESS; 106 tests, no failures/errors/skips; executable JAR produced |
| `git diff --check` and final staged whitespace check | PASS | No whitespace errors |
| Report-relative Markdown link validation | PASS | Every relative target in the three new reports resolves |
| `git rev-parse --abbrev-ref --symbolic-full-name '@{u}'` | PASS (negative check) | Expected exit 1: no upstream configured for this unpublished integration branch |

The initial discovery attempted to read nonexistent `backend/README.md` and `backend/src/test/resources/application.properties`; PowerShell reported missing paths. Actual documents/configuration are [AUTHENTICATION.md](../../backend/AUTHENTICATION.md) and [application-default.properties](../../backend/src/test/resources/application-default.properties), subsequently read. No test result was inferred from missing files.

### Backend suite breakdown

| Class | Tests | Status |
| --- | ---: | --- |
| AuthIntegrationTests | 32 | PASS |
| BackendApplicationTests | 1 | PASS |
| ChapterServiceTest | 15 | PASS |
| CharacterServiceTest | 13 | PASS |
| ExperienceApiTest | 23 | PASS |
| ExperienceManagementIntegrationTest | 7 | PASS |
| ExperienceServiceTest | 13 | PASS |
| JwtConfigurationTests | 2 | PASS |
| **Total** | **106** | **PASS** |

Surefire reports are generated under ignored backend build output. Tests use isolated H2 in PostgreSQL compatibility mode and randomized test JWT configuration. Expected duplicate-key test warnings, JVM/Mockito dynamic-agent warnings and Springdoc startup warnings did not cause failures. These tests do not verify the uncommitted alignment/builder implementations or PostgreSQL-specific behavior.

## 2. Docker verification and isolation (historical initial audit)

Existing main-stack containers on 4200/8080/5433 and agent databases on 55432/55433 were inventoried read-only. Their health is not integration evidence. New test containers/images/project use `morality-wave2-audit` and fresh, uniquely prefixed volumes. Test ports are loopback 14302 (Nginx), 18082 (backend), 55434 (PostgreSQL). Listener checks found these ports unused before startup.

Temporary ignored files: `wave2-audit.compose.tmp` and `.env.wave2-audit` in the integration root. The latter holds newly generated random JWT/database test credentials, never printed or staged. Override:

```yaml
services:
  database:
    container_name: morality-wave2-audit-db
    ports: !override
      - "127.0.0.1:55434:5432"
  backend:
    container_name: morality-wave2-audit-backend
    ports: !override
      - "127.0.0.1:18082:8080"
  frontend:
    container_name: morality-wave2-audit-frontend
    ports: !override
      - "127.0.0.1:14302:80"
```

Project naming alone would not override production's fixed container names. The test environment is deliberately different from the normal production port bindings.

| Executed command/check | Status | Actual result |
| --- | --- | --- |
| Initial `docker compose config --quiet` | PASS | Original syntax valid; did not detect omitted JWT pass-through |
| `docker compose config --services` | PASS | database/backend/frontend |
| `docker version`, `docker compose version`, container inventory/JSON label inspection | PASS | Engine available; main-stack ownership identified |
| Initial Go-template container inspection | FAIL | PowerShell quoting caused template error; JSON inspection succeeded instead |
| `docker compose -p morality-wave2-audit build` | PASS | Backend/frontend images built; backend packaging cached, frontend production build executed; Dockerfile backend build skips tests, so Maven verification above is separate |
| After patch: remove process JWT env, then `docker compose config --quiet` | PASS (negative test) | Compose exited **1** with required-JWT message, as expected; no container started |
| `git check-ignore .env.wave2-audit wave2-audit.compose.tmp` | PASS | Both ignored |
| `docker compose --env-file .env.wave2-audit -p morality-wave2-audit -f docker-compose.yml -f wave2-audit.compose.tmp config --quiet` | PASS | Exit 0 with generated external key |
| Same Compose arguments, `up -d --no-build` | PASS | Three isolated services started; database healthy |
| `Invoke-RestMethod http://127.0.0.1:18082/api/health` | PASS | `status: UP`, application Morality |
| `docker exec morality-wave2-audit-frontend nginx -t` | PASS | Nginx configuration valid |
| `docker exec morality-wave2-audit-db pg_isready -U wave2_audit -d wave2_audit` | PASS | Accepting connections |
| Compose `ps` plus actual proxied HTTP readiness | PASS | Three running services; frontend/backend do not define Docker healthchecks, so no claim that those have Docker HEALTHY status |
| Compose `stop`, then `up -d --no-build` with same isolated arguments | PASS | Complete controlled test-stack stop/start; volumes retained |
| Post-restart GETs through Nginx using original bearer token | PASS | Account/JWT and edited experience/chapter/character values retained |
| `docker exec ... psql -U wave2_audit -d wave2_audit -c 'SELECT ...'` | PASS | Actual PostgreSQL rows: 2 writers, 1 experience, 1 chapter, 1 character |
| Media mount sentinel write/read across stack stop/start | PASS | `/app/uploads/.wave2-audit-marker` retained; **not** a media-upload API test |
| Compose `logs --no-color` reviewed | PASS | Startup/restart normal; fresh-schema constraint-skip notices and Springdoc exposure warnings; no unexplained startup failure in reviewed logs |
| Final isolated Compose `stop` | PASS | Only audit containers stopped; no volume deletion |

Normal default-name `docker compose up --build` against occupied shared ports was **NOT TESTED**, intentionally; equivalent image builds and full baseline startup were tested with the isolated override. No existing PostgreSQL volume was reset, removed or reused for test fixtures.

## 3. Real PostgreSQL/API smoke tests (historical initial audit)

Executed `& ./backend/target/wave2-smoke.ps1` from the integration root. This ignored audit script uses PowerShell `Invoke-WebRequest`/`Invoke-RestMethod` against `http://127.0.0.1:14302/api/...`, with direct `http://127.0.0.1:18082` for Swagger/OpenAPI. It creates unique `wave2-<uuid>@example.test` writers and dedicated records, keeps tokens/passwords only in ignored test output and prints assertion names, not secrets. Exit **0**, **32 assertions PASS**:

| Executed assertions | Count | Status |
| --- | ---: | --- |
| Nginx → backend health; unauthenticated management 401 | 2 | PASS |
| Invalid registration 400; register writer 201; duplicate 409; wrong login 401; correct login 200; `/me` identity; tampered token 401 | 7 | PASS |
| Invalid experience 400; create with authenticated owner despite submitted foreign owner; update; list own | 4 | PASS |
| Create chapter; duplicate position 409; edit; create second; delete second 204 | 5 | PASS |
| Create/edit character; create second; delete second 204 | 4 | PASS |
| Dependent experience delete 409; create second experience; wrong-parent chapter 404; delete empty experience 204 | 4 | PASS |
| Register second writer; non-owner experience 403; non-owner nested list 403; isolated empty writer list | 4 | PASS |
| OpenAPI auth/experience paths and bearer scheme; Swagger UI resolves 200 | 2 | PASS |
| **Total** | **32** | **PASS** |

Post-restart checks independently GET the retained experience, chapter, character and `/me`, compare exact edited values/identity, and verify the media mount marker. These prove baseline PostgreSQL/API persistence, **not browser Studio persistence**. Media sentinel checks do not prove metadata/file transactional cleanup or upload behavior.

## 4. Browser/routing/console checks (historical initial audit)

Integrated `openBrowserPage` returned `openBrowserPage failed`. Fallback used a separately launched headless Edge process with a private ignored profile, loopback CDP port 19222 and no interference with shared user tabs. PowerShell `Start-Process` used `-WindowStyle Hidden`. Executed `node ./backend/target/wave2-browser.mjs`; it drives the production Nginx bundle via CDP, captures DOM/title/layout snapshots, listens to runtime exceptions/console errors/browser error logs, then closes its owned browser. Script exit 0 records completion, not overall product acceptance.

| Navigation / observation | Status | Actual evidence |
| --- | --- | --- |
| `/` | PASS | Home headings, exactly one public layout |
| `/experiences` | PASS | Catalogue headings and public layout |
| `/experiences/the-roots-of-evil` | PASS | Detail headings, public layout, explicit playback-coming-soon note |
| `/studio` and `/studio/experiences/new` | FAIL (auth requirement) | Anonymous Studio dashboard/new form render without authentication; seeded mock stories visible |
| `/studio/media` | PASS (baseline compatibility only) | Existing dashboard alias preserved; not implemented media library |
| `/play/audit-session` | PASS (baseline shell only) | One player shell/placeholder heading; not a real session/playback test |
| `/login`, `/register` | FAIL (auth requirement) | Both wildcard-redirect home; no integrated auth pages |
| Three layout shells and deep-link navigation | PASS (baseline scope) | Public/Studio/player shells render separately in route snapshots |
| Runtime/console/browser error capture across nine navigations | PASS | Zero captured errors |
| Browser reload preserves real saved Studio data | BLOCKED | Production Studio still uses mock repository; persistent adapter not delivered |
| Responsive/keyboard/accessibility regression audit | NOT TESTED | No page redesign; historical report is not a fresh execution |

Browser smoke does not certify all interactions or all routes. The unguarded UI is an existing baseline gap, not a regression caused by this deployment-only patch; backend protected requests still reject unauthenticated clients.

## 5. Requested full-stack feature acceptance (historical initial audit)

| Required behavior | Status | Boundary / remaining prerequisite |
| --- | --- | --- |
| Backend registration/login/JWT/protected requests | PASS | Actual baseline HTTP tests and existing Maven auth suite |
| Angular registration/login and interceptor integration | BLOCKED | Agent 1 implementation uncommitted; UI routes observed absent |
| Unauthorized Studio navigation blocked | FAIL | Anonymous Studio observed reachable |
| Backend writer ownership for experience/chapter/character | PASS | Actual two-writer and cross-parent HTTP tests |
| Baseline API experience/chapter/character CRUD in PostgreSQL | PASS | Actual HTTP mutation/read/deletion and restart tests |
| Angular persistent experience/chapter/character CRUD | BLOCKED | Agent 3 implementation uncommitted |
| Persistent metadata, character roles and atomic chapter reorder | BLOCKED | Agent 2 implementation uncommitted |
| Browser refresh persistence/no production mock fallback | BLOCKED | Baseline still intentionally mock-backed |
| Scene/block/choice CRUD and graph validation/ownership/boundaries | BLOCKED | Agent 4 implementation uncommitted |
| Media upload/download/delete, reference safety and byte persistence | BLOCKED | Agent 4 implementation uncommitted; mount sentinel alone insufficient |
| Actual integrated DTO compatibility and shared configuration | BLOCKED | Drafts inspected; combined source unavailable |
| Swagger baseline auth/CRUD | PASS | API schema paths/bearer scheme and UI loaded |
| Swagger new alignment/story/media operations | BLOCKED | No integrated implementation |
| Alignment manual SQL against existing-data fixtures | BLOCKED | Undelivered migration; no main/agent database modified |
| Existing public previews/layouts | PASS | Production route/browser smoke; frontend suite |
| Real playback, publishing, historical replay preservation | NOT TESTED | Not supplied by this integration scope; placeholders remain honest |

## 6. Security, final review and limitations (historical initial audit)

- **PASS:** no default JWT signing key introduced; missing Compose configuration fails closed. Existing JWT length/format validator remains unchanged; its tests pass.
- **PASS:** integration patch is limited to Compose/example-env/README and three reports; application source/tests/dependencies untouched. No source branch or main modification, remote publication or destructive Git operation.
- **PASS (limited scan):** searched non-generated files for private-key/GitHub/OpenAI-secret patterns with `rg -l`; exit 1/no matches. This is not exhaustive credential detection. Actual generated test values live only in ignored files and container environment.
- **Inspection only:** dirty auth/HTTP/story/media drafts show intended guards/interceptor, scoped ownership, graph references and upload safeguards. Their historical/partial reports were not counted as current integration test success.
- **BLOCKED:** complete Wave 2 regression/security sign-off until immutable source deliveries are integrated and retested.

Ignored test scripts/results/logs remain under backend build output for local diagnosis; generated environment/override stay ignored. Audit containers are stopped and test volumes retained. Final deliverable reports contain no generated signing key, token or password.

Next execution order and precise tests for each owner: [coordination log](./WAVE_2_COORDINATION_LOG.md). Integration verdict and proposed limited PR text: [integration report](./WAVE_2_INTEGRATION_REPORT.md).

## 7. Final integrated verification (supersedes the initial audit)

### Tested source and evidence boundary

The four source branches subsequently supplied committed deliveries:

| Source | Exact delivered commit |
| --- | --- |
| `feature/api-alignment` | `38733d33579fa1e58e0de59fd8956605c0f6ea79` |
| `feature/auth-ui` | `5f235ea344a54c4f2acbf31dbeb8c8c81d5b3a06` |
| `feature/persistent-studio` | `7286816dbf4b43e50b3450aa0da4adf68642711d` |
| `feature/story-builder-api` | `b187a107ee4d76e5361808e778cebe8a43692d8b` |

Final combined source is integration merge `230cc21`, including real Scene-count glue `cf5f3db`. The actual order and conflict review are documented in the [integration report](./WAVE_2_INTEGRATION_REPORT.md). The post-glue backend tests were run before the final frontend-only Studio merge; `git diff cf5f3db..HEAD -- backend` returned no backend changes, so the tested backend matches the final integrated backend. All runtime results below use the isolated integration stack, not a shared main/agent server. No dependency versions were changed.

Ignored scripts, logs, generated fixtures and sanitized browser results are retained in [backend build output](../../backend/target/) for local diagnosis; they are not committed deliverables. Recorded counts are **test cases or assertions**, not HTTP-request totals. An assertion may make multiple requests.

### Incremental build and test gates

| Executed command/check | Status | Actual result |
| --- | --- | --- |
| Exact archived alignment candidate `38733d3`, Maven `verify` | PASS | 151 tests; candidate evidence only, followed by actual post-merge verification |
| `./backend/mvnw.cmd -f backend/pom.xml verify` from integration root after alignment merge | PASS | 151 tests, no failures/errors/skips; [alignment log](../../backend/target/wave2-alignment-verify.log) |
| Auth increment: `npm run build -- --configuration production`; `npm test -- --watch=false` | PASS | Production build and 127 tests; [build log](../../backend/target/wave2-auth-build.log), [test log](../../backend/target/wave2-auth-tests.log) |
| Auth increment: `npx tsc --noEmit --project tsconfig.app.json`; `npx tsc --noEmit --project tsconfig.spec.json` | PASS | Both exited 0 |
| Combined builder/backend increment: `./mvnw.cmd verify` from backend directory | PASS | 197 tests, no failures/errors/skips; [builder log](../../backend/target/wave2-builder-verify.log) |
| Post-count-glue backend: `./mvnw.cmd verify` | PASS | **198 tests in 18 classes**, no failures/errors/skips; rerun after additional assertions also passed 198 tests; [final count log](../../backend/target/wave2-counts-verify.log) |
| Final Studio-integrated frontend: `npm run build -- --configuration production` | PASS | Production/template build exited 0; [final build log](../../backend/target/wave2-final-build.log) |
| Final frontend: `npm test -- --watch=false` | PASS | **164 tests in 24 files**, no failures; [final test log](../../backend/target/wave2-final-tests.log) |
| Final frontend: `npx tsc --noEmit --project tsconfig.app.json`; `npx tsc --noEmit --project tsconfig.spec.json` | PASS | Both exited 0 |
| Earlier standalone source-worktree PostgreSQL attempt with missing compiled main resources | FAIL / environment limitation, subsequently resolved | Reported 4 failures and 1 error; not counted as PASS or substituted for integrated verification. Final isolated PostgreSQL scenarios below independently passed. |

The Maven integration suites use their configured test databases, including H2; their 198 passing tests are **not represented as 198 PostgreSQL tests**. Actual PostgreSQL evidence is the separate deployed API, migration and restart work below. No tests or security checks were weakened to obtain passing results.

**Final source-owner handoff:** Agent 2 subsequently reports 22 targeted PostgreSQL 17 tests passing against an isolated committed-source snapshot after resolving generated-resource interference, with no code defect. This is author-reported evidence, not an additional integration-executed 22-test run. Agent 3 confirms its published canonical-auth ancestry and 164-test handoff; the integration separately executed the final frontend and browser checks recorded here. The agent's `8082`/`alignment_live` server remains outside the integration-owned test environment and was not controlled.

### Final Docker, migration and PostgreSQL API checks

The same reviewed isolated project, external environment file and container-name/loopback-port override from historical section 2 were reused. Existing main/agent containers, ports and volumes were not controlled. The final frontend/backend images include the merged implementations and count glue.

```powershell
docker compose --env-file .env.wave2-audit -p morality-wave2-audit -f docker-compose.yml -f wave2-audit.compose.tmp build
docker compose --env-file .env.wave2-audit -p morality-wave2-audit -f docker-compose.yml -f wave2-audit.compose.tmp up -d --no-build
node backend/target/wave2-full-api.mjs
docker compose --env-file .env.wave2-audit -p morality-wave2-audit -f docker-compose.yml -f wave2-audit.compose.tmp stop
docker compose --env-file .env.wave2-audit -p morality-wave2-audit -f docker-compose.yml -f wave2-audit.compose.tmp up -d --no-build
node backend/target/wave2-full-api.mjs --restart
```

| Executed check | Status | Actual result |
| --- | --- | --- |
| Final isolated Compose image build and startup | PASS | Both images built; final production Nginx communicates with backend/PostgreSQL; [build log](../../backend/target/wave2-final-docker-build.log) |
| Additive [manual alignment SQL](../../backend/src/main/resources/db/migration/manual/V002__align_experience_metadata.sql), executed twice in the dedicated PostgreSQL database before final feature tests | PASS | Repeat execution preserved legacy fixtures: 2 users, 1 experience, 1 chapter and 1 character. No migration runner is implied and no existing main/agent database was modified. |
| `node backend/target/wave2-full-api.mjs` | PASS | Exit 0; **51 assertions**; [API log](../../backend/target/wave2-full-api.log), [assertion results](../../backend/target/wave2-full-api-results.json) |
| Complete isolated stack `stop` / `up -d --no-build` without deleting volumes | PASS | Existing dedicated PostgreSQL/media data reused; no source/shared services restarted |
| `node backend/target/wave2-full-api.mjs --restart` | PASS | Exit 0; **8 assertions**; [restart log](../../backend/target/wave2-full-restart.log), [restart results](../../backend/target/wave2-full-restart-results.json) |

The exact manual migration execution was:

```powershell
docker cp backend/src/main/resources/db/migration/manual/V002__align_experience_metadata.sql morality-wave2-audit-db:/tmp/wave2-alignment.sql
docker exec morality-wave2-audit-db psql -U wave2_audit -d wave2_audit -v ON_ERROR_STOP=1 -f /tmp/wave2-alignment.sql
```

The `psql` invocation ran twice; the script's own `BEGIN`/`COMMIT` bounded each run. Both exited 0. Snapshot comparisons preserved IDs, content, owners, child links, chapter position and timestamps; user rows were unchanged. Legacy lifecycle/role were explicitly backfilled DRAFT/SUPPORTING, and summary/theme/duration remained null.

Final runtime/security inspection also passed: running image IDs matched the freshly built tags; JWT was present, valid Base64 and 32 decoded bytes without printing its value; both persistent mounts had correct writable paths; Nginx syntax, database readiness, backend health, proxied health and frontend HTML returned success. Limited scanning of 8,220 added source lines found no matching embedded private/provider/signing key; this is not exhaustive security certification.

Logs showed seven transient Nginx 502/connect-refused entries during startup/restart, resolved once backend health reached 200, and three expected PostgreSQL foreign-key failures with companion Hibernate warnings from reference-deletion negative tests. No other unexpected application/startup errors or restart loops were observed. Backend/frontend have no declared healthcheck; do not relabel HTTP readiness as Docker HEALTHY.

After these checks, the same isolated Compose command with `stop` exited 0. `ps -a` confirmed all three audit containers stopped (backend 143 from intentional SIGTERM; database/frontend 0), and `docker volume ls` confirmed both audit volumes remain. No shared container was stopped and no volume was deleted.

The **51 deployed API assertions** actually covered:

- Anonymous denial; registration; persisted experience metadata; real zero Scene counts; fractional duration/numeric-enum rejection; unsupported publishing rejection.
- Chapter creation and atomic swap, invalid permutation rejection with no partial changes, persisted character role, and truthful counts after scene creation/movement/deletion, metadata/chapter updates and nonempty chapter reorder.
- Scene creation, same-experience movement and unreferenced deletion; dialogue block creation/update; converging choices and atomic choice ordering; reference-protected ending/chapter/character deletion.
- Missing-start readiness issues; start-scene configuration; connected graph readiness; unreachable-scene reporting; cross-experience chapter/start/move rejection.
- Non-owner experience/chapter/count/graph denial and no leaked counts in another writer's list.
- Verified PNG upload; byte-identical authenticated download; anonymous/non-owner media denial; referenced image block; media deletion blocked while referenced; spoofed SVG rejection.
- OpenAPI documentation for **26 story/media/graph operations**. Schema presence does not claim that every operation received an independent live request.

The **8 restart assertions** verify persisted login/account, graph structure/start scene, real Scene counts, authored summary/duration/status, chapter title/order, narrative role, byte-identical PNG content and graph readiness. This replaces the historical media-mount-sentinel limitation with actual media endpoint/byte persistence evidence. Dedicated API fixtures remain available for diagnosis; no persistent volumes were deleted.

### Final production-browser end-to-end checks

Executed `node backend/target/wave2-auth-browser.mjs` against the final Nginx bundle at `http://127.0.0.1:14302`. Exit **0**; **26 assertions PASS**, **0 failures**, **0 captured console/runtime/browser errors**. [Sanitized results](../../backend/target/wave2-auth-browser-results.json) contain method/path/status and bearer-presence booleans, not tokens or passwords.

The script launched its own hidden headless Edge with a unique ignored profile and unused loopback CDP port **19223**, then closed only that browser. It did not reuse or modify shared browser pages, restart containers, or install browser dependencies. A dedicated random writer was registered through the real UI; that writer's experience, chapters and character were deleted through confirmed UI actions after persistence verification. The dedicated writer account remains.

| Executed browser scenario | Status | Actual result |
| --- | --- | --- |
| Home, catalogue, public detail and player URL | PASS | Exactly one expected public/player shell; player remains a placeholder, not playback verification |
| Anonymous protected Studio deep link | PASS — resolves initial FAIL | Redirects to login with the safe intended return destination and no Studio shell |
| Login and registration at 320px | PASS | No document horizontal overflow; not a comprehensive accessibility audit |
| Real registration/login/logout | PASS — resolves initial missing-route FAIL | UI registration returns 201, login 200; auth POSTs have no stale bearer; account displays correctly; logout clears stored token and shell |
| Reload account restoration | PASS | Browser sends bearer-authenticated `/api/auth/me`, receives 200 and restores protected Studio without exposing the token |
| Fresh writer dashboard | PASS | Actual empty state, no seeded mock stories |
| Experience create/edit | PASS | Real UI persists metadata and revised title |
| Two chapters create/edit/reorder/reload | PASS | One bearer-authenticated atomic reorder PUT; edited titles and order survive reload |
| Character create/edit/role/reload | PASS | Antagonist role casing maps correctly; edited name and role survive reload alongside experience metadata |
| Confirmed character/chapter/experience deletion | PASS | Deletes only dedicated fixtures and returns to the actual empty dashboard |
| Protected navigation after logout | PASS | Returns to login rather than Studio |
| Runtime/console/browser error capture | PASS | Zero captured errors across the tested flows |

### Final acceptance and remaining limitations

**Initial integration blockers are resolved:** committed deliveries were merged; actual guards/auth pages, HTTP-backed Studio, aligned metadata/roles/atomic chapter order, and story/media APIs were exercised together. Final scope has **no unresolved failing product check in the executed matrix**. The earlier standalone resource/configuration failure remains recorded rather than relabeled as success.

**Verdict: READY WITH KNOWN LIMITATIONS.** Remaining boundaries are:

- **NOT TESTED:** full load/stress, multi-writer concurrency under production load, complete accessibility/keyboard/browser matrix and production-scale migration rollout. Atomic invalid-order rollback and ownership cases were tested; they do not prove all concurrent races.
- **Manual rollout required:** alignment SQL is manually applied; the application still uses Hibernate schema update. Dedicated migration repeatability/preservation passed, but backup/review/application to the intended existing deployment remains an operator action. Never delete volumes to fix schema issues.
- **Out of scope:** public catalogue remains an explicit mock preview; real playback/session journeys, publishing and historical replay guarantees are not newly implemented or certified. The player-shell PASS is not a playback PASS.
- **Runtime boundary:** final verification uses isolated names/ports, not the occupied normal default Compose stack. Frontend/backend HTTP readiness is not a claim of declared Docker healthchecks. Final container/log cleanup status is recorded by the coordinator after audit; no volume deletion is authorized.
- **No exhaustive security certification:** passing scoped ownership, cross-experience, upload and authentication checks does not replace a comprehensive penetration test. Test credentials remain only in ignored fixtures/environment and owned runtime state, never deliverable reports.

See the updated [integration report](./WAVE_2_INTEGRATION_REPORT.md) for the final merge/conflict history and [coordination log](./WAVE_2_COORDINATION_LOG.md) for exact remaining deployment and follow-up actions.
