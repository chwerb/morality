# Wave 4 integration report

**Status: integrated and verified locally on `integration/wave-4`.** Base: `d2bf892` (PR #8), whose tree matches the integrated Wave 3 feature commit `4e83d9f`. See the [Wave 3 report](./WAVE_3_INTEGRATION_REPORT.md) for the earlier authoring and security run. Before Wave 4 implementation intake, the baseline passed 198 backend tests, 185 Angular tests, and the Angular production build.

## Source intake and conflicts

| Order | Source | Local merge | Verification |
| --- | --- | --- | --- |
| 0 | Publishing contract `9fa8263` | `1deb996` | Documentation-only; the baseline suites and production build passed again. |
| 1 | `feature/publishing-api` at `04bd981` | `db1ded7` | Maven verify: 204 passed, no failures/errors/skips; Spring Boot JAR packaged. |
| 2 | `feature/publishing-ui` at `64691df` | `5a6ed1e` | 191 Angular tests passed in 34 files; production build passed. |
| 3 | `feature/public-catalogue-api` at `7459145` | `af31e36` | 192 Angular tests passed in 34 files; production build passed. |

No merge conflicts occurred. The original uncommitted contract notes were saved in the `Wave 4 pre-integration contract notes` stash to avoid overwriting them. The implemented contract subsumes the storage and consistency requirements; ordinary error handling and the absence of a public cover field were carried forward explicitly.

Studio's guarded workspace navigation now includes Publishing. The public catalogue and details read the latest release anonymously, without fixture fallback. The integrated [contract](../api/PUBLISHING_API_CONTRACT.md) separates the private mutable draft from each immutable snapshot, with a stable version UUID for future sessions. It does not add a narrative engine.

## Integration fix and checks

Live Swagger initially advertised the success `VersionInfo` schema for a 409. The publication controllers now explicitly document ordinary errors as Problem Details, security failures as having no declared body, and the 422 validation response as the existing graph validation shape. The OpenAPI integration test asserts the 409 and 422 schemas. No runtime security rule was changed by this fix.

| Check | Command / procedure | Result |
| --- | --- | --- |
| Backend regression and packaging | From backend: `.\mvnw.cmd -B verify` after the backend merge and again after the OpenAPI fix | 204 passed both times, no failures/errors/skips. The automated suite uses H2. |
| Angular tests and production packaging | From frontend: `npm.cmd test -- --watch=false` and `npm.cmd run build -- --configuration production` after each frontend merge | Passed at both stages; see intake counts. |
| Isolated Docker Compose | Project `morality-wave4-verification`: `up -d --build backend`, then `up -d --build frontend`; later `build backend`, `up -d --no-build`, and `restart` | Production images built and ran on loopback-only ports 14204 (frontend), 18084 (backend), 15434 (PostgreSQL). The temporary Compose config removes fixed container names and supplies distinct ports and a test JWT secret. |
| PostgreSQL migration | Against the isolated PostgreSQL 17.12 database, after Hibernate initialization and with the backend stopped: `docker exec -i morality-wave4-verification-database-1 … psql -v ON_ERROR_STOP=1` with V003 on stdin | Committed; all three immutability triggers present. |
| Live Swagger and OpenAPI | GET `http://127.0.0.1:18084/swagger` and `/api-docs`; inspect publication and public paths | Swagger returned 200. Verified 409 Problem Details, 422 ValidationResponse, and advertised public image formats. Public unknown UUID returned 404 Problem Details; malformed UUID returned 400. |
| Real browser | Playwright + headless Microsoft Edge, using the production Nginx frontend and live backend/PostgreSQL | Successful author-to-publication flow below. An initial run reached V1 but timed out because the harness clicked a nonexistent anchor; it passed after targeting the card's actual button. No app fix was needed for that timeout. |

## Browser acceptance

1. Registered a writer in Studio and logged in through the UI.
2. Created an experience, chapter, character, decision scene and two branching endings. Uploaded a PNG and configured text, dialogue and image blocks in the scene designer. Verified graph choices, start scene, and rendered image after reload.
3. Before completing the story, the Publishing page disabled publication and linked to the graph to fix validation errors. A direct owner POST confirmed the server rejected the incomplete draft with HTTP 422; its public details returned 404.
4. Fixed the draft, previewed it privately, and published Version 1 through Studio. In an anonymous browser context, found the story in the catalogue, opened its details, and loaded the eligible PNG at its public media URL. A missing experience displayed the not-found page.
5. Changed the draft title in Studio and confirmed the entire public V1 details response stayed unchanged. Published Version 2, then confirmed the public details showed the new title and V2 UUID.
6. A signed-out attempt to open the Studio graph redirected to login. Anonymous draft and publication requests returned 401; a different writer received 403 for protected draft graph, scene, blocks, media, publication status and publish requests.
7. On PostgreSQL, verified two rows with distinct version UUIDs, original/revised titles, snapshot schema 1 and a retained image link each. Compared both rows and snapshot hashes before and after restarting all three containers. Public V2 was still served and downloaded image bytes had the same SHA-256.

Test experience: `e6d80fda-27a8-4edd-af3e-bb5a9f103fb3`. V1: `ee956183-e665-44bc-a18b-b1e633acc301`. V2: `764a946f-b43f-41fd-9098-57639b55bca6`.

## Limits and backlog

The [backlog](./MORALITY_PRODUCT_BACKLOG%20(1).md) marks MOR-013 and MOR-047–051 verified locally. The catalogue does not enumerate media or render a story image on the detail page; eligible images were tested at the public media URL. Browser evidence is from Edge, not multiple browser engines. Playback and version-pinned sessions are deferred. The isolated stack and test data were kept; no volumes were deleted, no security rules were weakened, and nothing was pushed or merged into main.
