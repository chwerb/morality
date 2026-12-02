
## Installation and Deployment

### Prerequisites

- Docker Desktop
- Docker Compose
- Git

### Launch the application

```bash
docker compose up --build
```

### Application URLs

| Service | URL |
|---------|-----|
| Angular | http://localhost:4200 |
| REST API | http://localhost:8080/api |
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
