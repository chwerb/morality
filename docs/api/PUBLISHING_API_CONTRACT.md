# Publishing API (MOR-047–051)

All IDs are UUIDs, timestamps are ISO-8601 UTC, and paths are relative to the API origin.
Let E be `/api/experiences/{experienceId}`, and P be `/api/public/experiences`.
Requests below have no body.

| Method | Path | Success |
| --- | --- | --- |
| POST | E/story-graph/validate | 200 existing ValidationResponse, including when not ready |
| GET | E/story-graph | 200 existing draft GraphResponse, for authenticated author preview |
| GET | E/publication | 200 PublicationStatus |
| POST | E/publication | 201 VersionInfo; atomically validate and publish the current saved draft |
| GET | P | 200 CatalogueEntry[] (latest version per experience, newest first, UUID tie-break) |
| GET | P/{experienceId} | 200 CatalogueEntry for the latest published version |
| GET | P/{experienceId}/media/{mediaId}/content | 200 verified image bytes, inline; eligible if referenced by any retained version of that experience |

## Writer workflow

Writer endpoints require a bearer token and ownership (401 missing/invalid token,
403 wrong owner, 404 nonexistent experience). Reuse the [graph validator contract](./STORY_BUILDER_API_CONTRACT.md#readiness-validation).
If publishing fails validation, POST returns **422** with the same JSON ValidationResponse
(`ready: false`, `issues: [{code, sceneId, relatedId, message}]`); nothing is published.
Publication never trusts a previous readiness result.

VersionInfo: `{versionId, versionNumber, publishedAt}`. Every successful POST creates
a new immutable version (including repeat submissions); the number starts at 1 and
increases per experience. The UUID identifies that particular version, not the draft.
Disable duplicate submissions in the client; POST is not idempotent.

PublicationStatus: `{experienceId, status, latestVersion}`, where status is
`DRAFT` or `PUBLISHED` and latestVersion is VersionInfo or null. PUBLISHED means
at least one release exists, not that the working draft matches it. Normal authoring
endpoints still read/write the working draft. Preview uses authenticated draft
reads (metadata, chapters, characters, graph and media); it creates no session.
Metadata PUT cannot publish/unpublish; omit status on save.
Deleting a published experience or a referenced media asset returns 409.
There is no version deletion, unpublishing or media overwrite API.

## Anonymous reads

CatalogueEntry: `{id, title, summary, theme, estimatedMinutes, versionId, versionNumber, publishedAt}`.
Here id is the experience UUID; summary, theme and estimatedMinutes may be null.
Only author-supplied catalogue metadata from the release is included. The long
authoring description, graph, scene content, hidden branches, moral revelations,
owner details, and media IDs are not listed. Unknown/unpublished experiences,
wrong-parent or unreferenced media, and missing media bytes return 404.
A qualifying image can be embedded using its public URL; do not use a published
image to store secrets. Older referenced media remains accessible by URL.
Draft endpoints and uploads remain authenticated.

No playback, sessions, decision tracking, analytics or public graph API is included.
