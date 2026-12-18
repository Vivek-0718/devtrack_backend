# DevTrack Backend

REST API for the DevTrack project management application.

## Prerequisites

- **JDK 21** (the project compiles against Java 21).
- **MySQL 8.0 or newer** (or a compatible MySQL server).
- **Git**.
- Maven is optional: the repository includes the Maven Wrapper (`./mvnw` on macOS/Linux or `mvnw.cmd` on Windows).

Verify the installed tools:

```bash
java -version
./mvnw -version
```

On Windows PowerShell, use `./mvnw.cmd -version`.

## Clone the repository

```bash
git clone https://github.com/Vivek-0718/devtrack_backend.git
cd devtrack_backend
```

## Create the database

Start MySQL and create a database for local development:

```sql
CREATE DATABASE devtrack;
```

Create or choose a MySQL user with privileges on the `devtrack` database. Do not use production credentials for local development.

## Configure environment variables

The application imports an optional root-level `.env` file using Spring Boot's properties-file format. Copy the safe template and fill in values for your machine:

```bash
cp .env.example .env
```

On Windows PowerShell:

```powershell
Copy-Item .env.example .env
```

| Variable | Required | Description |
| --- | --- | --- |
| `DB_URL` | Yes | JDBC URL, e.g. `jdbc:mysql://localhost:3306/devtrack` |
| `DB_USERNAME` | Yes | MySQL username |
| `DB_PASSWORD` | Yes | Password for that MySQL user |
| `JWT_SECRET` | Yes | Base64-encoded signing key; use at least 32 random bytes |
| `JWT_EXPIRATION_MS` | Yes | Access-token lifetime in milliseconds; recommended short lifetime such as `900000` (15 minutes) |
| `REFRESH_TOKEN_TTL_MS` | No | Refresh-session lifetime in milliseconds; defaults to `604800000` (7 days) |
| `AUTH_COOKIE_SECURE` | No | Set to `true` for HTTPS deployments |
| `AUTH_COOKIE_SAME_SITE` | No | Refresh-cookie SameSite policy; defaults to `Lax` |
| `CORS_ALLOWED_ORIGINS` | No | Comma-separated exact browser origins; defaults to `http://localhost:5173` |

Generate a local Base64 secret (one way, using OpenSSL):

```bash
openssl rand -base64 32
```

Paste the output as the value of `JWT_SECRET` in your local `.env`. Do not commit `.env`, real passwords, or signing keys. `.env.example` contains placeholders only. Never use wildcard CORS origins with credentialed cookies.

## Authentication and session endpoints

| Method | Endpoint | Purpose |
| --- | --- | --- |
| POST | `/api/auth/register` | Register a developer account |
| POST | `/api/auth/login` | Authenticate; returns an access JWT and sets an HttpOnly refresh cookie |
| GET | `/api/auth/me` | Return the authenticated user's safe profile (ID, name, email, role, createdAt) |
| POST | `/api/auth/refresh` | Rotate the refresh cookie and issue a new access token |
| POST | `/api/auth/logout` | Revoke the refresh session and current access token; clear the cookie |

Refresh tokens are opaque random values. Only their SHA-256 hashes are stored in MySQL. The raw refresh token is sent only in an HttpOnly cookie scoped to `/api/auth`; JavaScript cannot read it. Browser refresh and logout requests must send an `Origin` matching `CORS_ALLOWED_ORIGINS`; requests without an Origin header are supported for non-browser clients. Refresh rotates the token on every successful call, so a previous refresh token cannot be replayed. Optimistic locking on refresh-token rows prevents two concurrent refresh requests from successfully rotating the same token.

The access token remains a bearer token in the response body and should be kept in client memory. Logout records the access token hash until its JWT expiry, so the token is rejected immediately by the JWT filter. Configure a short access-token lifetime and use HTTPS with `AUTH_COOKIE_SECURE=true` outside local development. `SameSite=None` requires a secure cookie.

The `/api/auth/me` response is a safe `UserResponseDto`; it never includes the password hash.

### Browser integration flow

Configure the frontend HTTP client to send credentials for auth requests (for example, Axios `withCredentials: true`). The refresh cookie is managed by the browser and must never be read or copied into JavaScript.

1. On application startup or page reload, call `POST /api/auth/refresh` with credentials included.
2. Keep the returned access token in memory, then call `GET /api/auth/me` with the bearer token to hydrate the current user's ID, name, email, and role.
3. On login, keep the returned access token in memory; the server sets the HttpOnly refresh cookie.
4. On logout, call `POST /api/auth/logout` with credentials included and the current bearer token, then clear the in-memory authentication state.
5. If refresh returns HTTP 401, clear client auth state and show the login screen.

Do not persist the access token in localStorage or sessionStorage. The browser automatically sends the HttpOnly cookie to the configured API host/path.

## Developer directory and bugs

| Method | Endpoint | Purpose |
| --- | --- | --- |
| GET | `/api/users?search=...` | Search/list up to 50 developer accounts for project-member selection; ADMIN/MANAGER only |
| GET | `/api/bugs` | List bugs from projects accessible to the current user |
| GET | `/api/projects/{projectId}/bugs` | List bugs for one accessible project |

Bug visibility follows the same project boundary as project access:

- ADMIN: bugs across all projects.
- MANAGER: bugs in projects they own.
- DEVELOPER: bugs in projects where they are a member.

The project-scoped bug endpoint remains available.

## Build and run

Run the tests and package the application:

```bash
./mvnw clean verify
```

Start the application:

```bash
./mvnw spring-boot:run
```

On Windows PowerShell:

```powershell
.mvnw.cmd clean verify
.mvnw.cmd spring-boot:run
```

The API uses Spring Boot's default port `8080`.

## Health check

Once the application has started, call:

```bash
curl -i http://localhost:8080/api/health
```

Expected response: **HTTP 200 OK** with a JSON body similar to:

```json
{
  "status": "Up",
  "application": "DevTrack"
}
```

The health endpoint does not require a JWT.

## Troubleshooting

- **Cannot connect to MySQL:** confirm MySQL is running, the database exists, the JDBC URL includes the correct host/port/database, and the configured user has database privileges.
- **Could not resolve DB/JWT placeholders:** confirm the root-level `.env` exists and all required variables are set. The `.env` file uses `KEY=value` properties lines (do not use shell `export` commands).
- **CORS or refresh-cookie problems:** verify the frontend origin exactly matches `CORS_ALLOWED_ORIGINS`, the frontend sends credentials, and production uses HTTPS with `AUTH_COOKIE_SECURE=true`. If setting `SameSite=None`, the cookie must be Secure.
- **Port 8080 is already in use:** stop the process using the port, or start with `./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=8081`.
- **Maven build fails:** verify JDK 21 is active (`java -version`) and rerun with `./mvnw -U clean verify` if dependency metadata needs refreshing.

## Secret-handling checklist

- Keep local credentials in `.env` only.
- Keep `.env.example` limited to safe placeholders.
- Never paste a production password or JWT signing secret into source code, documentation, commits, or issue comments.
- If a real secret was committed at any point, rotate/revoke it. Removing it in a later commit does not make the earlier exposure safe.
- Do not expose refresh tokens to frontend JavaScript; use the HttpOnly cookie flow.

