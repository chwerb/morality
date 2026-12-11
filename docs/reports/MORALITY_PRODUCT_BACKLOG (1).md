# MORALITY — Product backlog

Status baseline: [Wave 4 integration](./WAVE_4_INTEGRATION_REPORT.md) and [Wave 5 verification](./WAVE_5_INTEGRATION_REPORT.md). Status denotes the last verified scope. Prototype items marked Terminé are fixture-backed where explicitly noted.

Priorities: P0 critical, P1 high, P2 optional. GitHub board: Suivi du projet - Morality. Columns: Backlog / À faire / En cours / En revue / Terminé. Assign real issue owners and due dates when importing; no dates or individual owners are invented here.

Suggested labels: epic, frontend, backend, full-stack, devops, security, testing, documentation, academic, P0/P1/P2.


## Infrastructure, architecture and design

| ID | Issue | Priority | Status | Acceptance criteria |
|---|---|---|---|---|
| MOR-001 | Initialize Angular project | P0 | Terminé | Angular application compiles; project uses TypeScript and organized feature folders. |
| MOR-002 | Initialize Spring Boot project | P0 | Terminé | Java 21 backend starts and health endpoint responds. |
| MOR-003 | Configure PostgreSQL persistence | P0 | Terminé | Backend connects to PostgreSQL; saved basic resources survive restart. |
| MOR-004 | Create frontend and backend Dockerfiles | P0 | Terminé | Production frontend and backend images build. |
| MOR-005 | Configure Compose and Nginx API proxy | P0 | En revue | All three services start from a clean checkout; /api proxy and healthchecks work. |
| MOR-006 | Integrate JWT configuration and environment documentation | P0 | En revue | Required stable signing key is passed through environment; no secrets tracked; .env.example is accurate. |
| MOR-007 | Establish global CSS and layouts | P0 | Terminé | Public, Studio and Player layouts share design tokens and responsive styling. |
| MOR-008 | Create Figma maquettes and cinematic assets | P1 | Terminé | Public and Studio designs exist; asset usage and rights are documented. |
| MOR-009 | Maintain AGENTS.md, skills and integration workflow | P1 | En revue | Agents have clear file ownership, worktrees, contracts, commits and integration gates. |

## Public website

| ID | Issue | Priority | Status | Acceptance criteria |
|---|---|---|---|---|
| MOR-010 | Implement cinematic landing page | P1 | Terminé | Landing page shows introduction, featured stories and working navigation. |
| MOR-011 | Implement catalogue, search, filters and sorting | P1 | Terminé | Fixture-backed catalogue supports combined controls, responsive display and empty results. |
| MOR-012 | Implement experience detail page | P1 | Terminé | Synopsis, themes, duration, related stories and unknown-ID handling work with fixtures. |
| MOR-013 | Connect catalogue and details to published API | P0 | Terminé | Verified locally against the published catalogue and detail API; no fixture fallback. |
| MOR-014 | Connect Begin Experience action | P0 | Terminé | Eligible authenticated reader starts an actual session; draft or inaccessible stories cannot be played. |

## Authentication and authorization

| ID | Issue | Priority | Status | Acceptance criteria |
|---|---|---|---|---|
| MOR-015 | Implement writer registration, login and current account API | P0 | Terminé | Existing registration/login/me API validates input and stores hashed passwords. |
| MOR-016 | Implement JWT and writer ownership enforcement | P0 | Terminé | Existing protected resource endpoints reject invalid tokens and other writers' access. |
| MOR-017 | Implement Angular login and registration | P0 | En cours | Reactive forms submit to actual auth endpoints and display validation and errors. |
| MOR-018 | Implement auth service, Signals, interceptor and guards | P0 | En cours | Protected Studio routes require authentication; only intended API receives tokens; expiry and logout clear state. |
| MOR-019 | Enable authenticated participant access | P0 | Terminé | Readers and writers can start and resume stories; only writers can enter Studio and access private authoring APIs, subject to ownership. |
| MOR-020 | Account settings, recovery and token refresh | P2 | Backlog | Only supported account operations are exposed; secure recovery/refresh lifecycle documented if implemented. |

## Studio and persistent CRUD

| ID | Issue | Priority | Status | Acceptance criteria |
|---|---|---|---|---|
| MOR-021 | Create Studio dashboard and workspace prototype | P1 | Terminé | Mock dashboard, metadata editing and navigation work. |
| MOR-022 | Create chapter management prototype | P1 | Terminé | Mock chapter create/edit/reorder and deletion safeguards work. |
| MOR-023 | Create character management prototype | P1 | Terminé | Mock character create/edit and role selection work. |
| MOR-024 | Implement Experience REST CRUD | P0 | Terminé | Existing title/description/owner APIs support create/list/read/update/delete with validation. |
| MOR-025 | Implement Chapter REST CRUD | P0 | Terminé | Existing chapter API validates positions and parent ownership. |
| MOR-026 | Implement Character REST CRUD | P0 | Terminé | Existing character API validates inputs and parent ownership. |
| MOR-027 | Align persistent Experience metadata and lifecycle | P0 | En cours | Summary/theme/duration/status mapped consistently; legacy data preserved; metadata update cannot publish. |
| MOR-028 | Persist character roles | P0 | En cours | Narrative roles persist with validated enum values and safe legacy defaults. |
| MOR-029 | Implement atomic chapter reorder | P0 | En cours | Single transaction rejects invalid/stale memberships without partial changes. |
| MOR-030 | Connect Studio Experience CRUD to API | P0 | En cours | Create/edit/delete/list persist after reload; UI uses real auth and error responses. |
| MOR-031 | Connect chapter and character management to API | P0 | En cours | CRUD/reorder and deletion confirmations work against PostgreSQL; no production mock fallback. |
| MOR-032 | Display truthful dashboard counts | P1 | En cours | Counts derive from actual resources; unknown scene counts are not reported as zero. |

## Story builder backend

| ID | Issue | Priority | Status | Acceptance criteria |
|---|---|---|---|---|
| MOR-033 | Implement Scene entity and CRUD | P0 | En cours | Scenes belong to chapters and support validated types, metadata, coordinates and ownership. |
| MOR-034 | Implement SceneBlock entity and CRUD | P0 | En cours | Ordered title/text/dialogue/image/quote/divider blocks persist; references and appearance allowlist validated. |
| MOR-035 | Implement Choice entity and CRUD | P0 | En cours | Decision choices persist with valid destinations in the same experience and stable ordering. |
| MOR-036 | Implement start scene and graph retrieval | P0 | En cours | Start scene, default links and branching graph persist and are returned consistently. |
| MOR-037 | Implement graph validation | P0 | En cours | Incomplete drafts allowed; readiness checks invalid links, unreachable scenes, decision choices, start and ending conditions. |
| MOR-038 | Implement media upload and storage API | P0 | En cours | Allowed image types, size and signature validated; ownership and persistent storage enforced. |
| MOR-039 | Implement actual scene counts and dependency protections | P0 | En cours | Scene counts derive from database; deletion cannot orphan references; migration preserves data. |

## Visual authoring

| ID | Issue | Priority | Status | Acceptance criteria |
|---|---|---|---|---|
| MOR-040 | Implement visual graph editor | P0 | Verified locally | Writer creates, selects, edits and removes scenes; sees connections and persists node coordinates. **Evidence:** Studio browser: three scenes and two persisted branches; graph suite passed. |
| MOR-041 | Implement graph navigation and zoom/pan | P1 | Implemented; partially verified | Large graphs can be navigated; keyboard/list fallback available where practical. **Evidence:** Angular graph tests passed; full large-graph and accessibility smoke remain open. |
| MOR-042 | Implement choice and link configuration UI | P0 | Verified locally | Writer configures start scene, default links and decision destinations through real API. **Evidence:** Studio browser: start scene, two decision destinations, readiness validation and reload. |
| MOR-043 | Implement scene designer and content-block editor | P0 | Verified locally | Writer creates/edits/reorders supported blocks and character dialogue using persistent APIs. **Evidence:** Studio browser: saved text, character dialogue and image blocks; Angular editor tests passed. |
| MOR-044 | Implement scene appearance controls | P1 | Verified in tests | Supported typography, alignment and colors are saved without arbitrary executable HTML/CSS. **Evidence:** Angular regression tests cover intentional edits, clears and zero; no concurrent live-editor check. |
| MOR-045 | Implement reusable SceneRenderer and live preview | P0 | Studio verified; player deferred | Studio preview and player use the same safe renderer with typed inputs and outputs. **Evidence:** Studio renderer preview persisted after reload; player reuse awaits reader-session work. |
| MOR-046 | Implement media library and selector | P0 | Verified locally | Upload/list/preview/select/delete media; authenticated retrieval, object URL cleanup and reference conflicts handled. **Evidence:** Live upload, picker, authenticated preview and ownership checks; source-owner mocked deletion/conflict checks. |

## Publishing and versions

Wave 4 publishing and the public catalogue are integrated locally. See the [API contract](../api/PUBLISHING_API_CONTRACT.md) and [integration report](./WAVE_4_INTEGRATION_REPORT.md). Version-pinned playback remains deferred.

| ID | Issue | Priority | Status | Acceptance criteria |
|---|---|---|---|---|
| MOR-047 | Implement publication readiness interface | P0 | Terminé | Verified actionable issues and disabled publishing for an incomplete draft. |
| MOR-048 | Implement transactional publication | P0 | Terminé | Verified owner-only publication, invalid-draft rejection and sequential version creation. |
| MOR-049 | Implement immutable publication/version strategy | P0 | Terminé | Both snapshots and media references are retained; future sessions can pin the version UUID. |
| MOR-050 | Implement public read APIs and published media access | P0 | Terminé | Verified anonymous catalogue, details and eligible media; private draft access remains protected. |
| MOR-051 | Implement author preview and draft revision workflow | P1 | Terminé | Verified private preview and draft edits that do not change the existing public release. |

## Narrative engine and playback

| ID | Issue | Priority | Status | Acceptance criteria |
|---|---|---|---|---|
| MOR-052 | Implement journey and session persistence | P0 | Terminé | Authenticated reader starts a session pinned to published version; current scene/status are persisted. |
| MOR-053 | Implement SceneVisit and Decision tracking | P0 | Terminé | Each visit and chosen option are recorded in order, including revisits where allowed. |
| MOR-054 | Implement server-authoritative narrative transitions | P0 | Terminé | Only choices available for the current scene can advance session; retries cannot duplicate decisions; ending completes session. |
| MOR-055 | Implement cinematic narrative player | P0 | Terminé | Player renders ordered blocks, character dialogue, images, choices and endings from real session state. |
| MOR-056 | Implement resume, completion and authored reflection | P0 | Terminé | Reload restores the attempt; authored reflection scenes render on arrival; the ending offers Journey and restart. Generated reflection remains in MOR-059–060. |
| MOR-057 | Implement reader history and replay | P1 | Terminé | History lists own sessions; replay creates a new attempt and preserves original recorded decisions/version. |

Wave 5 items above were verified locally. See the [shared contracts](../api/WAVE_5_INTEGRATION_CONTRACT.md) and [integration report](./WAVE_5_INTEGRATION_REPORT.md) for the tests and limits.

## Moral reflection and community analytics

| ID | Issue | Priority | Status | Acceptance criteria |
|---|---|---|---|---|
| MOR-058 | Implement configurable MoralRule model and CRUD | P1 | Backlog | Writer defines relevant choice pairs, principle and reflection text; versioned references remain valid. |
| MOR-059 | Implement Moral Mirror and contradiction detection | P1 | Backlog | Explicit rules compare appropriate decisions without mixing replays accidentally; no morality scores or psychological diagnoses. |
| MOR-060 | Implement philosophical reflection UI | P1 | Backlog | Participant sees contextual explanations and can review the decisions that triggered them. |
| MOR-061 | Implement community decision analytics | P1 | Backlog | Real aggregated responses include counts/percentages and defined completion/replay inclusion rules; no individual identities exposed. |
| MOR-062 | Implement writer analytics dashboard | P1 | Backlog | Authorized writer sees aggregate choice distributions and completion metrics for own stories. |

## Story content and demonstration

| ID | Issue | Priority | Status | Acceptance criteria |
|---|---|---|---|---|
| MOR-063 | Create a complete The Roots of Evil experience | P0 | À faire | Writer creates coherent chapters, characters, at least two meaningful branches, ending and reflection using application. |
| MOR-064 | Create aesthetic morality experience | P1 | À faire | Cockroach/butterfly dilemma explores aesthetic bias using purposeful choices and reflection. |
| MOR-065 | Prepare additional story content and visual assets | P2 | Backlog | Optional anthology content is coherent, ethically framed and has documented media provenance. |

## Quality, integration and academic delivery

| ID | Issue | Priority | Status | Acceptance criteria |
|---|---|---|---|---|
| MOR-066 | Finish Wave 2 agent handoffs and integration | P0 | En revue | Four committed branches reviewed and merged in dependency order; auth/API overlaps resolved; actual tests documented. |
| MOR-067 | Verify full-stack author-to-reader workflow | P0 | Terminé | Verified locally: Studio graph and image, publication, reader sign-in, decisions, resume, ending, replay and restart persistence. |
| MOR-068 | Verify security and database migrations | P0 | Terminé | Verified locally: roles, cross-owner access, invalid references, draft leakage, duplicate transitions and additive PostgreSQL migrations. |
| MOR-069 | Verify Angular academic requirements | P0 | En revue | Explicit Input/Output, data binding, structural directives/control flow, custom pipe, services/DI, route params, reactive custom validation, HttpClient CRUD, Signals and any required module evidence are mapped to code. |
| MOR-070 | Verify Angular service/component unit tests | P0 | En revue | At least one of each required type passes; relevant regression tests maintained; actual commands recorded. |
| MOR-071 | Complete backend tests and Swagger documentation | P0 | En revue | At least two persistent entities have full CRUD; every endpoint documents request/response/params/errors; screenshot added to README. |
| MOR-072 | Verify responsive UI, accessibility and browser regressions | P1 | Backlog | Desktop/mobile layouts, keyboard/focus, meaningful labels, reduced motion and critical browser flows checked. |
| MOR-073 | Validate one-command Docker deployment | P0 | En revue | Fresh checkout with documented environment starts via docker compose up --build; all services work; data/media retained. |
| MOR-074 | Complete README, setup instructions and external source credits | P0 | Backlog | Prerequisites, run commands, URLs, Swagger screenshot, architecture and source credits present; no secrets. |
| MOR-075 | Complete GitHub Issues, board and PR evidence | P0 | En revue | Every issue has owner, description, due date and status; branches/PRs recorded; course repo naming and teacher access verified. |
| MOR-076 | Write final project report PDF | P0 | Backlog | Report explains problem, architecture, UML/database model, Angular concepts, API, tests and limitations. |
| MOR-077 | Prepare presentation and individual demo | P0 | Backlog | Slides and demo script cover end-to-end workflow; student can explain design decisions and code. |
| MOR-078 | Prepare final submission and recovery plan | P0 | Backlog | Repository, report, slides and teacher access verified; demo account/data and reproducible backup procedure documented. |

## Recommended execution sequence

1. Integrate Wave 2 and resolve JWT deployment.
2. Validate persistent authenticated Studio CRUD.
3. Deliver story graph, scene designer and media picker against agreed API contracts.
4. Publish an immutable playable version and expose public metadata.
5. Implement persistent branching sessions and shared player renderer.
6. Complete moral rules, reflection, replay and analytics.
7. Validate a complete demo story and deliver all academic artifacts.

Keep testing and documentation active throughout. Prioritize P0; implement P1 moral features before optional polish to preserve the project identity.
