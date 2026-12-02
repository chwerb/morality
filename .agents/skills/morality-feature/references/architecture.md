# Architecture and repository orientation

## Stack and version discovery

Use standalone Angular components, TypeScript, HTML and CSS; Spring Boot with Java 21 and Maven; Spring Data JPA; PostgreSQL 17; a REST API documented through Swagger UI; Docker Compose; Git and GitHub. Avoid unnecessary UI frameworks and dependency upgrades.

Inspect the actual manifests, resolved dependencies and installed packages before using version-specific APIs. The following observations come from the repository when this skill was created and must be rechecked as it evolves:

| Source | Observed configuration |
| --- | --- |
| [frontend/package.json](../../../../frontend/package.json) | Angular dependency ranges `^22.2.0`, CLI/build `^22.2.4`, TypeScript `~6.0.2`, Vitest `^5.0.0`; npm `11.16.0` declared |
| [frontend/package-lock.json](../../../../frontend/package-lock.json) and installed packages | Angular core `22.3.2`, CLI `22.3.0`, TypeScript `6.0.3`, Vitest `5.1.2` at inspection |
| [backend/pom.xml](../../../../backend/pom.xml) | Spring Boot parent `4.2.0`, Java `21`, Spring Data JPA, validation, PostgreSQL driver, springdoc UI `3.2.1`; these are declarations, not proof of a successful build |
| [docker-compose.yml](../../../../docker-compose.yml) | `postgres:17`, database service and persistent `postgres_data` volume only |

## Frontend structure

Follow the existing feature-based organization under [frontend/src/app/](../../../../frontend/src/app/):

| Area | Responsibility |
| --- | --- |
| `core/` | Application services, guards, interceptors and shared domain models |
| `shared/` | Reusable components, custom pipes and validators |
| [layouts/](../../../../frontend/src/app/layouts/) | `PublicLayout`, `StudioLayout` and `PlayerLayout` shells |
| [features/](../../../../frontend/src/app/features/) | Product features and their pages |
| [app.routes.ts](../../../../frontend/src/app/app.routes.ts) | Route configuration, layout composition and route parameters |
| [app.config.ts](../../../../frontend/src/app/app.config.ts) | Application-wide providers |

At initial inspection, `core/` and `shared/` did not exist; create them only when there is a concrete use. Existing features are home, experience list, Studio dashboard and player. Routes include `/`, `/experiences`, `/studio`, `/studio/experiences`, `/studio/media` and `/play/:sessionId`. Studio experiences and media currently reuse the dashboard, so a route's existence does not prove its feature is implemented or protected.

Reuse standalone component imports and existing naming conventions. Use signals for state, services and dependency injection for shared behavior, reactive forms for forms, and HttpClient for API integration. Preserve explicit `@Input` and `@Output` examples required by the course even when newer Angular APIs are available. Add router guards and interceptors where appropriate, while keeping backend enforcement authoritative.

Global CSS is imported through [frontend/src/styles.css](../../../../frontend/src/styles.css). See [design-system.md](design-system.md) before UI changes; do not rebuild shared tokens and controls in component styles.

## Backend structure and API

The Java package root is [com/morality/backend/](../../../../backend/src/main/java/com/morality/backend/). At initial inspection it contained the application entry point, [HealthController.java](../../../../backend/src/main/java/com/morality/backend/controller/HealthController.java) and [OpenApiConfig.java](../../../../backend/src/main/java/com/morality/backend/config/OpenApiConfig.java). Domain features, entities and migrations were not present. Organize new domain code by feature, with controllers, services, repositories, entities and DTOs; do not move unrelated bootstrap code just to enforce a new structure.

- Controllers handle HTTP mapping, validation and response status; services own business rules and transactions; repositories own persistence access.
- Use DTOs for request/response contracts. Validate request bodies and return appropriate success, validation, authentication, authorization and missing-resource status codes. Do not expose password hashes, secrets or internal implementation details.
- Enforce authentication, authorization and writer ownership on the backend for protected operations. Angular guards alone are insufficient.
- Document every endpoint and its relevant request, response and error behavior in Swagger/OpenAPI. The existing health endpoint is `GET /api/health`.
- [application.properties](../../../../backend/src/main/resources/application.properties) currently sets backend port `8080`, Swagger UI `/swagger` and OpenAPI JSON `/api-docs`. Verify actual paths before using them; do not infer a global `/api` prefix from the README alone.

## Narrative data and persistence

Proposed entities are **User, Experience, Chapter, Character, Scene, SceneBlock, MediaAsset, Choice, Journey, Session, SceneVisit, Decision and MoralRule**. These describe intended domain concepts, not an implemented schema or permission to generate the whole model at once. Inspect existing entities, relationships, migrations and repositories before changing them. The initial configuration uses Hibernate `ddl-auto=update`; do not assume a migration system exists or alter schema management incidentally.

- A narrative is a directed graph of scenes and choices, not a fixed sequence of quiz questions. Writers can create arbitrary numbers of characters, chapters, scenes, content blocks and choices; avoid fixed counts or hardcoded branches.
- Scene blocks contain dynamic content and validated appearance properties. Validate supported block types and properties on the backend; rendering must not permit arbitrary executable content through stored appearance or content values.
- Store media metadata in PostgreSQL and uploaded files in persistent storage. Database metadata alone does not preserve uploaded files; keep references and access consistent with ownership.
- Preserve session history and replay integrity. Before changing or deleting narrative content or choice relationships, consider recorded SceneVisits and Decisions; choose the simplest compatible way to preserve historical meaning.
- MoralRule compares selected choices to reveal potential tensions between judgments. Never calculate a morality score or make psychological diagnoses.

## Validation and deployment

Discover commands from current configuration rather than assuming they remain unchanged:

| Scope | Commands and prerequisites |
| --- | --- |
| Angular, from [frontend/](../../../../frontend/) | `npm run build`; `npm test -- --watch=false`. The configured builder is `@angular/build:unit-test` with Vitest dependencies; inspect its supported options before filtering tests. |
| Spring Boot, from [backend/](../../../../backend/) | Windows: `.\mvnw.cmd test` or `.\mvnw.cmd verify`; other shells: `./mvnw test` or `./mvnw verify`. Java 21 and required dependencies must be available. Context tests may require PostgreSQL. |
| Deployment, from repository root | `docker compose up --build` is the required final deployment path. Inspect Compose services, Dockerfiles and configuration before claiming full application deployment. |

The [README.md](../../../../README.md) describes a target Angular/Nginx, Spring Boot and PostgreSQL deployment with persistent database and media storage. At skill creation, Compose defined only PostgreSQL and no Dockerfiles were found. Report the gap if relevant; do not implement deployment during unrelated feature work or claim the target is complete.

Use the existing test setup and meaningful behavioral checks. The initial Angular root spec still asserts a generated starter heading; this is a potential mismatch, not an executed test result. Report actual command outcomes and separate pre-existing failures from regressions. Never reset database volumes to make tests pass.
