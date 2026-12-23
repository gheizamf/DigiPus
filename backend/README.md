# Backend DigiPus

Java 21, Spring Boot, PostgreSQL, dan Flyway. Cara tercepat menjalankan aplikasi lengkap adalah [Docker Compose di README utama](../README.md).

## IntelliJ IDEA dan PostgreSQL lokal

Buka `pom.xml` sebagai proyek Maven dan pilih JDK 21. Siapkan database PostgreSQL lokal beserta role yang memiliki izin membuat objek dalam skema database. Dari PowerShell di folder `backend`, sesuaikan URL dan user berikut, lalu isi kata sandi saat diminta.

```powershell
$env:DIGIPUS_DB_URL = 'jdbc:postgresql://127.0.0.1:5432/digipus'
$env:DIGIPUS_DB_USER = 'digipus_app'
$env:DIGIPUS_DB_PASSWORD = [System.Net.NetworkCredential]::new(
    '', (Read-Host 'Kata sandi PostgreSQL' -AsSecureString)
).Password
$env:SPRING_PROFILES_ACTIVE = 'demo'
$env:DIGIPUS_MEMBER_PASSWORD = 'DigiPus-Anggota-Uji-26'
$env:DIGIPUS_STAFF_PASSWORD = 'DigiPus-Petugas-Uji-26'
.\mvnw.cmd spring-boot:run
```

Backend lokal mendengarkan di `127.0.0.1:8080`. Di macOS dan Linux, gunakan Maven Wrapper dengan `sh ./mvnw spring-boot:run` serta sintaks variabel lingkungan untuk shell setempat. Profil demo membuat akun contoh ketika belum ada di database. Nilai demo pada startup tidak mengganti kata sandi akun yang sudah ada.

Untuk menguji pendaftaran dengan SMTP di luar Compose, tetapkan `SPRING_MAIL_HOST`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD`, `DIGIPUS_MAIL_FROM` dan `DIGIPUS_PUBLIC_ORIGIN` sesuai konfigurasi penyedia dan alamat frontend. Pengaturan SMTP bawaan memakai STARTTLS port 587. Mailpit Compose sudah dikonfigurasi di `compose.yaml`.

## API utama

| Akses | API | Kegunaan |
| --- | --- | --- |
| Publik | `GET /api/books`, `GET /api/books/{id}`, `GET /api/books/{id}/cover` | Katalog, metadata, dan cover. |
| Publik | `POST /api/accounts/register`, `POST /api/accounts/verify` | Minta tautan dengan `email`, lalu aktifkan akun dengan `token`, `name`, dan `password`. |
| Sesi | `GET /api/session/csrf`, `POST /api/session/login`, `GET /api/session/me`, `POST /api/session/logout` | Token CSRF dan sesi login. |
| Petugas | `/api/staff/books`, `/api/staff/books/{id}/pdf`, `/api/staff/books/{id}/cover` | Kelola metadata dan unggah aset. |
| Petugas | `GET /api/staff/dashboard`, `GET /api/staff/loans`, `/api/staff/policy` | Statistik, daftar pinjaman, dan kebijakan. |
| Anggota | `/api/member/**`, `/api/books/{id}/reader/**` | Pinjaman, antrean, jadwal, notifikasi, dan akses baca. |

Mutasi memakai cookie sesi beserta token dari `GET /api/session/csrf`. Login menerima form `username` dan `password`. PDF asli tersimpan di lokasi `DIGIPUS_PDF_DIRECTORY`; reader menyajikan gambar halaman setelah mengecek pinjaman aktif. Jangan ubah migrasi Flyway yang sudah diterapkan pada database bersama.

Jalankan `.\mvnw.cmd verify` dari PowerShell untuk verifikasi build Maven.
