# DigiPus

DigiPus adalah aplikasi perpustakaan digital untuk mengelola koleksi dan peminjaman e-book. Anggota dapat meminjam, mengantre, dan membaca melalui browser. Petugas mengelola koleksi serta memantau sirkulasi dari dashboard.

## Requirements

- Git.
- Docker dengan plugin Compose. Gunakan Linux containers jika menjalankan Docker Desktop di Windows.

## Installation

1. Clone repositori dan buka folder DigiPus di terminal.
2. Salin [`.env.example`](.env.example) ke `.env`.
3. Isi alamat Gmail pengirim dan App Password sesuai bagian [Configuration](#configuration).
4. Jalankan `docker compose up --build`.

Compose menjalankan Vue, Spring Boot, dan PostgreSQL. Flyway menerapkan migrasi dan mengisi katalog awal. Buka [localhost:5173](http://localhost:5173) setelah layanan siap.

## Configuration

DigiPus mengirim tautan aktivasi langsung ke alamat yang dimasukkan anggota saat mendaftar. Untuk mengaktifkan pengiriman, buat [App Password Google](https://support.google.com/accounts/answer/185833) pada akun pengirim dengan Verifikasi 2 Langkah aktif. Simpan kredensial di `.env` lokal yang diabaikan Git.

| Variabel | Fungsi |
| --- | --- |
| `DIGIPUS_GMAIL_USER` | Alamat Gmail pengirim. Wajib. |
| `DIGIPUS_GMAIL_APP_PASSWORD` | App Password Google 16 karakter tanpa spasi pemisah. Wajib. |
| `DIGIPUS_FRONTEND_PORT` | Port frontend di host. Bawaan `5173`. |
| `DIGIPUS_EMAIL_LINK_ORIGIN` | URL frontend pada tautan aktivasi. Bawaan `http://localhost:5173`, mengikuti port frontend. Isi URL HTTPS yang dapat diakses penerima jika tautan dibuka dari perangkat lain. |

Jika memperbarui instalasi lama, hapus baris `COMPOSE_FILE` dari `.env`, pertahankan nama proyek Compose yang digunakan sebelumnya, lalu jalankan `docker compose up -d --build --remove-orphans`. Perintah ini mempertahankan volume PostgreSQL dan PDF.

## Quick start

1. Buka [DigiPus](http://localhost:5173), pilih **Daftar**, lalu masukkan alamat email yang dapat kamu akses.
2. Di kotak surat alamat tersebut, buka **Verifikasi email DigiPus** dan klik tautannya dalam 30 menit untuk menyelesaikan aktivasi.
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

Gunakan `docker compose ps` untuk memeriksa status layanan dan `docker compose logs --tail 100 backend` untuk membaca log startup. `docker compose down` menghentikan layanan dan mempertahankan volume PostgreSQL dan PDF.

## Credits

Antarmuka menggunakan [Sakai oleh PrimeTek](frontend/LICENSE.md).
