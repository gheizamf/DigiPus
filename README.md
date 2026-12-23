# DigiPus

DigiPus is a digital library for lending e-books. Readers can discover titles, borrow an available copy, and read it in their browser. Library staff manage the collection, set lending rules, and track activity from a staff dashboard.

[Getting started](#installation) · [Gmail setup](#gmail-smtp-setup) · [Developer guides](#development-guides)

## How DigiPus works

1. **Publish a title.** A staff member adds the book details, cover, and PDF, then sets the number of copies available for simultaneous loans.
2. **Find and borrow a book.** Visitors can browse the catalog. Readers register by email to borrow a copy or join the queue when all copies are in use.
3. **Read and keep track.** Members open borrowed books from **Rak Saya** (My Shelf), where they can see due dates and loan history. They can also save titles, track reading progress, and schedule reading sessions.
4. **Make the next copy available.** Members can return a book early. At the due date, the loan expires automatically. Members receive due-date reminders, and eligible members are notified when their turn arrives.

## What the project includes

| Area | Highlights |
| --- | --- |
| Catalog and reader | Searchable catalog, book details, and page-by-page reading for active loans. |
| Member account | Email activation, saved books, reading schedules, notifications, and loan history. |
| Library operations | Collection and file management, copy counts, lending policies, and dashboards for loans and queues. |

## Requirements

- Git.
- Docker with the Compose plugin. On Windows, run Docker Desktop in Linux containers mode.
- A Gmail sender account with 2-Step Verification and a Google App Password.

Run `docker version` and `docker compose version` in the terminal you plan to use.

## Installation

1. Clone the repository and create the local configuration file. In PowerShell or the IntelliJ terminal, run:

   ```powershell
   git clone https://github.com/gheizamf/DigiPus.git
   cd DigiPus
   Copy-Item .env.example .env
   ```

   On macOS or Linux, use `cp .env.example .env` for the copy step.

2. Follow [Gmail SMTP setup](#gmail-smtp-setup) to configure the sender in `.env`.
3. From the directory containing `compose.yaml`, start the application:

   ```bash
   docker compose up -d --build --wait
   docker compose ps
   ```

Compose runs the frontend, Spring Boot, and PostgreSQL. Flyway applies database migrations and loads the initial catalog. Once the services are ready, open [http://localhost:5173](http://localhost:5173).

## Gmail SMTP setup

DigiPus sends an activation link to the address entered at registration. One Gmail sender account can deliver these messages to Gmail, Outlook, and other email domains.

1. Sign in to the Google account that will send DigiPus email and enable **2-Step Verification**.
2. Open [Google App Passwords](https://myaccount.google.com/apppasswords) and create an App Password named **DigiPus SMTP**. [Google's App Password guide](https://support.google.com/accounts/answer/185833) explains account requirements.
3. Open `.env` next to `compose.yaml`. Fill in the Gmail address and the 16-character App Password, omitting any spaces used to group the characters. Git ignores this local file.

   ```dotenv
   DIGIPUS_GMAIL_USER=
   DIGIPUS_GMAIL_APP_PASSWORD=
   ```

| Variable | Purpose |
| --- | --- |
| `DIGIPUS_GMAIL_USER` | Gmail sender address. Required. |
| `DIGIPUS_GMAIL_APP_PASSWORD` | Google App Password for that sender account. Required. |
| `DIGIPUS_FRONTEND_PORT` | Host port for the frontend. Defaults to `5173`. |
| `DIGIPUS_EMAIL_LINK_ORIGIN` | Frontend URL included in activation emails. Defaults to localhost on the configured frontend port. Use a reachable HTTPS URL when recipients open links on other devices. |

For an older installation, remove the `COMPOSE_FILE` entry from `.env` and keep the previous Compose project name. Run `docker compose up -d --build --remove-orphans` to apply the current configuration while retaining the PostgreSQL and PDF volumes.

## Try DigiPus

1. Open [DigiPus](http://localhost:5173), select **Daftar** (Register), and enter an email address you can access.
2. In that mailbox, open **Verifikasi email DigiPus** and follow the activation link within 30 minutes. Enter your name and password, confirm the password, and select **Aktifkan akun** (Activate account).
3. Sign in, borrow an available title from the catalog, and check its due date in **Rak Saya** (My Shelf). If the title has a PDF, select **Baca Buku** (Read Book) from the active loan.

Compose enables the `demo` profile. A fresh database with default settings includes these local demo accounts.

| Role | Email | Password |
| --- | --- | --- |
| Staff | `petugas@kampus.example` | `DigiPus-Petugas` |
| Member | `anggota@kampus.example` | `DigiPus-Anggota` |

The demo profile simulates payments for loan extensions.

## Architecture

DigiPus runs as three Docker Compose services. Vue provides the interface, Spring Boot handles accounts and library operations, and PostgreSQL stores the application records. The backend keeps original PDFs in a private Docker volume and serves rendered pages after checking loan access. Gmail SMTP delivers account activation links.

## Repository structure

| Location | Contents |
| --- | --- |
| [`compose.yaml`](compose.yaml) | Frontend, backend, and PostgreSQL services. |
| [`frontend/`](frontend/) | Vue 3, TypeScript, PrimeVue 4, and Sakai. The Docker build uses Node.js 24. |
| [`backend/`](backend/) | Java 21, Spring Boot, Maven Wrapper, and Flyway migrations. |
| [`.env.example`](.env.example) | Compose settings template. |

## Development guides

- [Frontend setup and build checks](frontend/README.md)
- [Backend setup, SMTP, and API reference](backend/README.md)

Use `docker compose ps` to check service status and `docker compose logs --tail 100 backend` to inspect backend logs. Run `docker compose down` to stop the services and retain the PostgreSQL and PDF volumes.

## Troubleshooting

| Symptom | What to check |
| --- | --- |
| The terminal cannot find `docker` | Start Docker Desktop, reopen IntelliJ, and run `docker version` to check the client and server. |
| Compose asks for Gmail settings | Check that `.env` is next to `compose.yaml` and both Gmail values are filled in. |
| Gmail rejects SMTP authentication | Check that the 16-character App Password belongs to the sender account. After updating `.env`, run `docker compose up -d --wait backend` to reload the settings. |
| The verification email has not arrived | Check the recipient's inbox and Spam folder. Wait one minute before requesting another link. Check the backend status with `docker compose ps`. |
| The activation link points to localhost on another device | Set `DIGIPUS_EMAIL_LINK_ORIGIN` to the HTTPS frontend URL the recipient can reach. This setting changes the link in the email. |

## License and credits

The interface uses [Sakai by PrimeTek](frontend/LICENSE.md).
