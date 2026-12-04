# MORALITY — Wave 2 test report

Date: 2026-12-04. Tested source: initial `fcace16193aeeb187861b0af03fac31ed578d481` plus the integration-only Compose JWT environment correction. Branch/worktree: `integration/wave-2` / `C:/Users/sayar/OneDrive/Bureau/morality-orchestrator`.

**Overall Wave 2 acceptance: BLOCKED.** All four source refs still equal the base, and new implementations remain uncommitted. Baseline success below must not be described as integrated Wave 2 success.

Vocabulary: **PASS** = executed expectation met; **FAIL** = executed expectation unmet; **BLOCKED** = prerequisite absent; **NOT TESTED** = not executed. Inspection findings are labeled as such.

## 1. Tooling and baseline commands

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

## 2. Docker verification and isolation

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

## 3. Real PostgreSQL/API smoke tests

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

## 4. Browser/routing/console checks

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

## 5. Requested full-stack feature acceptance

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

## 6. Security, final review and limitations

- **PASS:** no default JWT signing key introduced; missing Compose configuration fails closed. Existing JWT length/format validator remains unchanged; its tests pass.
- **PASS:** integration patch is limited to Compose/example-env/README and three reports; application source/tests/dependencies untouched. No source branch or main modification, remote publication or destructive Git operation.
- **PASS (limited scan):** searched non-generated files for private-key/GitHub/OpenAI-secret patterns with `rg -l`; exit 1/no matches. This is not exhaustive credential detection. Actual generated test values live only in ignored files and container environment.
- **Inspection only:** dirty auth/HTTP/story/media drafts show intended guards/interceptor, scoped ownership, graph references and upload safeguards. Their historical/partial reports were not counted as current integration test success.
- **BLOCKED:** complete Wave 2 regression/security sign-off until immutable source deliveries are integrated and retested.

Ignored test scripts/results/logs remain under backend build output for local diagnosis; generated environment/override stay ignored. Audit containers are stopped and test volumes retained. Final deliverable reports contain no generated signing key, token or password.

Next execution order and precise tests for each owner: [coordination log](./WAVE_2_COORDINATION_LOG.md). Integration verdict and proposed limited PR text: [integration report](./WAVE_2_INTEGRATION_REPORT.md).
