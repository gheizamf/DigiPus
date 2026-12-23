# DigiPus

DigiPus adalah aplikasi perpustakaan digital untuk mengelola koleksi dan peminjaman e-book. Anggota dapat meminjam, mengantre, dan membaca melalui browser. Petugas mengelola koleksi serta memantau sirkulasi dari dashboard.

## Prasyarat

- Git.
- Docker dengan plugin Compose. Gunakan Linux containers jika menjalankan Docker Desktop di Windows.

## Instalasi

1. Clone repositori dan siapkan file konfigurasi dari PowerShell atau terminal IntelliJ.

   ```powershell
   git clone https://github.com/gheizamf/DigiPus.git
   cd DigiPus
   Copy-Item .env.example .env
   ```

   Di macOS atau Linux, gunakan `cp .env.example .env` untuk langkah penyalinan.

2. Buka `.env`, isi alamat Gmail pengirim dan App Password sesuai bagian [Konfigurasi](#konfigurasi), lalu simpan.
3. Jalankan aplikasi dari folder yang berisi `compose.yaml`.

   ```powershell
   docker compose up -d --build --wait
   docker compose ps
   ```

Compose menjalankan Vue, Spring Boot, dan PostgreSQL. Flyway menerapkan migrasi dan mengisi katalog awal. Buka [localhost:5173](http://localhost:5173) setelah layanan siap.

## Konfigurasi

DigiPus mengirim tautan aktivasi langsung ke alamat yang dimasukkan anggota saat mendaftar. Untuk mengaktifkan pengiriman, buat [App Password Google](https://support.google.com/accounts/answer/185833) pada akun pengirim dengan Verifikasi 2 Langkah aktif. Simpan kredensial di `.env` lokal yang diabaikan Git. Akun Gmail ini berfungsi sebagai pengirim. Anggota bisa mendaftar dengan Gmail, Outlook, atau alamat lain yang dapat mereka akses.

| Variabel | Fungsi |
| --- | --- |
| `DIGIPUS_GMAIL_USER` | Alamat Gmail pengirim. Wajib. |
| `DIGIPUS_GMAIL_APP_PASSWORD` | App Password Google 16 karakter tanpa spasi pemisah. Wajib. |
| `DIGIPUS_FRONTEND_PORT` | Port frontend di host. Bawaan `5173`. |
| `DIGIPUS_EMAIL_LINK_ORIGIN` | URL frontend pada tautan aktivasi. Bawaan `http://localhost:5173`, mengikuti port frontend. Isi URL HTTPS yang dapat diakses penerima jika tautan dibuka dari perangkat lain. |

Jika memperbarui instalasi lama, hapus baris `COMPOSE_FILE` dari `.env`, pertahankan nama proyek Compose yang digunakan sebelumnya, lalu jalankan `docker compose up -d --build --remove-orphans`. Perintah ini mempertahankan volume PostgreSQL dan PDF.

## Alur penggunaan

1. Buka [DigiPus](http://localhost:5173), pilih **Daftar**, lalu masukkan alamat email yang dapat kamu akses.
2. Di kotak surat alamat tersebut, buka **Verifikasi email DigiPus** dan klik tautannya dalam 30 menit. Isi nama lengkap, kata sandi, serta konfirmasi kata sandi, lalu klik **Aktifkan akun** dan masuk.
3. Pilih judul yang tersedia dari Katalog. Setelah peminjaman berhasil, lihat jatuh tempo di **Rak Saya**. Jika judul memiliki PDF, buka **Baca Buku** dari pinjaman aktif.

Compose memuat profil `demo` dengan akun awal berikut untuk penggunaan lokal. Nilai di tabel berlaku pada database baru dengan pengaturan bawaan.

| Peran | Alamat email | Kata sandi |
| --- | --- | --- |
| Petugas | `petugas@kampus.example` | `DigiPus-Petugas` |
| Anggota | `anggota@kampus.example` | `DigiPus-Anggota` |

## Fitur

- **Anggota** dapat menyimpan judul, masuk antrean saat eksemplar habis, menerima pengingat, dan mencatat jadwal serta progres membaca.
- **Petugas** dapat mengunggah cover dan PDF, mengatur jumlah eksemplar serta kebijakan pinjaman, dan melihat tren peminjaman serta antrean.
- **Pembaca e-book** menyajikan gambar per halaman setelah backend memeriksa pinjaman aktif. Pembayaran perpanjangan disimulasikan pada profil demo.

## Panduan pengembangan

| Modul | Teknologi | Panduan |
| --- | --- | --- |
| Frontend | Vue 3, TypeScript, PrimeVue Sakai, Vite | [Menjalankan Vite dan build frontend](frontend/README.md) |
| Backend | Java 21, Spring Boot, PostgreSQL, Flyway | [Konfigurasi IntelliJ, SMTP, dan API](backend/README.md) |

Gunakan `docker compose ps` untuk memeriksa status layanan dan `docker compose logs --tail 100 backend` untuk membaca log startup. `docker compose down` menghentikan layanan dan mempertahankan volume PostgreSQL dan PDF.

## Pemecahan masalah

| Gejala | Pemeriksaan |
| --- | --- |
| `docker` tidak dikenali | Buka Docker Desktop, lalu buka ulang IntelliJ. Jalankan `docker version` untuk memeriksa Client dan Server. |
| Compose meminta variabel Gmail | Pastikan nilainya disimpan di `.env` yang berada di direktori yang sama dengan `compose.yaml`. |
| Gmail menolak autentikasi SMTP | Pastikan App Password 16 karakter berasal dari akun pengirim yang sama. Setelah mengubah `.env`, jalankan `docker compose up -d --wait backend` agar container memuat nilai baru. |
| Email verifikasi belum muncul | Cek kotak masuk dan Spam. Jika baru meminta tautan, tunggu satu menit sebelum mengirim ulang. Periksa status backend dengan `docker compose ps`. |
| Tautan membuka `localhost` di perangkat penerima | Gunakan URL HTTPS frontend yang bisa diakses penerima sebagai `DIGIPUS_EMAIL_LINK_ORIGIN`. Mengubah variabel ini hanya mengubah alamat pada email. |

## Kredit

Antarmuka menggunakan [Sakai oleh PrimeTek](frontend/LICENSE.md).
