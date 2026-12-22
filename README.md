# MORALITY

**Hamza Sayari** | [@chwerb](https://github.com/chwerb) | Individual IGL3 software engineering project

MORALITY lets readers explore philosophical dilemmas through branching stories. A decision changes which scene comes next. Reflection invites readers to reconsider their judgments without assigning a morality score or making a diagnosis.

- **Experiences:** browse published stories, filter by reading time, sign in, make choices and revisit personal journeys.
- **Studio:** create an experience, arrange chapters, scenes, blocks and choices, manage characters and images, inspect the story graph and publish a validated draft.
- **Release history:** publishing creates an immutable version. Existing sessions continue on their original version even after the writer changes the story.

[Report (PDF)](rapport/MORALITY-Rapport.pdf) | [Word source](rapport/MORALITY-Rapport.docx) | [Presentation](presentation/MORALITY-Soutenance.pptx)

## Installation and Deployment

### Prerequisites

- Docker Desktop
- Docker Compose
- Git

### Launch the application

Clone the repository, enter its root directory and run the command below. No local Java, Node, database setup or .env file is needed. Ports 4200, 8080 and 5433 must be available.

```bash
docker compose up --build
```

Wait for Spring Boot to start. A fresh database has no published stories. Register a writer, create a story in Studio and publish it to populate the catalogue.

For local demonstrations the container generates a new random signing key at startup. Sign in again after restarting it. For persistent logins, set JWT_SECRET in a private .env file using a Base64-encoded random key of at least 32 bytes (for example, the output of `openssl rand -base64 32`). See [authentication configuration](backend/AUTHENTICATION.md) for PowerShell. Replace the demo database credentials before deployment; do not change the credentials of an existing volume without migrating it.

### Application URLs

| Service | URL |
|---------|-----|
| Angular | http://localhost:4200 |
| REST API | http://localhost:8080/api/health |
| Swagger UI | http://localhost:8080/swagger |
| PostgreSQL | localhost:5433 |

### Docker Architecture

The application consists of three containers:

- Frontend: Angular with multi-stage Node/Nginx build.
- Backend: Spring Boot with Java 21.
- Database: PostgreSQL 17.

Persistent Docker volumes preserve database records
and uploaded media.

### Stop the application

```bash
docker compose down
```

## Architecture and Angular concepts

The browser calls same-origin `/api/` routes. Nginx serves the Angular 22 application and forwards those calls to Spring Boot. Controllers accept DTOs, services enforce ownership and narrative rules, and Spring Data JPA stores data in PostgreSQL. Uploaded files live in a separate media volume. Back up both volumes together.

- Standalone components declare their template dependencies. Experience cards receive data through `@Input` and emit navigation requests through `@Output`.
- The pure [duration pipe](frontend/src/app/features/experiences/duration.pipe.ts) formats the same estimate as "1 minute" on a detail page or "1 min" on a card.
- Signals and computed values update views. Reactive forms validate credentials, and injected services use HttpClient and RxJS to load data.
- Route guards guide navigation; the API enforces access. The auth interceptor limits bearer tokens to the API and invalidates expired sessions. [Shared error handling](frontend/src/app/core/http-error.ts) supplies safe connection, rate-limit and server messages while forms retain field-specific validation.

## Application screenshots

![Public landing page](docs/images/home.png)

![Studio sign-in](docs/images/login.png)

## REST API

Open [Swagger UI](http://localhost:8080/swagger) or the [OpenAPI document](http://localhost:8080/api-docs). Try GET /api/health without signing in. For protected requests, log in via POST /api/auth/login and enter the returned access token in **Authorize**. Writer resources require ownership.

![Swagger UI showing operations and authorization](docs/images/swagger.png)

## Testing

From the repository root with Node.js 24, npm and JDK 21:

```sh
cd frontend
npm ci
npm test -- --watch=false
npm run build
cd ../backend
./mvnw test
```

On Windows use `.\mvnw.cmd test`. Angular runs Vitest; Spring integration tests use an isolated H2 database. For a PostgreSQL smoke test, start Compose as above, load the home page and check that [proxied health](http://localhost:4200/api/health) returns UP and [the catalogue](http://localhost:4200/api/public/experiences) returns JSON. The [clean-checkout workflow](.github/workflows/compose.yml) also checks Swagger and the documented operations.

## External sources

- [Angular guides](https://angular.dev/guide/components) and [RxJS](https://rxjs.dev/guide/overview): component model and observable streams.
- [Spring Boot](https://docs.spring.io/spring-boot/), [Spring Security](https://docs.spring.io/spring-security/reference/) and [springdoc](https://springdoc.org/): API, authentication and OpenAPI conventions.
- [PostgreSQL 17](https://www.postgresql.org/docs/17/) and [Docker Compose](https://docs.docker.com/compose/): storage and deployment.
- Google Fonts: [Cormorant Garamond](https://fonts.google.com/specimen/Cormorant+Garamond) and [Inter](https://fonts.google.com/specimen/Inter).
