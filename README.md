# DigiPus

DigiPus adalah aplikasi perpustakaan digital berbasis web. Anggota dapat menelusuri katalog, meminjam e-book, bergabung dalam antrean, dan membaca selama pinjaman aktif. Petugas dapat mengelola koleksi, mengunggah cover dan PDF, menetapkan kebijakan peminjaman, serta memantau aktivitas perpustakaan.

## Menjalankan aplikasi

Gunakan Git dan Docker Desktop dalam mode Linux containers, atau Docker Engine dengan plugin Compose.

```bash
git clone https://github.com/gheizamf/DigiPus.git
cd DigiPus
docker compose up --build
```

| Layanan | Alamat lokal |
| --- | --- |
| DigiPus | [http://localhost:5173](http://localhost:5173) |
| Mailpit | [http://localhost:8025](http://localhost:8025) |

Flyway menyiapkan skema dan data awal pada startup pertama. Konfigurasi bawaan cukup untuk menjalankan demo lokal tanpa membuat file `.env`. Mailpit menerima pesan verifikasi di inbox lokal.

## Akun demo

| Peran | Email | Kata sandi |
| --- | --- | --- |
| Petugas | `petugas@kampus.example` | `DigiPus-Petugas-Uji-26` |
| Anggota | `anggota@kampus.example` | `DigiPus-Anggota-Uji-26` |

Untuk menguji pendaftaran, gunakan alamat baru seperti `anggota.baru@example.test`. Buka pesan verifikasi di Mailpit, ikuti tautannya untuk mengaktifkan akun, lalu masuk ke DigiPus. Gunakan dua profil browser untuk menguji sesi petugas dan anggota secara bersamaan. Pembayaran perpanjangan pinjaman pada profil demo bersifat simulasi.

## Konfigurasi lokal

Salin `.env.example` ke `.env` untuk mengubah port atau kredensial demo. Jika port `5173` sedang digunakan, atur `DIGIPUS_FRONTEND_PORT=5174`. Tautan verifikasi akan mengikuti port frontend tersebut. Kata sandi PostgreSQL pada volume yang sudah diinisialisasi harus diubah di PostgreSQL agar sesuai dengan konfigurasi baru.

```bash
docker compose ps
docker compose logs -f backend
docker compose down
```

Perintah `docker compose down` mempertahankan data PostgreSQL, PDF privat, dan inbox Mailpit di volume Docker. Opsi `-v` menghapus volume beserta isinya. Konfigurasi dan kredensial bawaan ditujukan untuk pengujian lokal.

## Struktur proyek

| Lokasi | Isi |
| --- | --- |
| [`frontend/`](frontend/) | Vue 3, TypeScript, PrimeVue Sakai, dan konfigurasi Nginx. |
| [`backend/`](backend/) | Java 21, Spring Boot, Maven Wrapper, dan migrasi Flyway untuk PostgreSQL. |
| [`compose.yaml`](compose.yaml) | Orkestrasi frontend, backend, PostgreSQL, dan Mailpit. |

Dokumentasi pengembangan tersedia di [panduan frontend](frontend/README.md) dan [panduan backend](backend/README.md). Lihat [lisensi template Sakai](frontend/LICENSE.md) untuk atribusi dan ketentuan lisensinya.
