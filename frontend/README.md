# DigiPus Frontend

Antarmuka web DigiPus untuk katalog e-book, ruang baca anggota, dan pengelolaan koleksi oleh petugas. Aplikasi menggunakan Vue 3, TypeScript, dan komponen PrimeVue Sakai.

## Requirements

- Node.js 24 dan npm, sesuai lingkungan build pada [Dockerfile](Dockerfile).
- Backend DigiPus yang dapat diakses dari lingkungan pengembangan. Lihat [panduan backend](../backend/README.md#quick-start).

## Installation

Jalankan dari direktori `frontend/`.

```bash
npm ci
```

## Configuration

Saat pengembangan, [konfigurasi Vite](vite.config.mjs) meneruskan permintaan `/api/` ke `http://127.0.0.1:8080`. Jalankan backend pada alamat tersebut sebelum membuka Katalog. Pada instalasi Docker Compose, [Nginx](nginx.conf) melayani aset frontend dan meneruskan API ke layanan backend.

## Quick start

```bash
npm run dev
```

Buka [DigiPus](http://localhost:5173), pilih **Katalog Buku**, lalu buka detail salah satu judul. Jika API terhubung, daftar dan detail buku tampil dari data backend.

### Pendaftaran dan aktivasi

Buka **Daftar** dan masukkan alamat email yang bisa diakses. Backend mengirim pesan **Verifikasi email DigiPus**. Buka tautannya dalam 30 menit, lengkapi profil, lalu klik **Aktifkan akun**. Kredensial SMTP dikonfigurasi di backend melalui [panduan konfigurasi proyek](../README.md#konfigurasi).

## Documentation

| Lokasi | Isi |
| --- | --- |
| [`src/router/index.js`](src/router/index.js) | Rute dan pemeriksaan akses halaman. |
| [`src/views/`](src/views/) | Halaman pengunjung, anggota, dan petugas. |
| [`src/components/`](src/components/) | Komponen katalog, formulir, dan pembaca. |
| [`src/layout/`](src/layout/) | Tata letak, navigasi, dan tema Sakai. |
| [`src/service/digipusApi.ts`](src/service/digipusApi.ts) | Klien API, sesi, dan token CSRF. |

Pengembangan seluruh layanan dengan Docker dijelaskan di [README proyek](../README.md#instalasi).

## Testing

```bash
npm run type-check
npm run build
```

Vite menulis hasil build ke `dist/`.

## Credits

Antarmuka menggunakan [template Sakai oleh PrimeTek](LICENSE.md).
