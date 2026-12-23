# DigiPus

DigiPus adalah aplikasi perpustakaan digital. Anggota dapat mendaftar, meminjam e-book, mengantre, dan membaca dari browser. Petugas mengelola katalog, cover, PDF, serta melihat aktivitas peminjaman dan antrean.

**Stack:** Vue 3, TypeScript, PrimeVue Sakai, Java 21, Spring Boot, PostgreSQL, dan Flyway. Docker Compose memakai Nginx untuk melayani frontend dan Mailpit untuk menerima email verifikasi selama pengujian lokal.

## Mulai setelah clone

Siapkan Git dan Docker Desktop dalam mode Linux containers, atau Docker Engine dengan plugin Compose. Salin URL HTTPS dari menu **Code** pada halaman repository GitHub.

```powershell
git clone https://github.com/NAMA-AKUN/DigiPus.git
cd DigiPus
docker compose up --build
```

Ganti URL contoh dengan URL repository. Jalankan perintah dari folder yang memuat `compose.yaml`. Pada build pertama Docker mengunduh image dan dependensi. Flyway membuat skema dan data awal di PostgreSQL. File `.env` dan App Password Gmail bersifat opsional untuk mencoba stack ini.

| Layanan | Alamat |
| --- | --- |
| DigiPus | [http://localhost:5173](http://localhost:5173) |
| Mailpit | [http://localhost:8025](http://localhost:8025) |

Spring Boot, PostgreSQL, dan SMTP berkomunikasi lewat jaringan internal Compose. Nginx meneruskan `/api/` ke backend pada origin yang sama.

### Akun demo

| Role | Email | Kata sandi |
| --- | --- | --- |
| Petugas | `petugas@kampus.example` | `DigiPus-Petugas-Uji-26` |
| Anggota | `anggota@kampus.example` | `DigiPus-Anggota-Uji-26` |

Akun dan konfigurasi bawaan ditujukan untuk demo lokal. Buat akun lain dari halaman **Daftar** dengan alamat seperti `anggota.baru@example.test`. Buka email **Verifikasi email DigiPus** di Mailpit, klik tautannya, isi nama dan kata sandi, lalu masuk. Mailpit menangkap email di inbox lokal, termasuk ketika formulir memakai alamat Gmail atau Outlook.

Untuk menguji dua role bersamaan, gunakan dua profil browser. Sebagai **petugas**, unggah cover dan PDF lewat **Tambah e-book** atau **Ubah**. Sebagai **anggota**, buka judulnya di Katalog, pinjam, lalu buka **Baca Buku** dari **Rak Saya**. Muat ulang Dashboard Petugas untuk melihat transaksi. Perpanjangan pinjaman pada profil demo memakai pembayaran simulasi.

### Restart, log, dan konfigurasi

```powershell
docker compose ps
docker compose logs --tail 100 backend
docker compose down
```

Jalankan kembali `docker compose up --build` setelah perubahan kode. Database, PDF, dan inbox Mailpit bertahan dalam volume Docker ketika stack dihentikan dengan `docker compose down`. Opsi `down -v` menghapus volume tersebut beserta datanya. Database dan file PDF dari instalasi IntelliJ berada di luar volume Compose.

Salin `.env.example` ke `.env` jika ingin mengganti port atau nilai demo. Jika Vite lokal memakai port 5173, hentikan Vite atau atur `DIGIPUS_FRONTEND_PORT=5174`. URL verifikasi mengikuti port itu. Apabila PostgreSQL Docker sudah pernah dibuat, perubahan kata sandi di `.env` tidak otomatis mengubah kata sandi di database yang tersimpan.

## Struktur proyek

```text
DigiPus/
├── backend/       # Spring Boot, Maven Wrapper, dan migrasi Flyway
├── frontend/      # Vue, PrimeVue Sakai, Vite, dan konfigurasi Nginx
├── compose.yaml   # PostgreSQL, Mailpit, backend, dan frontend
├── .env.example  # Nilai demo pengembangan yang opsional
└── README.md
```

Untuk pengembangan langsung tanpa kontainer, lihat [panduan backend dan IntelliJ](backend/README.md) serta [panduan frontend](frontend/README.md). Informasi lisensi template tetap disertakan di [frontend/LICENSE.md](frontend/LICENSE.md).

## Publikasi pertama

Buat repository GitHub kosong, lalu jalankan dari folder yang berisi README ini. Ganti URL contoh dengan URL repository GitHub yang baru dibuat.

```powershell
git init -b main
git add .
git status --short
git commit -m "Initial DigiPus release"
git remote add origin https://github.com/NAMA-AKUN/DigiPus.git
git push -u origin main
```

Sebelum commit, periksa daftar staging. Folder IDE, dependensi, hasil build, log, cadangan, PDF privat, serta `.env` lokal diabaikan. File `.env.example` hanya berisi nilai contoh. Pastikan kredensial asli dan App Password Gmail berada di luar sumber proyek. Gunakan konfigurasi keamanan dan kredensial tersendiri jika DigiPus akan dibuka untuk pengguna di luar komputer pengembangan.
