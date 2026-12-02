# Product and academic requirements

## Product scope

MORALITY is an individual university software engineering project: an immersive philosophical storytelling platform with a dynamic branching narrative engine and a professional authoring workspace. It is not a personality test or quiz application.

- **Morality Experiences:** cinematic interactive narratives for visitors, including exploration, narrative decisions, philosophical reflection and history. Use the relevant designs for details, analytics and Moral Mirror when those features are requested.
- **Morality Studio:** a workspace where authenticated writers create, design and publish experiences, with chapters, characters, a story graph, scene content, media, moral rules and writer analytics as requested.

Narratives are directed graphs of scenes and choices. Writers can create arbitrary numbers of characters, chapters, scenes, blocks and choices. Moral rules compare selected choices to identify potential tensions between judgments; they must never calculate a morality score or make psychological diagnoses. Preserve session history and replay integrity as content evolves.

These are project goals, not evidence that each capability exists. Determine current behavior from the code. Do not implement unrelated screens or the full proposed entity model as a side effect of a narrower request.

## Mandatory academic coverage

Ensure the application demonstrates all of the following over the project. Before changing an area, inspect existing evidence and preserve it. Fill relevant gaps within the requested feature; report unrelated gaps without silently expanding scope. Do not label a requirement complete without concrete implementation and, where applicable, successful verification.

| Requirement | Evidence to retain or provide |
| --- | --- |
| Reusable Angular components | Components reused across relevant pages or features |
| Explicit `@Input` and `@Output` communication | Clear parent-to-child inputs and child-to-parent events using these decorators; do not replace all examples with newer APIs |
| Data binding | Meaningful template interpolation, property binding, event binding or appropriate two-way binding |
| Structural directives or `@if` and `@for` | Conditional and repeated rendering in real feature templates |
| At least one custom pipe | A project-defined pipe used by a template |
| Services and dependency injection | Injected services responsible for reusable behavior or data access |
| Routing with route parameters | A meaningful parameterized route and component consumption of its parameter; the existing `/play/:sessionId` declaration alone does not demonstrate consumption |
| Reactive forms | Feature forms built with Angular reactive forms and validation feedback |
| At least one custom form validator | A project-defined validator integrated into a reactive form |
| HttpClient and complete CRUD for at least two entities | Frontend HTTP integration with working create, read, update and delete operations backed by persistent API behavior for two relevant entities |
| Signals for state management | Signals used for meaningful feature or shared state, not only a decorative example |
| Unit tests for at least one Angular service and component | Meaningful service and component tests, with actual execution results reported |
| Swagger documentation for every endpoint | OpenAPI descriptions of request/response contracts and relevant status codes |
| Docker deployment | Angular/Nginx, Spring Boot and PostgreSQL start through `docker compose up --build`, with persistent database and uploaded-media storage |
| GitHub Issues, feature branches and Pull Requests | A traceable development workflow, respecting authorization for remote actions |

**Bonus marks:** guards and interceptors. Use these where relevant and supported by the installed Angular version. Frontend route protection never replaces backend authorization and ownership checks.

Academic requirements do not require implementing every example in each feature or adding artificial abstractions. Keep examples connected to useful product behavior so the student can explain them.

## Acceptance criteria for feature work

- Scope the smallest complete feature that satisfies the user's request, integrating the frontend, API and persistence only as needed. Reuse existing functionality and keep business logic in backend services.
- Validate requests and scene-block appearance properties, protect writer-owned resources on the backend, and return appropriate HTTP status codes. Never expose password hashes, secrets or internal implementation details.
- Reuse the visual system and layouts; preserve accessibility, responsiveness and reduced-motion support. Inspect the relevant design evidence for page work; see [design-system.md](design-system.md).
- Inspect existing entities and migrations before model changes. Store media metadata in PostgreSQL and uploaded files in persistent storage; see [architecture.md](architecture.md) for narrative and persistence constraints.
- Verify the feature with available builds, meaningful tests and relevant endpoint checks, then review the diff for errors, security problems and unnecessary complexity.
- Explain what changed, why it works and the Angular or Spring Boot concepts involved so the student can defend the implementation in an oral presentation.

## Development boundaries and handoff

Keep the project achievable for one student with a short deadline. Prefer simple, maintainable implementations over overengineering. Preserve existing instructions, functionality and uncommitted work. Do not delete existing work or persistent database volumes without approval. Never commit secrets or `.env` files; inspect configuration without exposing their contents.

Do not push, merge or create remote Pull Requests without authorization. The academic GitHub requirement is not standing permission for those actions. Suggest a commit message after feature work; creating a commit requires the user's request or existing authorization.

Report the actual build, test and endpoint checks executed and their results, remaining limitations and any relevant academic gaps. Never claim tests passed unless they were executed successfully. If a check cannot run, state the blocker and which behavior remains unverified.
