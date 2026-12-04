# Agent 4 — Studio frontend handoff

## Delivered scope

- Writer dashboard: totals, status filters, search and reusable experience cards.
- Experience workspace: overview, narrative totals and chapter/character navigation.
- Experience creation and metadata editing: shared reactive form with required, trimmed-length, maximum-length and whole-number duration validation.
- Chapters: create, edit, confirm removal of empty chapters and accessible up/down reordering. Chapters containing scenes cannot be removed; ordering does not determine graph connections.
- Characters: create and edit names, narrative roles and descriptions.
- Reusable loading, empty, retry, validation and save-error states. Failed writes preserve form values; pending requests disable duplicate submission. Route changes cancel stale reads and pending response handlers.

The existing StudioLayout and global CSS are reused without changes. All delivered source changes are inside this feature directory. Story graph, scene designer, publishing and media editing are outside this implementation.

## Coordinator: route integration required

The application route file has deliberately **not** been edited. Its existing `/studio` and `/studio/experiences` dashboard entries render the updated dashboard, but links to new feature pages require the coordinator to mount [STUDIO_ROUTES](./studio.routes.ts). The existing `/studio/media` dashboard placeholder is also unchanged.

Use these as children of the existing StudioLayout, retaining any separately owned Studio routes:

```ts
import { STUDIO_ROUTES } from './features/studio/studio.routes';

{
  path: 'studio',
  component: StudioLayout,
  // Apply the coordinator's writer authentication/authorization guards here.
  children: [
    ...STUDIO_ROUTES,
    // Preserve/integrate media and other agents' routes here.
  ],
}
```

| URL                                            | Component           | Purpose               |
| ---------------------------------------------- | ------------------- | --------------------- |
| `/studio`                                      | Dashboard           | Writer home           |
| `/studio/experiences`                          | Dashboard           | Experience collection |
| `/studio/experiences/new`                      | ExperienceEditor    | Create draft          |
| `/studio/experiences/:experienceId`            | ExperienceWorkspace | Overview              |
| `/studio/experiences/:experienceId/edit`       | ExperienceEditor    | Edit metadata         |
| `/studio/experiences/:experienceId/chapters`   | ChapterManager      | Chapter management    |
| `/studio/experiences/:experienceId/characters` | CharacterManager    | Character management  |

Keep `new` before the parameterized experience route. Components consume the `experienceId` parameter and react when it changes. No graph/designer route or fake publishing action is included.

## Coordinator: proposed API contracts, awaiting approval

These are **proposals**, not implemented or approved backend endpoints. The replaceable [StudioRepository](./models/studio.models.ts) interface is injected through [STUDIO_DATA](./services/mock-studio-data.ts). Provide an HTTP adapter for that token after contract approval; the adapter can combine resource responses with a fresh detail read if the API returns individual entities.

Proposed base: `/api/studio/experiences`. IDs are opaque strings; dates are ISO 8601 UTC. The frontend does not send a writer/owner ID or accept status changes through metadata forms.

| Method and suffix                              | Request                    | Success consumed by frontend                            |
| ---------------------------------------------- | -------------------------- | ------------------------------------------------------- |
| `GET /`                                        | None                       | `200 ExperienceSummary[]` (most recently updated first) |
| `POST /`                                       | `ExperienceInput`          | `201 StudioExperience`, initially `draft`               |
| `GET /{experienceId}`                          | None                       | `200 StudioExperience`                                  |
| `PUT /{experienceId}`                          | `ExperienceInput`          | `200 StudioExperience`                                  |
| `POST /{experienceId}/chapters`                | `ChapterInput`             | `201 StudioExperience`                                  |
| `PUT /{experienceId}/chapters/{chapterId}`     | `ChapterInput`             | `200 StudioExperience`                                  |
| `DELETE /{experienceId}/chapters/{chapterId}`  | None                       | `200 StudioExperience`                                  |
| `PUT /{experienceId}/chapters/order`           | `{ chapterIds: string[] }` | `200 StudioExperience`                                  |
| `POST /{experienceId}/characters`              | `CharacterInput`           | `201 StudioExperience`                                  |
| `PUT /{experienceId}/characters/{characterId}` | `CharacterInput`           | `200 StudioExperience`                                  |

Types and field limits:

- `ExperienceInput`: `title` (trimmed, 3–120), `summary` (trimmed, 10–280), `description` (optional, maximum 5000, empty string allowed), `theme` (trimmed, 3–80), `estimatedMinutes` (integer, 1–240).
- `ChapterInput`: `title` (trimmed, 3–120), `description` (optional, maximum 1000). Response Chapter adds `id`, one-based `position` and read-only `sceneCount`.
- `CharacterInput`: `name` (trimmed, 2–80), `role` (`protagonist | supporting | antagonist`), `description` (trimmed, 10–2000). Response StudioCharacter adds `id`.
- `ExperienceSummary`: ExperienceInput plus `id`, `status` (`draft | published`), `updatedAt`, `chapterCount`, `characterCount`, `sceneCount`.
- `StudioExperience`: ExperienceSummary plus ordered `chapters: Chapter[]` and `characters: StudioCharacter[]`.

Backend obligations for the integrating agents:

- Authenticate writers and enforce ownership for every experience and nested chapter/character. Client routing and the mock do not provide authorization.
- Return documented `400` validation, `401` unauthenticated, `403` forbidden (or the agreed ownership-hiding `404`), `404` missing and `409` conflict responses. Agree a safe public error DTO, for example `{ message, fieldErrors? }`; normalize it in the adapter to StudioDataError so the UI shows approved messages.
- Validate every chapter ID belongs to the experience. Reorder atomically with each current chapter present exactly once; return ordered chapters and refreshed totals/timestamp. Use revisions/ETags if approved to detect concurrent edits; the current mock has no concurrency model.
- Reject removal of chapters with scenes or historical references. Preserve recorded journeys and published narrative snapshots when editing metadata, order or character profiles. Published-version editing policy must be approved before real writes; the mock only represents a current working aggregate.
- Metadata updates must preserve status. Publishing requires a separately owned contract and must not happen implicitly on save.
- Document all approved endpoints in Swagger. No endpoint, authentication or database verification was performed in this frontend-only task.

## Mock behavior and design limitations

[MockStudioDataService](./services/mock-studio-data.ts) seeds three fictional experiences and simulates asynchronous responses. Writes are shared across Studio navigation within one application instance, then reset on refresh. It uses no localStorage, API or database; it is not a persistence or authorization implementation. Deterministic failures can be supplied through the data token in tests; no developer fault controls appear in the product UI.

Figma `get_design_context` and `get_screenshot` for nodes `5:60`, `5:114`, `5:181` and `5:253` were blocked by the account's Starter-plan MCP tool limit. No local exports were found. Layouts follow the repository's Studio design documentation, tokens, typography and controls. Pixel/asset fidelity to Figma remains unverified; no design images were substituted.

The preview used an ignored temporary Angular entry point to mount STUDIO_ROUTES under the existing StudioLayout. The application route file was never temporarily edited. Browser checks exercised native validation feedback, keyboard tab order and experience creation/navigation. Computed layout checks at widths 390 and 1440 found no horizontal document overflow for the dashboard, workspace and management pages; editor forms were also checked at 390. No animation was added, so the existing reduced-motion behavior is retained. This was a focused manual check, not an automated accessibility audit.

## Validation executed

From `frontend/`:

| Command/check                                                                | Result                                                                                                                                           |
| ---------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------ |
| `npm ci --no-audit --no-fund`                                                | Installed the existing lockfile dependencies; manifests and lockfile unchanged. Angular core 22.3.2, CLI 22.3.0, TypeScript 6.0.3, Vitest 5.1.2. |
| `npm run build`                                                              | Passed, production build with no budget warnings.                                                                                                |
| `npm test -- --watch=false --include='src/app/features/studio/**/*.spec.ts'` | Passed: 23 tests across four files.                                                                                                              |
| `npm test -- --watch=false`                                                  | 27 passed, four failed across 11 files (31 tests). All Studio tests passed.                                                                      |
| `npx tsc --noEmit --project tsconfig.app.json`                               | Passed.                                                                                                                                          |
| `npx tsc --noEmit --project tsconfig.spec.json`                              | Passed.                                                                                                                                          |
| `npx prettier --check src/app/features/studio`                               | Passed.                                                                                                                                          |
| `git diff --check`                                                           | Passed; Git reported only Windows line-ending conversion warnings.                                                                               |
| Temporary preview production build with STUDIO_ROUTES mounted                | Passed, including all five lazy page components; no budget warnings.                                                                             |
| Integrated-browser preview                                                   | Experience creation and redirect, management navigation, keyboard tab order, form errors, and responsive computed layout checks described above. |

The four full-suite failures are in unchanged tests: the root App spec expects the removed `Hello, morality-frontend` starter heading, and the PublicLayout, StudioLayout and PlayerLayout specs omit router providers required by their RouterLinks. These files were left with their owners. The route integration tests supply router providers and successfully render the existing StudioLayout.

Studio coverage includes dashboard filters and retries, form validation and error rendering, save-failure preservation, experience creation/edit navigation, chapter creation/edit/reorder/removal, scene-containing chapter protection, character creation/editing, missing resources, child scoping, cloned mock responses, parameter changes and stale save response cancellation. No real API or database test was run.

## Changed files

- Updated [dashboard.ts](./dashboard/dashboard.ts), [dashboard.html](./dashboard/dashboard.html), [dashboard.css](./dashboard/dashboard.css), [dashboard.spec.ts](./dashboard/dashboard.spec.ts).
- Added [experience-workspace.ts](./workspace/experience-workspace.ts), [experience-workspace.html](./workspace/experience-workspace.html), [experience-editor.ts](./workspace/experience-editor.ts).
- Added [chapter-manager.ts](./chapters/chapter-manager.ts), [chapter-manager.html](./chapters/chapter-manager.html), [chapter-manager.css](./chapters/chapter-manager.css).
- Added [character-manager.ts](./characters/character-manager.ts), [character-manager.html](./characters/character-manager.html), [character-manager.css](./characters/character-manager.css).
- Added [experience-card.ts](./components/experience-card.ts), [experience-card.css](./components/experience-card.css), [workspace-nav.ts](./components/workspace-nav.ts), [studio-state.ts](./components/studio-state.ts).
- Added [experience-form.ts](./components/experience-form.ts), [chapter-form.ts](./components/chapter-form.ts), [character-form.ts](./components/character-form.ts), [form-validation.ts](./components/form-validation.ts), [studio-forms.spec.ts](./components/studio-forms.spec.ts).
- Added [studio.models.ts](./models/studio.models.ts), [mock-studio-data.ts](./services/mock-studio-data.ts), [mock-studio-data.spec.ts](./services/mock-studio-data.spec.ts), [studio-workspace-state.ts](./services/studio-workspace-state.ts).
- Added [studio.routes.ts](./studio.routes.ts), [studio.routes.spec.ts](./studio.routes.spec.ts), [studio-page.css](./studio-page.css) and this handoff.

## Angular concepts for the oral presentation

Standalone components declare their own imports. Explicit `@Input` values and `@Output` events connect reusable forms to parent pages. Reactive forms hold values and validation rules; the trimmed-length validator rejects padding-only text. Signals drive page state and computed dashboard filters. Dependency injection supplies the mock repository through a token that an HTTP adapter can replace. Parameterized routes select experiences, while RxJS switchMap and teardown cancel stale responses. Studio styles compose existing global controls with feature-local layout rules.

Suggested commit message: `feat(studio): add writer workspace and authoring forms`

No commit, push, merge or remote pull request was performed.
