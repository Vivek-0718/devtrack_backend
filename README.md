# DevTrack Backend

REST API for the DevTrack project management application.

## Prerequisites

- **JDK 21**
- **MySQL 8.0 or newer**
- **Git**
- Maven is optional; the repository includes the Maven Wrapper.

## Clone and configure

```bash
git clone https://github.com/Vivek-0718/devtrack_backend.git
cd devtrack_backend
cp .env.example .env
```

Create the local database:

```sql
CREATE DATABASE devtrack;
```

Fill in the database credentials and generated Base64 JWT secret in `.env`. Never commit `.env` or production secrets.

| Variable | Purpose |
| --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | MySQL connection |
| `JWT_SECRET` | Base64-encoded signing key of at least 32 random bytes |
| `JWT_EXPIRATION_MS` | Short-lived access-token lifetime; 900000 is 15 minutes |
| `REFRESH_TOKEN_TTL_MS` | Refresh-session lifetime; default is 7 days |
| `AUTH_COOKIE_SECURE` | Set true when serving over HTTPS |
| `AUTH_COOKIE_SAME_SITE` | Refresh-cookie SameSite policy; default Lax |
| `CORS_ALLOWED_ORIGINS` | Comma-separated allowed browser origins |

Generate a local signing key with:

```bash
openssl rand -base64 32
```

## Authentication and session endpoints

| Method | Endpoint | Purpose |
| --- | --- | --- |
| POST | `/api/auth/register` | Register a developer account |
| POST | `/api/auth/login` | Authenticate; returns a bearer access token and sets an HttpOnly refresh cookie |
| GET | `/api/auth/me` | Return the authenticated user's safe profile (ID, name, email, role, createdAt) |
| POST | `/api/auth/refresh` | Rotate the refresh cookie and issue a new access token |
| POST | `/api/auth/logout` | Revoke the refresh session and current access token; clear the cookie |

Refresh tokens are opaque random values. Only their SHA-256 hashes are stored in MySQL. The raw refresh token is sent only in an HttpOnly cookie scoped to `/api/auth`; JavaScript cannot read it. Refresh rotates the token on every successful call, so a previous refresh token cannot be replayed. A database version field prevents two concurrent refresh requests from successfully rotating the same refresh-token row.

The access token remains a bearer token in the response body and should be kept in client memory. Logout records the access token hash until its JWT expiry, so that token is rejected immediately by the JWT filter. Inactive refresh tokens cannot be used again. Configure a short access-token lifetime and use HTTPS with `AUTH_COOKIE_SECURE=true` outside local development.

### Browser integration flow

Configure the frontend HTTP client to send credentials for auth requests (for example, Axios `withCredentials: true`). The refresh cookie is managed by the browser and must never be read or copied into JavaScript.

1. On application startup or page reload, call `POST /api/auth/refresh` with credentials included.
2. Keep the returned access token in memory, then call `GET /api/auth/me` with the bearer token to hydrate the current user's ID, name, email, and role.
3. On login, keep the returned access token in memory; the server sets the HttpOnly refresh cookie.
4. On logout, call `POST /api/auth/logout` with credentials included and the current bearer token, then clear the in-memory authentication state.
5. If refresh returns HTTP 401, clear client auth state and show the login screen.

Do not persist the access token in localStorage or sessionStorage. The browser automatically sends the HttpOnly cookie only to the configured API origin/path.

The `/api/auth/me` response is a safe `UserResponseDto`; it never includes the password hash.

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

```bash
./mvnw clean verify
./mvnw spring-boot:run
```

On Windows PowerShell:

```powershell
.mvnw.cmd clean verify
.mvnw.cmd spring-boot:run
```

The API runs on port `8080`. The health endpoint is public at `GET /api/health`.

## Security notes

- Route guards in the frontend are for user experience only; backend authorization remains authoritative.
- CORS uses explicit origins and credentials; never configure wildcard origins with credentialed cookies.
- Use HTTPS and `AUTH_COOKIE_SECURE=true` in deployed environments.
- Refresh tokens are stored hashed, rotated after use, and revoked at logout.
- Access tokens are short-lived and revoked server-side on logout.
- Expired token rows can be pruned periodically as an operational maintenance task.
