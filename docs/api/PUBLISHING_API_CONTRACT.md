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

Controller errors such as malformed UUIDs (400), missing resources (404),
and write conflicts (409) use `application/problem+json`. Clients branch on
the status code; the security layer may return 401 or 403 without a body.
Publish validation is the exception: its 422 response is `application/json`
with the graph validation body described above.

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

## Storage and deployment

The PostgreSQL model has two additive tables. Each row in `published_story_versions`
holds a stable UUID, an experience-local version number, a timestamp, public
metadata columns and a private JSON snapshot (stored as text, with
`schemaVersion: 1`). The snapshot includes the saved authoring metadata, ordered
chapters, characters, start scene, scenes and appearance, blocks and appearance,
and choices and their destinations. Graph IDs are values in the snapshot, not
foreign keys to mutable draft rows. A future session should store a foreign key
to the **version UUID** and use only that version's snapshot for playback/replay.
The catalogue projects metadata columns without loading or serializing the snapshot.

Publishing and draft mutations use the existing pessimistic experience-row
lock in Spring transactions. Under that lock publication revalidates, copies
the draft, inserts the version and its media links, and records PUBLISHED in
one commit. Authoring continues on the same mutable draft. There is no optimistic
form-revision check; this does not prevent one stale form from overwriting another.
Multi-request authoring workflows still consist of separate commits.

`published_story_media` has foreign keys to the version and the original media
asset. Any retained reference prevents deletion before file cleanup. Asset
replacement means uploading a new asset/key and editing the draft reference.
The migration adds database guards against changing/deleting version rows and
media links and against overwriting asset metadata. Keep the media directory
persistent and under application control; the database cannot protect files
changed or removed directly on disk.

**Existing installation:** stop backend writers; back up PostgreSQL and the
media volume together. Against the existing Studio database, run from the repository root:

```sh
psql -v ON_ERROR_STOP=1 -f backend/src/main/resources/db/migration/manual/V003__publish_story_versions.sql
```

Supply the normal PostgreSQL connection parameters/environment for that database.
Deploy/restart the backend only after the migration succeeds. No drafts are
backfilled as publications and no volume reset is needed. On an empty database,
first initialize the normal Studio schema with Hibernate (keep traffic disabled),
then apply the same SQL for the database guards. The repository has no automatic
migration runner.

The public catalogue is currently unpaginated. No public graph, historical
version browser, unpublish operation or media garbage collector is included.
There is no public cover field: the catalogue and detail page cannot discover
story media from private drafts. Public media URLs require an eligible asset ID.
