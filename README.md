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

Set these values in `.env`:

| Variable | Required | Description |
| --- | --- | --- |
| `DB_URL` | Yes | JDBC URL for the local MySQL database, for example `jdbc:mysql://localhost:3306/devtrack` |
| `DB_USERNAME` | Yes | MySQL username |
| `DB_PASSWORD` | Yes | Password for that MySQL user |
| `JWT_SECRET` | Yes | Base64-encoded signing key. Use a randomly generated key of at least 32 bytes; never reuse a real or production secret. |
| `JWT_EXPIRATION_MS` | Yes | JWT lifetime in milliseconds, for example `86400000` (24 hours) |

Generate a local Base64 secret (one way, using OpenSSL):

```bash
openssl rand -base64 32
```

Paste the output as the value of `JWT_SECRET` in your local `.env`. Do not commit `.env`, real passwords, or signing keys. `.env.example` contains placeholders only.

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
.\mvnw.cmd clean verify
.\mvnw.cmd spring-boot:run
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

The health endpoint is intended for process availability checks and does not require a JWT.

## Troubleshooting

- **Cannot connect to MySQL:** confirm that MySQL is running, the database exists, the JDBC URL includes the correct host/port/database, and the configured user has database privileges.
- **Could not resolve DB/JWT placeholders:** confirm the root-level `.env` exists and all five variables above are set. The `.env` file is loaded as Spring properties, so use `KEY=value` lines (do not wrap values in shell `export` commands).
- **Port 8080 is already in use:** stop the process using the port, or start the application with `./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=8081` and use port 8081 for the health check.
- **Maven build fails:** verify that JDK 21 is active (`java -version`) and rerun with `./mvnw -U clean verify` if dependency metadata needs refreshing.

## Secret-handling checklist

- Keep local credentials in `.env` only.
- Keep `.env.example` limited to safe placeholders.
- Never paste a production password or JWT signing secret into source code, documentation, commits, or issue comments.
- If a real secret was committed at any point, rotate/revoke it. Removing it in a later commit does not make the earlier exposure safe.
