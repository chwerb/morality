# MORALITY project instructions

MORALITY is an individual university software engineering project: immersive philosophical storytelling with a branching narrative engine. Morality Experiences serves visitors; Morality Studio lets authenticated writers create, design and publish experiences. It is not a personality test or quiz. Moral rules identify possible tensions between judgments; never produce morality scores or psychological diagnoses.

## Working in this repository

- Inspect applicable instructions, git status, existing code and dependency versions before changing files. Preserve existing work, including uncommitted changes, and avoid unrelated refactoring or unnecessary version changes.
- Use the repository skill [morality-feature](.agents/skills/morality-feature/SKILL.md) for feature implementation and related fixes. Read its references only as needed: [architecture](.agents/skills/morality-feature/references/architecture.md), [design system](.agents/skills/morality-feature/references/design-system.md) and [requirements](.agents/skills/morality-feature/references/requirements.md).
- Keep solutions achievable for one student on a short deadline, maintainable and explainable during an oral presentation. Academic requirements are project-wide objectives, not permission to add unrelated features.

## Implementation conventions

- Use standalone Angular components and TypeScript with the existing feature-based structure: `core/`, `shared/`, [layouts/](frontend/src/app/layouts/), [features/](frontend/src/app/features/) and [app.routes.ts](frontend/src/app/app.routes.ts). Introduce missing directories only when needed.
- Reuse the global design system in [frontend/src/styles/](frontend/src/styles/). Use HTML/CSS without unnecessary UI frameworks. Inspect the relevant Figma screen when implementing a page if the integration is available; otherwise use local exports or design documentation and disclose any access limitation.
- Organize new Spring Boot code by feature, using controllers, services, repositories, entities and DTOs. Keep business logic in services; validate requests, document every endpoint in Swagger and enforce backend authorization and ownership.
- Inspect existing entities and migrations before changing persistence. Preserve narrative session history, replay integrity and persistent media. The target stack is Java 21, Maven, Spring Data JPA and PostgreSQL 17, with Angular/Nginx, backend and database deployed through Docker Compose; verify current configuration rather than assuming all parts exist.

## Boundaries and verification

- Never discard existing work or delete persistent database volumes without approval. Never commit secrets or `.env` files.
- Do not push, merge or create remote Pull Requests without authorization. The academic GitHub workflow does not grant that authorization.
- Run available checks appropriate to the change, review the diff and report only tests actually executed, along with limitations. For feature work, explain the relevant Angular or Spring Boot concepts and suggest a commit message.
