# Frontend DigiPus

Frontend DigiPus menyediakan katalog, area anggota, pembaca e-book, serta dashboard dan pengelolaan koleksi untuk petugas. Antarmuka dibangun dengan Vue 3, TypeScript, Vite, dan PrimeVue Sakai.

## Pengembangan lokal

Gunakan Node.js 24 dengan npm dan jalankan [backend](../backend/README.md) terlebih dahulu. Dari direktori `frontend`, jalankan:

```bash
npm ci
npm run dev
```

Aplikasi tersedia di [http://localhost:5173](http://localhost:5173). Vite meneruskan permintaan `/api/` ke Spring Boot di `http://127.0.0.1:8080`. Pada konfigurasi [Docker Compose](../README.md), Nginx melayani aset hasil build dan meneruskan permintaan API melalui jaringan kontainer.

## Struktur sumber

| Lokasi | Tanggung jawab |
| --- | --- |
| `src/router/index.js` | Rute halaman dan pemeriksaan sesi serta peran. |
| `src/views/` | Halaman pengunjung, anggota, dan petugas. |
| `src/components/` | Komponen antarmuka yang digunakan kembali. |
| `src/layout/` | Layout, navigasi, dan konfigurasi tema Sakai. |
| `src/service/digipusApi.ts` | Permintaan API, cookie sesi, dan token CSRF. |

## Pemeriksaan build

```bash
npm run type-check
npm run build
```

Vite menulis hasil build ke `dist/`. Atribusi dan ketentuan penggunaan template tercantum dalam [lisensi Sakai](LICENSE.md).
