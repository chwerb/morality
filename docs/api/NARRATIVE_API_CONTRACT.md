# Narrative execution API (Wave 5)

Base: `/api/narrative/sessions`. All routes require a JWT bearer token. Both
READER and WRITER accounts can play; ownership comes only from `UserPrincipal.id()`.
IDs are UUID strings and dates are ISO-8601 UTC.

| Method | Path relative to base | Body | Success |
| --- | --- | --- | --- |
| POST | (base) | `{experienceId}` | 201 Session, Location points to the new attempt |
| GET | (base) | — | 200 HistoryEntry[], most recently updated first |
| GET | /{sessionId} | — | 200 Session (resume or view the ending) |
| POST | /{sessionId}/advance | `{visitNumber, sceneId, choiceId?}` | 200 Session at the new visit |
| POST | /{sessionId}/restart | — | 201 Session, Location points to the new attempt |
| GET | /{sessionId}/media/{mediaId}/content | — | 200 inline image bytes, no-store |

```ts
interface HistoryEntry {
  sessionId: string;
  experienceId: string;
  versionId: string;
  versionNumber: number;
  title: string; // published experience title
  status: 'IN_PROGRESS' | 'COMPLETED';
  startedAt: string;
  updatedAt: string;
  completedAt: string | null;
}

interface Session extends HistoryEntry {
  visitNumber: number; // starts at 1; increases even when revisiting the same scene
  scene: {
    id: string;
    title: string;
    type: 'NARRATIVE' | 'DECISION' | 'REVEAL' | 'REFLECTION' | 'ENDING';
    appearance: Appearance | null;
    blocks: BlockResponse[];
    characters: {id: string; name: string}[];
    choices: {id: string; label: string; position: number}[];
    canContinue: boolean;
  };
}
```

`Appearance` and `BlockResponse` use the [story-builder wire format](./STORY_BUILDER_API_CONTRACT.md#dtos-for-angular).
Blocks and choices are ordered by position, then ID. Characters include only the
names referenced by current blocks. No graph, destination IDs, future scenes,
character biographies, or unrelated media IDs are returned.

- Begin creates a new attempt on the latest published version. Resume is a GET
  on an existing attempt, not another Begin. Restart works from either status,
  uses the original pinned version and leaves the original attempt untouched.
  Begin and Restart intentionally create a new attempt on each successful POST.
- Submit `sceneId` and `visitNumber` from the same Session response. Include
  `choiceId` for DECISION; omit it or send null for Continue, which is allowed
  only when `canContinue` is true. Never send a destination. A stale or repeated
  advance returns 409 (even if a cycle returned to the same scene); GET the
  session to resynchronize. A completed attempt cannot advance.
- ENDING completes the attempt immediately, including when it is the start
  scene. The completed response still contains its ending blocks. Authored
  REFLECTION and REVEAL scenes render only when reached, using the same DTO;
  there is no generated reflection, Moral Mirror payload, or separate route.
- Fetch current block images with the session media route and an Authorization
  header (e.g. HttpClient Blob + object URL, revoked after use). The asset must
  be linked to the pinned version and referenced by the current scene.
  Wave 4 public media endpoints are unchanged.
- 400: invalid JSON/UUID/visit number or disallowed action or choice for the
  submitted current visit. 401: missing or invalid bearer token. 404: no
  published experience, unknown/not-owned session, or unavailable/ineligible
  media. 409: stale visit/scene or completed session. 500: unavailable storage
  or invalid stored publication. API errors use Problem Details where supplied.

## PostgreSQL migration

Apply [V004](../../backend/src/main/resources/db/migration/manual/V004__narrative_sessions.sql)
after the [Wave 4 migration](./PUBLISHING_API_CONTRACT.md#storage-and-deployment)
and before enabling Wave 5 traffic on an existing installation. Stop the backend,
back up the existing database and media together, and run from the repo root:

```sh
psql -v ON_ERROR_STOP=1 -f backend/src/main/resources/db/migration/manual/V004__narrative_sessions.sql
```

Use the existing installation's PostgreSQL connection settings. There is no
automatic migration runner and no backfill, rewrite, or volume reset. On a
fresh install, initialize the base schema without traffic before applying
the manual migrations in order.

Each attempt stores the owner and immutable version foreign keys, the current
scene, and the current visit number. Visits are unique per attempt and number
(not per scene); a decision is the chosen option and timestamp on its source
visit. A transition locks the attempt row, validates the submitted visit and
action against the pinned snapshot, and saves the decision, new visit, and
session cursor in one transaction. Recover from a lost response by reading the
attempt, not by submitting a new transition with a refreshed visit number.

To run the narrative integration tests against a disposable PostgreSQL database,
set `NARRATIVE_TEST_PG_URL` (JDBC URL), `NARRATIVE_TEST_PG_USER`, and
`NARRATIVE_TEST_PG_PASSWORD`, then run `mvnw.cmd -Dtest=NarrativeIntegrationTest test`
from the backend directory. Without these variables the tests use H2. The
PostgreSQL tests initialize tables and apply V003 and V004; never point them
at a shared or production database.
