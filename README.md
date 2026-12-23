# DigiPus

DigiPus adalah aplikasi perpustakaan digital untuk mengelola koleksi dan peminjaman e-book. Anggota dapat meminjam, mengantre, dan membaca melalui browser. Petugas mengelola koleksi serta memantau sirkulasi dari dashboard.

## Requirements

- Git.
- Docker dengan plugin Compose. Gunakan Linux containers jika menjalankan Docker Desktop di Windows.

## Installation

```bash
git clone https://github.com/gheizamf/DigiPus.git
cd DigiPus
docker compose up --build
```

Compose menjalankan frontend, Spring Boot, PostgreSQL, dan Mailpit. Flyway menerapkan migrasi dan mengisi katalog awal. Aplikasi tersedia di [localhost:5173](http://localhost:5173) setelah layanan selesai dimulai.

## Configuration

Konfigurasi bawaan dapat dijalankan tanpa file `.env`. Salin [`.env.example`](.env.example) ke `.env` jika perlu menyesuaikan port aplikasi atau Mailpit. Tautan verifikasi mengikuti port aplikasi yang dikonfigurasi.

| Variabel | Bawaan | Fungsi |
| --- | --- | --- |
| `DIGIPUS_FRONTEND_PORT` | `5173` | Port aplikasi di host. |
| `DIGIPUS_MAILPIT_PORT` | `8025` | Port inbox email pengujian. |

## Quick start

1. Buka [DigiPus](http://localhost:5173), pilih **Daftar**, lalu masukkan alamat uji baru, misalnya `anggota.baru@example.test`.
2. Buka tautan dari pesan verifikasi di [Mailpit](http://localhost:8025), lengkapi aktivasi, lalu masuk.
3. Pilih judul yang tersedia dari Katalog. Setelah peminjaman berhasil, lihat jatuh tempo di **Rak Saya**. Jika judul memiliki PDF, buka **Baca Buku** dari pinjaman aktif.

Akun berikut tersedia untuk demo lokal:

| Peran | Alamat email | Kata sandi |
| --- | --- | --- |
| Petugas | `petugas@kampus.example` | `DigiPus-Petugas` |
| Anggota | `anggota@kampus.example` | `DigiPus-Anggota` |

## What it does

- **Anggota** dapat menyimpan judul, masuk antrean saat eksemplar habis, menerima pengingat, dan mencatat jadwal serta progres membaca.
- **Petugas** dapat mengunggah cover dan PDF, mengatur jumlah eksemplar serta kebijakan pinjaman, dan melihat tren peminjaman serta antrean.
- **Pembaca e-book** menyajikan gambar per halaman setelah backend memeriksa pinjaman aktif. Pembayaran perpanjangan disimulasikan pada profil demo.

## Documentation

| Modul | Teknologi | Panduan |
| --- | --- | --- |
| Frontend | Vue 3, TypeScript, PrimeVue Sakai, Vite | [Menjalankan Vite dan build frontend](frontend/README.md) |
| Backend | Java 21, Spring Boot, PostgreSQL, Flyway | [Konfigurasi IntelliJ, SMTP, dan API](backend/README.md) |

Gunakan `docker compose ps` untuk memeriksa status layanan dan `docker compose logs --tail 100 backend` untuk membaca log startup. `docker compose down` menghentikan layanan dan mempertahankan volume PostgreSQL, PDF, serta inbox Mailpit.

## Credits

Antarmuka menggunakan [Sakai oleh PrimeTek](frontend/LICENSE.md).

## Pengiriman tautan verifikasi lewat Gmail

Konfigurasi Compose standar mengirim email ke Mailpit untuk pengujian. Aktifkan
konfigurasi Gmail untuk mengirim tautan verifikasi ke alamat Gmail, Outlook,
atau domain lain yang dimasukkan anggota saat mendaftar.

1. Salin `.env.example` ke `.env` jika belum ada. Isi `DIGIPUS_GMAIL_USER`
   dengan alamat Gmail pengirim dan `DIGIPUS_GMAIL_APP_PASSWORD` dengan
   [App Password Google](https://support.google.com/accounts/answer/185833).
   Simpan kredensial di `.env` lokal, yang diabaikan Git.
2. Jika penerima membuka tautan dari perangkat lain, isi
   `DIGIPUS_EMAIL_LINK_ORIGIN` dengan URL HTTPS frontend yang bisa diakses
   penerima. Untuk membuka tautan di komputer host, gunakan pengaturan localhost.
3. Jalankan Compose dengan kedua file. Jika sebelumnya memakai `-p`, gunakan
   nama proyek yang sama agar Compose memakai volume yang sama.

```powershell
docker compose -f compose.yaml -f compose.gmail.yaml up -d --build
```

Daftar memakai alamat email yang belum aktif, lalu buka email **Verifikasi email
DigiPus** dari kotak masuk penerima. Klik tautan dan selesaikan aktivasi dalam
30 menit. Jika pesan belum muncul, periksa Spam dan log backend tanpa membagikan
App Password atau token verifikasi.
