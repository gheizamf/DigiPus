# DigiPus Backend

The Spring Boot API handles member registration, catalog management, lending, and e-book access. PostgreSQL stores application data, and Flyway runs migrations at startup.

| Area | Responsibility |
| --- | --- |
| Accounts | Register members and send activation links through SMTP. |
| Lending | Store loans, queues, history, and lending policies in PostgreSQL. |
| E-book reader | Check for an active loan before serving a rendered page. |

## Requirements

- JDK 21.
- A running PostgreSQL instance, a database, and an application role with permission to run migrations.
- A Gmail sender account and App Password for member verification emails.

For the complete stack, follow the [Docker Compose installation guide](../README.md#installation).

## Run from IntelliJ

Open [`pom.xml`](pom.xml) as a Maven project in IntelliJ IDEA and select JDK 21. Run the following commands from the `backend/` directory in the IntelliJ terminal. The Maven Wrapper supplies the Maven version used by the project.

### PostgreSQL

Set the database connection in the same PowerShell session that will start the backend.

```powershell
$env:DIGIPUS_DB_URL = 'jdbc:postgresql://127.0.0.1:5432/digipus'
$env:DIGIPUS_DB_USER = 'digipus_app'
$env:DIGIPUS_DB_PASSWORD = [System.Net.NetworkCredential]::new(
    '', (Read-Host 'PostgreSQL password' -AsSecureString)
).Password
```

To seed the demo accounts in a new database, set these variables in the same session. The `demo` profile creates the accounts when they do not already exist.

```powershell
$env:SPRING_PROFILES_ACTIVE = 'demo'
$env:DIGIPUS_MEMBER_PASSWORD = 'DigiPus-Anggota'
$env:DIGIPUS_STAFF_PASSWORD = 'DigiPus-Petugas'
```

### Gmail SMTP

When running the Maven Wrapper directly, set the following variables in the same terminal. For Docker Compose, follow [Gmail SMTP setup](../README.md#gmail-smtp-setup) in the root README.

```powershell
$env:SPRING_MAIL_HOST = 'smtp.gmail.com'
$env:SPRING_MAIL_USERNAME = Read-Host 'Gmail sender address'
$env:DIGIPUS_MAIL_FROM = $env:SPRING_MAIL_USERNAME
$env:SPRING_MAIL_PASSWORD = [System.Net.NetworkCredential]::new(
    '', (Read-Host 'Google App Password' -AsSecureString)
).Password
$env:DIGIPUS_PUBLIC_ORIGIN = 'http://localhost:5173'
```

The [application configuration](src/main/resources/application.properties) uses SMTP port 587 with STARTTLS by default. Set `DIGIPUS_PUBLIC_ORIGIN` to the reachable frontend URL if recipients will open activation links on another device.

### Start the backend

```powershell
.\mvnw.cmd spring-boot:run
```

On macOS or Linux, export the same variables in your shell and run:

```bash
sh ./mvnw spring-boot:run
```

Open [`GET /api/books?size=1`](http://127.0.0.1:8080/api/books?size=1). A JSON response confirms that the API can query the catalog in PostgreSQL.

## API reference

| Route | Purpose |
| --- | --- |
| `/api/accounts/register`, `/api/accounts/verify` | Request an activation link and activate an account. |
| `/api/session/**` | Obtain a CSRF token, sign in, retrieve the profile, or sign out. |
| `/api/books`, `/api/books/{id}` | Browse the catalog or retrieve book details. |
| `/api/staff/**` | Manage the collection, assets, policies, dashboard, and loans. |
| `/api/member/**`, `/api/books/{id}/reader/**` | Member activity and e-book access. |

Use `GET /api/session/csrf` to obtain the header name and token for requests that change data. Login accepts the form fields `username` and `password`. Authenticated requests use the session cookie.

Database migrations live in [`src/main/resources/db/migration/`](src/main/resources/db/migration/). The backend stores original PDFs under `DIGIPUS_PDF_DIRECTORY`. The reader API checks for an active loan before returning rendered images.

## Build verification

```powershell
.\mvnw.cmd verify
```
