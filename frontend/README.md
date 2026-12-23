# Frontend DigiPus

Vue 3, TypeScript, PrimeVue Sakai, dan Vite. Untuk menjalankan semua layanan dari Docker, ikuti [README utama](../README.md).

## Pengembangan dengan Vite

Gunakan Node.js 24 dan npm. Jalankan Spring Boot lokal lebih dulu, lalu jalankan perintah berikut dari folder `frontend`.

```powershell
npm ci
npm run dev
```

Buka [http://localhost:5173](http://localhost:5173). Vite meneruskan `/api/` ke `http://127.0.0.1:8080`. Untuk build Docker, Nginx melayani hasil build dan meneruskan API dalam jaringan Compose.

```powershell
npm run type-check
npm run build
```

Rute navigasi disimpan di `src/router/index.js`. Halaman anggota dan petugas ada di `src/views`. Panggilan Spring Boot menggunakan `src/service/digipusApi.ts`. Tema dan layout Sakai tetap digunakan. Lihat [lisensi template](LICENSE.md).
