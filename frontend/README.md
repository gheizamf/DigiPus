# DigiPus Frontend

The DigiPus web interface uses Vue 3, TypeScript, and PrimeVue Sakai. It provides the public catalog, the member reading area, and the staff dashboard.

| Role | Main pages |
| --- | --- |
| Visitor | Home, catalog, book details, registration, and sign-in. |
| Member | My Shelf, e-book reader, queue, reading schedule, and notifications. |
| Staff | Dashboard, collection management, and lending policies. |

## Requirements

- Node.js 24 and npm, matching the build environment in the [Dockerfile](Dockerfile).
- A running DigiPus backend. See [Start the backend](../backend/README.md#start-the-backend).

For the complete stack, follow the [Docker Compose installation guide](../README.md#installation).

## Local development

From the repository root, run:

```bash
cd frontend
npm ci
npm run dev
```

During development, the [Vite configuration](vite.config.mjs) proxies `/api/` to `http://127.0.0.1:8080`. Start the backend at that address before testing the catalog. In Docker Compose, [Nginx](nginx.conf) serves the frontend assets and forwards API requests to Spring Boot.

Open [DigiPus](http://localhost:5173), select **Katalog Buku** (Book Catalog), and open a book. The catalog and detail page load their data from the API.

### Registration and activation

Select **Daftar** (Register) and enter an address you can access. The backend sends **Verifikasi email DigiPus** to that address. Open the link within 30 minutes, complete the profile, and select **Aktifkan akun** (Activate account). Configure the sender using the [Gmail SMTP setup guide](../README.md#gmail-smtp-setup).

## Source structure

| Location | Contents |
| --- | --- |
| [`src/router/index.js`](src/router/index.js) | Routes and page access checks. |
| [`src/views/`](src/views/) | Visitor, member, and staff pages. |
| [`src/components/`](src/components/) | Catalog, form, and reader components. |
| [`src/layout/`](src/layout/) | Sakai layout, navigation, and theme controls. |
| [`src/service/digipusApi.ts`](src/service/digipusApi.ts) | API client, session handling, and CSRF tokens. |

## Build verification

```bash
npm run type-check
npm run build
```

Vite writes the production build to `dist/`.

## License and credits

The interface uses the [Sakai template by PrimeTek](LICENSE.md).
