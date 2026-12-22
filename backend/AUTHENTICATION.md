# MORALITY authentication API contract

Readers and writers share one account store, login, email namespace and bearer JWT.
Public catalogue metadata and cover media remain accessible without login.
**All `/api/experiences/**` authoring routes require WRITER**, and management services
still enforce experience ownership. Readers and writers can both participate.

Personal routes under `/api/narrative/sessions` require a valid bearer token. The
narrative engine derives ownership from `CurrentUserService.requireUserId()`
(or `UserPrincipal.id()`), never a client-supplied account ID, and scopes every
session lookup and history query to that ID. Session endpoints ship with the
narrative-engine branch; the reader-access branch does not implement execution.

## Runtime configuration

Java 21 and the existing PostgreSQL connection configuration are required.
Authentication adds these environment variables without changing shared application
properties or Docker configuration:

| Variable | Requirement |
| --- | --- |
| `JWT_SECRET` | Required. Base64 encoding of at least 32 cryptographically random bytes. No default. Missing, invalid or short secrets prevent startup. |
| `JWT_ISSUER` | Optional, defaults to `morality`. Must be nonblank. |
| `JWT_TTL_SECONDS` | Optional, defaults to `3600`. Integer from `60` through `86400`. |

Generate a secret for the current PowerShell process, then start the backend:

```powershell
$jwtRandom = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$jwtKeyBytes = New-Object byte[] 32
$jwtRandom.GetBytes($jwtKeyBytes)
$env:JWT_SECRET = [Convert]::ToBase64String($jwtKeyBytes)
$jwtRandom.Dispose()
.\mvnw.cmd spring-boot:run
```

Run from this backend directory. The Docker image generates an ephemeral key when none is supplied. For persistent sessions,
provide `JWT_SECRET` to the backend process/container through its environment. Keep
the same secret across application restarts and instances. Replacing it invalidates
existing tokens. Do not commit a secret or print it to logs.

Tokens use HS256 and contain `sub` (account UUID), `iss`, `aud: ["morality-api"]`,
`iat`, `exp` and an informational `role` claim. Verification fixes the algorithm to
HS256, checks signature, issuer, audience and expiry, and requires a valid account
UUID that still exists. Expiry has no grace period. Authorities come from the
database account, so an elevated role claim cannot grant extra permissions.

Passwords are stored as salted PBKDF2-HMAC-SHA256 hashes using 600,000 iterations
and a random 16-byte salt. Passwords and hashes are excluded from API responses;
passwords and tokens are redacted from authentication DTO string representations.

## Register a writer

`POST /api/auth/register` — public, `Content-Type: application/json`.

```json
{
  "email": "writer@example.com",
  "displayName": "Alex",
  "password": "A long example password!"
}
```

Email is required, must be valid and at most 254 characters, and is stripped of
surrounding whitespace and lowercased. Display name is required, stripped and at
most 80 characters. Password is required, must be nonblank and 8–128 characters;
it is never trimmed or truncated. Size validation follows Java string length.
Registration assigns `WRITER`; extra fields cannot select a role or an owner ID.

`201 Created` returns an access token and account:

```json
{
  "accessToken": "<signed-jwt>",
  "tokenType": "Bearer",
  "expiresIn": 3600,
  "user": {
    "id": "f9a95cb4-fab6-49e1-980a-a8424e73980d",
    "email": "writer@example.com",
    "displayName": "Alex",
    "role": "WRITER"
  }
}
```

`expiresIn` is the configured token lifetime in seconds. Registration signs the
user in immediately. Email uniqueness is enforced in the database, including
concurrent registration attempts.

| Status | Meaning |
| --- | --- |
| `201` | Account persisted; authentication response returned. |
| `400` | Invalid fields, missing body or malformed JSON. |
| `409` | Normalized email is already registered (`EMAIL_ALREADY_REGISTERED`). |

## Register a reader

`POST /api/auth/register-reader` uses the same request, success and error schemas
as writer registration. It always sets the persisted role and returned
`user.role` to `READER`; a submitted role or account ID cannot override it.
The existing public writer registration is intentional self-service authoring
with ownership restrictions, not an elevation of an existing reader account.
There is no role-change or account-conversion API.

On existing PostgreSQL installations apply
[V005](src/main/resources/db/migration/manual/V005__reader_role.sql) after V004
when integrating Wave 5. It expands the existing Hibernate-generated
`users_role_check` without changing any account, credential, or JWT secret.

## Log in

`POST /api/auth/login` — public, `Content-Type: application/json`.

```json
{
  "email": "writer@example.com",
  "password": "A long example password!"
}
```

Email uses the registration normalization and validation rules. Password is required,
nonblank and at most 128 characters. A validly formed incorrect password produces
`401`, including passwords shorter than the registration minimum.

`200 OK` returns the same authentication JSON shape as registration. Unknown emails
and incorrect passwords produce the same `401 UNAUTHORIZED` response. Unknown-account
attempts also perform password verification to reduce timing differences.

| Status | Meaning |
| --- | --- |
| `200` | Credentials verified; authentication response returned. |
| `400` | Invalid fields, missing body or malformed JSON. |
| `401` | Invalid credentials. |

## Current authenticated account

`GET /api/auth/me` — requires `Authorization: Bearer <accessToken>`.

`200 OK` returns:

```json
{
  "id": "f9a95cb4-fab6-49e1-980a-a8424e73980d",
  "email": "writer@example.com",
  "displayName": "Alex",
  "role": "WRITER"
}
```

`401 UNAUTHORIZED` means the header is missing, the JWT is malformed, tampered with,
expired or fails issuer/audience/subject validation, or its account no longer exists.

## Error JSON and authorization

Authentication validation errors use this shape; rejected input values are never echoed:

```json
{
  "status": 400,
  "code": "VALIDATION_FAILED",
  "message": "Invalid request",
  "fieldErrors": {
    "email": "must be a well-formed email address"
  }
}
```

Error codes are `VALIDATION_FAILED`, `MALFORMED_JSON`, `EMAIL_ALREADY_REGISTERED`,
`UNAUTHORIZED` and `FORBIDDEN`. `fieldErrors` is an empty object outside validation
failures. Field messages can vary with the failed constraint. Login `401` uses
`"message": "Invalid email or password"`; bearer authentication failures use:

```json
{
  "status": 401,
  "code": "UNAUTHORIZED",
  "message": "A valid bearer token is required",
  "fieldErrors": {}
}
```

Both `401` cases include `WWW-Authenticate: Bearer`. An authenticated ownership or
method-security denial returns:

```json
{
  "status": 403,
  "code": "FORBIDDEN",
  "message": "Access denied",
  "fieldErrors": {}
}
```

Public routes include `POST /api/auth/register`, `POST /api/auth/register-reader`,
`POST /api/auth/login`, the published catalogue and cover media, and GET requests for health
(`/api/health`), Swagger (`/swagger`, `/swagger-ui/**`) and OpenAPI
(`/api-docs`, `/api-docs/**`) are public. An invalid bearer token supplied even to a
public endpoint is rejected. All other routes require authentication. Security
error handlers also apply to management endpoints; validation advice is scoped to
the auth package and does not replace other features' exception handlers.

The API is stateless: no session cookies, form login or HTTP Basic. CSRF protection
is disabled because authentication uses explicit bearer headers. Nginx's existing
same-origin `/api/` proxy can forward those headers; cross-origin development
requires a separate CORS/proxy agreement. Logout means discarding the client token.
There is no refresh, logout/revocation or password-reset endpoint; tokens remain
valid until expiry unless the account is deleted or the signing secret changes.

## Ownership interface for Agent 3

The agreed imports and methods are:

```java
import com.morality.backend.user.User;
import com.morality.backend.user.Role;
import com.morality.backend.security.CurrentUserService;
import com.morality.backend.security.UserPrincipal;

// Inject CurrentUserService into a management service:
UUID ownerId = currentUser.requireUserId();
User owner = currentUser.requireUser();
```

[User](src/main/java/com/morality/backend/user/User.java) is a JPA entity with UUID
`getId()`, `getEmail()`, `getDisplayName()` and `getRole()`; the role enum currently
contains `WRITER` and `READER`. Its protected no-argument constructor supports Hibernate.
[CurrentUserService](src/main/java/com/morality/backend/security/CurrentUserService.java)
returns the authenticated UUID or entity; missing identity raises a Spring
`AuthenticationException`. `UserPrincipal` is available through
`@AuthenticationPrincipal` and exposes `id()`, `email()`, `role()`.

Use `@ManyToOne` from Experience to User. Derive ownership from the authenticated
identity; never accept an owner ID in request DTOs. Every management operation must
compare the owner with `requireUserId()`. Nested Chapter/Character operations check
parent Experience ownership before child lookup. Throw Spring Security's
`AccessDeniedException` for authenticated non-owners (`403`); absent/invalid identity
is `401`. There is no administrator ownership bypass.

OpenAPI's bearer scheme is **`bearerAuth`**. Annotate protected management operations
with `@SecurityRequirement(name = "bearerAuth")`. Method security is enabled if a
feature also needs `@PreAuthorize`.

## Verification and presentation notes

From this backend directory, run `./mvnw test` and `./mvnw verify` (Windows:
`.\mvnw.cmd test` / `.\mvnw.cmd verify`). The new test-only
[default profile](src/test/resources/application-default.properties) uses a uniquely
named H2 database in PostgreSQL compatibility mode and generates an ephemeral
signing secret. It leaves production properties and persistent data untouched.
These tests do not establish production PostgreSQL or Docker deployment behavior.

The controller maps HTTP and validates DTOs with `@Valid`. The injected service owns
registration/login and transaction boundaries. Spring Data JPA persists User and
enforces email uniqueness. Spring Security's resource-server filter verifies JWTs
before controller execution, then loads the account and authorities. Security
failures are JSON `401`/`403`; feature-scoped advice handles auth request errors.

Swagger UI is available at `/swagger`; the generated JSON at `/api-docs` documents
the auth operations, schemas, success codes and relevant failures.
