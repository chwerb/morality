# Wave 5 integration report

**Status:** integrated and verified locally on `integration/wave-5`. The integration branch was not pushed or merged into main.

## Baseline and coordination

- The integration starts at `7614313`, the Wave 4 PR merge. `git diff --stat integration/wave-4 HEAD` was empty against Wave 4 tip `c8cd22d`.
- The [shared contract](../api/WAVE_5_INTEGRATION_CONTRACT.md) records reader/writer permissions, request and response shapes, version references, transitions, renderer, and media. Reader access owns Begin, Journey and the participant guard; the engine owns execution, and the player owns rendering and in-session actions.
- At initial intake all source branches pointed to `7614313`. Active worktrees were left untouched and their sessions received the coordination agreement.

## Baseline verification

| Check | Executed procedure | Result |
| --- | --- | --- |
| Backend tests and package | `./mvnw.cmd -B verify` from backend | 204 tests passed, no failures, errors, or skips; Spring Boot JAR built. |
| Frontend tests | `npm.cmd ci`, then `npm.cmd test -- --watch=false` from frontend; targeted retry with `--include src/app/app.auth.spec.ts` | 191 passed, one anonymous Studio routing test exceeded the five-second timeout under concurrent builds. Both tests in that file passed on retry. |
| Frontend production build | `npm.cmd run build -- --configuration production` | Passed. |
| Isolated Compose | `docker compose -p morality-wave5-baseline -f docker-compose.yml -f <temporary-override> up -d --build` | Built frontend and backend; isolated PostgreSQL 17.12, backend and Nginx ran on loopback ports 15435, 18085 and 14205. The initial test-key generator used an API unavailable in Windows PowerShell; retried using an RNG instance. Existing containers and volumes were untouched. |
| Browser baseline | Playwright Core with headless Microsoft Edge against Compose | Writer login, visual editor branching graph, image upload and assignment, unpublished public details 404, V1 publication, anonymous catalogue and detail, isolation of draft edits from V1, and V2 publication passed. |
| PostgreSQL baseline | Stop isolated backend; apply V003 using `docker exec … psql -v ON_ERROR_STOP=1 -f /tmp/V003.sql`; restart the three isolated containers and compare release UUIDs and snapshot hashes | V003 committed, all three triggers present, both published versions and hashes unchanged. |

## Wave 5 intake and acceptance

| Order | Source | Local merge | Check after merge |
| --- | --- | --- | --- |
| 1 | Reader access `98c2ead` | `6011d9a` | Maven verify: 205 passed; Angular: 205 passed. |
| 2 | Narrative engine `4809039` | `4fcddfd` | Maven verify: 210 passed; Spring Boot JAR built. |
| 3 | Narrative player `5096af2` | `c834bc7` | Angular: 214 passed in 35 files; production build passed. |

No merge produced a Git conflict. Git auto-merged the route composition spec; inspection and tests confirmed that the reader-access `participantGuard` remains on the player child and Journey. The integration consolidated Begin, history and playback requests in the same Angular service and kept Begin/Journey in the reader-access UI. The common history DTO provides the version, status and timestamps for both the list and the full session DTO.

On the backend, the start operation selects the latest immutable publication. Subsequent reads and replay use the stored version foreign key. The advance transaction locks the owned session row, compares the submitted visit number and scene, then records the choice and next visit together. This prevents duplicate decisions even if both requests reach the server.

## Integrated verification

| Check | Executed command or procedure | Result |
| --- | --- | --- |
| Frontend | `npm.cmd test -- --watch=false`; `npm.cmd run build -- --configuration production` | 214 passed; production build succeeded. These runs include the shared Angular session service. |
| Backend and PostgreSQL integration tests | `./mvnw.cmd -B verify`; `./mvnw.cmd -B -Dtest=NarrativeIntegrationTest test` with the `NARRATIVE_TEST_PG_*` settings targeting the dedicated `wave5_narrative_checks` database | 210 passed on H2, then all 5 narrative integration tests passed again on PostgreSQL 17.12. |
| Live deployment | `docker compose -p morality-wave5-baseline -f docker-compose.yml -f <temporary-override> build`; stopped isolated backend; ran V004 then V005 via `docker exec … psql -v ON_ERROR_STOP=1 -f /tmp/<migration>`; `docker compose … up -d --no-build` | Both migrations committed against the existing Wave 4 database; rebuilt stack healthy. Verified the reader/writer role check, ownership/version/visit foreign keys, unique visit sequence and decision checks in `pg_constraint`. |
| Swagger | GET `/swagger` and `/api-docs` on isolated backend | Swagger 200; verified reader signup and all six narrative operations were listed. |
| Browser and live API | `node wave5.cjs --wave5` (temporary Playwright Core harness, headless Edge) | Passed the acceptance flow below against production Nginx, Spring Boot and PostgreSQL. |
| Container restart | `node persistence.cjs wave5-browser-result.log` (temporary harness invoking `docker exec … psql` and `docker restart` for the three isolated containers) | Same session/visit rows before and after restart. Reader could log in and retrieve all three completed attempts and endings. Public image SHA-256 matched the originally fetched player image. |

### Browser and API acceptance

1. A writer signed into Studio and used the visual graph editor to create a decision with two branches, a continuation scene and two endings. The writer uploaded a PNG, placed it in the opening scene and published V1. Before publication, public details and authenticated Begin returned 404; an anonymous Begin API request returned 401.
2. A fresh browser context found the story in the public catalogue. Begin sent the visitor to login. A separate reader signed up, explicitly signed in and returned to the story detail with an empty journey. Begin created a V1 attempt; the authenticated image rendered in the player.
3. An invalid choice returned 400. The reader chose left, reached the continuation scene and refreshed the same player URL without starting a new attempt. Replaying the previous submission returned 409.
4. The writer changed the draft title and published V2. The old journey remained on V1 with the same scene and progressed to the first ending. Advancing a completed attempt returned 409. Restart created a separate V1 attempt and choosing right produced the second ending without modifying the first attempt. Both appeared on Journey.
5. A fresh Begin selected V2. Simultaneous submissions for the same visit produced one 200 and one 409. PostgreSQL recorded exactly one decision for that attempt.
6. A reader was denied Studio navigation and private draft, publication and media APIs (403). The writer could play but could not read the reader's attempt. A second reader could not read, advance, restart or fetch media through the first reader's attempt (404). An anonymous player deep link redirected to login with its local return URL; anonymous session media returned 401. Session media returned `no-store` and `nosniff`; it became inaccessible through that attempt once the reader moved off the image scene. The eligible public image URL continued to serve identical bytes.

### PostgreSQL evidence

Verified ordered rows by joining `narrative_sessions` to `users` and `narrative_scene_visits` on the isolated database. For each attempt the first visit held the expected choice UUID and decision timestamp, later visits had neither, and the current scene matched the final visit. The three rows below were unchanged after restarting PostgreSQL, Spring Boot and Nginx.

| Attempt | Pinned release | Visits | Decision |
| --- | --- | --- | --- |
| `859ae6b6-a55b-4e56-a026-c9195a8a1151` | V1 `116a4aa0-a1ce-4354-8c70-e4577a1ddf5a` | 1, 2, 3 | Left |
| `cf94ddc2-266f-4c8c-9f8a-f7ae55a0aeb3` | V1 `116a4aa0-a1ce-4354-8c70-e4577a1ddf5a` | 1, 2 | Right |
| `ffe238ea-6c34-4188-932e-fd5e6d277d91` | V2 `3df97061-eb9c-4ed7-8bd5-4fcb75b7f9bd` | 1, 2 | Right, once under contention |

Test experience: `af6266de-a00f-4b04-ac1f-938530d77072`.

## Limits

Live browser evidence is from Edge on a single Docker host, not a cross-browser matrix or load test. The duplicate submission check covered two simultaneous requests; it is not a throughput benchmark. Reflection means an authored scene, covered by the automated suites; the live sample exercised a decision, continuation and two endings. Moral Mirror and community analytics were not implemented. The isolated stack and data were retained. Migration execution remains manual; no shared or production environment was changed.
