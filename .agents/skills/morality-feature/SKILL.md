---
name: morality-feature
description: Implement or modify features and related fixes in this MORALITY repository's Angular Experiences platform, writer Studio and Spring Boot API, following its narrative model, design system and university requirements.
---

# MORALITY feature implementation

Deliver the smallest complete implementation of the requested feature that the student can understand and defend. Preserve existing functionality and instructions in the root [AGENTS.md](../../../AGENTS.md) and any applicable nested instructions. An invocation does not authorize unrelated features, dependency upgrades or remote GitHub actions.

## Read relevant context

- Read [requirements.md](references/requirements.md) to identify the requested product behavior and relevant academic obligations. Treat its checklist as project-wide coverage; do not implement every requirement in each feature.
- Read [architecture.md](references/architecture.md) for changes involving Angular structure, API integration, backend behavior, persistence or deployment. Its repository snapshot is orientation, not a substitute for inspecting current files.
- Read [design-system.md](references/design-system.md) for UI work, including the relevant Figma node, existing CSS sources and accessibility constraints. Backend-only work does not require design inspection.

## Implementation workflow

1. **Inspect the repository.** Check applicable project instructions and `git status --short`; inspect relevant tracked and untracked files, existing tests, dependency manifests, lockfiles and installed versions when available. For Java, inspect Maven configuration and resolved dependencies when needed. Verify support before using version-specific APIs; do not change versions unnecessarily or overwrite existing work.
2. **Identify requirements and design.** Map the request to the relevant product behavior and academic requirements. For a page, inspect its Figma screen through the integration if available. Otherwise look for local exported maquettes or design documentation and use existing UI conventions. State any missing design evidence; never claim to have inspected inaccessible designs.
3. **Choose the smallest complete scope.** Identify the necessary UI, state, API, authorization and persistence changes, with observable acceptance criteria. Distinguish existing infrastructure from planned capabilities. Ask only when a missing decision materially blocks the feature; do not expand scope to fill unrelated project gaps.
4. **Reuse existing work.** Find reusable components, services, models, DTOs, validators and CSS before adding equivalents. Keep shared styling in the global design system and component CSS specific to the feature. Preserve layout and route conventions.
5. **Implement the requested behavior.** Make the necessary changes without unrelated refactoring. Keep business logic out of controllers, validate external input and enforce backend authorization and ownership. Preserve narrative graph flexibility, recorded journeys and replay integrity when the feature touches them.
6. **Validate appropriately.** Discover current build and test commands from the repository, then execute relevant checks. Add or adapt meaningful tests for changed behavior, including relevant academic test coverage. For UI changes, check responsive layouts, keyboard access and reduced motion when applicable. Report unavailable dependencies, environment blockers and existing failures accurately; do not present inspection as a passing test.
7. **Verify affected APIs.** If API behavior changes, document every affected endpoint in Swagger/OpenAPI and verify success, validation, relevant failure and authorization behavior. Report the endpoints and verification actually performed, including any running-server or database limitations.
8. **Review the diff.** Inspect new files as well as tracked changes for errors, exposed secrets, missing ownership checks, regressions and unnecessary complexity. Confirm only requested changes were made and existing work was preserved.
9. **Explain the implementation.** Describe what changed, why it satisfies the feature and the Angular or Spring Boot concepts involved, in language suitable for the student's oral presentation.
10. **Hand off honestly.** Report commands and tests actually executed, results, remaining limitations and a suggested commit message. Do not claim unexecuted tests passed. Do not commit, push, merge or create remote Pull Requests merely because the academic workflow mentions them.

## Execution boundaries

Keep the work achievable for one student on a short deadline. Do not discard existing work, reset persistent data or remove database volumes without approval. Never commit secrets or `.env` files. Respect the user's existing authorization; obtain authorization before any otherwise unauthorized push, merge or remote Pull Request creation.
