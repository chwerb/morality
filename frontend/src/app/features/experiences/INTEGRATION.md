# Public frontend handoff

Implemented on `feature/public-ui` in the assigned public worktree. Changes are confined to the home and experiences features and public experience photographs. No backend, authentication, Studio, shared layout, global CSS, root route, dependency manifest or lockfile files were modified. Nothing was committed, pushed or merged. Docker was not started or stopped.

## Required route integration

The existing home and library routes already display their updated components inside `PublicLayout`. The integration agent must replace the existing `experiences` child route in [app.routes.ts](../../app.routes.ts) with:

```ts
{
  path: 'experiences',
  loadChildren: () => import('./features/experiences/experiences.routes')
    .then(m => m.EXPERIENCE_ROUTES),
}
```

Remove the now-unused direct `ExperienceList` import from that shared file. Do not add a second `PublicLayout`: the feature routes inherit the existing shell. The exported [EXPERIENCE_ROUTES](./experiences.routes.ts) provides the library at `/experiences` and details at `/experiences/:experienceId`. `experienceId` is currently a readable fixture ID such as `the-roots-of-evil`. The details component subscribes to parameter changes and shows a recovery state for unknown IDs.

**Until this shared route change is applied, card actions target unregistered detail URLs and the current application wildcard redirects them home.** The details page and the proposed route composition were verified through `RouterTestingHarness` and a temporary browser validation entrypoint, without changing the shared application routes.

## Other integration dependencies

- **Shared small-screen navigation:** at a 320px viewport, the existing [PublicLayout stylesheet](../../layouts/public-layout/public-layout.css) allows the navigation links and Studio button to overflow horizontally. All three feature page bodies fit at 320px; the whole page fits at 390px and above in the tested viewports. The integration agent should allow the navbar contents to wrap or compact its link/button spacing at narrow widths. The shared layout was left untouched.
- **Catalogue API:** [ExperienceService](./experience.service.ts) intentionally uses six local fixtures. Replace its catalogue data source when the public API is ready, mapping API IDs, media, themes, synopsis and duration to [Experience](./experience.ts). No HTTP or persistence behavior is claimed. Search currently matches title, subtitle, description and themes; theme and maximum-duration filters combine with search, and results support featured, shortest-first and title ordering.
- **Wave 5 playback handoff:** Begin redirects signed-out visitors to `/login?returnUrl=/experiences/:experienceId`. After authentication the visitor returns to detail and chooses Begin again. Signed-in Begin posts `{experienceId}` to `/api/narrative/sessions` and opens `/play/:sessionId` with the returned session ID. This requires the narrative backend and player branches.
- **Design review:** Figma MCP rejected design-context requests for `4:17`, `4:72` and `4:127`, plus the landing screenshot request, because its Starter-plan call limit was reached. No local exports were present. These pages therefore follow the documented visual system and use fallback photographs; exact Figma fidelity remains unverified. Review against the three screens when access is restored.

## Changed files

- Home: [home.ts](../home/home.ts), [home.html](../home/home.html), [home.css](../home/home.css), [home.spec.ts](../home/home.spec.ts).
- Library: [experience-list.ts](./experience-list/experience-list.ts), [experience-list.html](./experience-list/experience-list.html), [experience-list.css](./experience-list/experience-list.css), [experience-list.spec.ts](./experience-list/experience-list.spec.ts).
- Reusable card: [experience-card.ts](./components/experience-card/experience-card.ts), [experience-card.html](./components/experience-card/experience-card.html), [experience-card.css](./components/experience-card/experience-card.css), [experience-card.spec.ts](./components/experience-card/experience-card.spec.ts).
- Details: [experience-details.ts](./experience-details/experience-details.ts), [experience-details.html](./experience-details/experience-details.html), [experience-details.css](./experience-details/experience-details.css), [experience-details.spec.ts](./experience-details/experience-details.spec.ts).
- Data and routing: [experience.ts](./experience.ts), [experience.mock.ts](./experience.mock.ts), [experience.service.ts](./experience.service.ts), [experience.service.spec.ts](./experience.service.spec.ts), [experiences.routes.ts](./experiences.routes.ts).
- Public assets: [forest.jpg](../../../../public/images/experiences/forest.jpg), [coast.jpg](../../../../public/images/experiences/coast.jpg), [city.jpg](../../../../public/images/experiences/city.jpg), [lake.jpg](../../../../public/images/experiences/lake.jpg), [night.jpg](../../../../public/images/experiences/night.jpg), [mountains.jpg](../../../../public/images/experiences/mountains.jpg), and [source notes](../../../../public/images/experiences/README.md).
- This handoff: [INTEGRATION.md](./INTEGRATION.md).

## Validation

Commands run from the frontend directory:

```sh
npm ci --no-audit --no-fund
npm run build
npm test -- --watch=false --include='src/app/features/home/**/*.spec.ts' --include='src/app/features/experiences/**/*.spec.ts'
npm test -- --watch=false
```

- Production build: passed, with no budget warnings.
- Feature tests: **17 passed in five test files**. Coverage includes card input rendering/output events, combined search/theme/duration filters, empty-state recovery, sorting, source-order preservation, featured stories, route parameter updates, related-story exclusion and unknown IDs. Route tests mount the real `PublicLayout` once.
- Full suite: **20 passed, 4 failed**. The failures are in unchanged files: [app.spec.ts](../../app.spec.ts) expects the generated starter heading; [public-layout.spec.ts](../../layouts/public-layout/public-layout.spec.ts), [player-layout.spec.ts](../../layouts/player-layout/player-layout.spec.ts) and [studio-layout.spec.ts](../../layouts/studio-layout/studio-layout.spec.ts) lack router providers and fail with `NG0201: No provider found for ActivatedRoute`. These shared/out-of-scope tests need integration-agent fixes.
- Additional production build using a temporary feature-owned entrypoint: passed with the proposed detail routes mounted. This checks the details page in the actual production bundle and its style budget, even though the root routes must stay unchanged here.
- Headless Edge browser checks: home, library and details rendered at 1440, 768, 390 and 320px. All local photos loaded, card images retained their 10:7 ratio, feature bodies had no horizontal overflow, reduced motion disabled entry animations, and exactly one public shell rendered. Native keyboard entry searched the catalogue; Enter activated a theme filter and a card's navigation event. Unknown-story recovery passed. No browser errors were recorded. The shared navbar overflow at 320px is the limitation described above.
- Temporary preview entrypoint, browser script, browser profile and review screenshots were removed after validation. No browser-test dependency was added.

## Concepts for the oral presentation

Standalone components compose pages without feature NgModules. `ExperienceCard` receives an experience through explicit `@Input` binding and emits its ID through `@Output`; parents own navigation. Dependency injection gives each page access to one mock catalogue service. Signals hold search/filter state, and `computed` derives the visible stories and related recommendations. `toSignal` connects route-parameter changes to the details view and handles subscription cleanup. `@if` and `@for` render conditional and repeated content. The existing global tokens, buttons, forms, grids, focus treatment and reduced-motion rules supply the common visual system; component CSS controls page composition.

Suggested commit message: `feat(public): add cinematic home and experience catalogue previews`
