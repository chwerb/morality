
## Installation and Deployment

### Prerequisites

- Docker Desktop
- Docker Compose
- Git

### Configure authentication

Before the first launch, create your local environment file from [.env.example](.env.example).
Do not overwrite an existing [.env](.env) or change credentials for an existing database.
In PowerShell:

```powershell
if (-not (Test-Path -LiteralPath .env)) { Copy-Item .env.example .env }
$jwtKeyBytes = New-Object byte[] 32
$jwtKeyGenerator = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$jwtKeyGenerator.GetBytes($jwtKeyBytes)
$jwtKeyGenerator.Dispose()
[Convert]::ToBase64String($jwtKeyBytes)
```

Copy the generated value into `JWT_SECRET` in [.env](.env). Keep this file private and
uncommitted. Compose refuses to start when the value is missing or empty; the backend
also validates its Base64 format and minimum decoded length of 32 bytes. Keep the key
stable across restarts. Rotating it invalidates previously issued tokens, so writers
must sign in again.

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
