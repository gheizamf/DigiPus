# Backend DigiPus

Backend Spring Boot menangani autentikasi, katalog, peminjaman, antrean, notifikasi, dan penyimpanan PDF privat. Aplikasi menggunakan Java 21, PostgreSQL, dan migrasi Flyway. Untuk menjalankan seluruh layanan dalam kontainer, lihat [README utama](../README.md).

## Pengembangan lokal di IntelliJ IDEA

1. Buka `backend/pom.xml` sebagai proyek Maven dan gunakan JDK 21.
2. Siapkan database PostgreSQL dan role aplikasi yang memiliki izin untuk membuat objek pada skema database. Flyway menjalankan migrasi saat startup.
3. Dari PowerShell di folder `backend`, sesuaikan URL dan nama pengguna berikut, lalu jalankan aplikasi. Kata sandi database diminta saat perintah dijalankan.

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

API lokal tersedia di `http://127.0.0.1:8080`. Pada macOS dan Linux, gunakan variabel lingkungan yang sama dengan sintaks shell setempat, lalu jalankan `sh ./mvnw spring-boot:run`.

Profil `demo` menyiapkan akun contoh apabila akun tersebut belum tersedia. Kata sandi akun yang sudah tersimpan di PostgreSQL tetap berlaku.

## Verifikasi email

Docker Compose menggunakan Mailpit. Untuk SMTP di luar Compose, atur `SPRING_MAIL_HOST`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD`, dan `DIGIPUS_MAIL_FROM`. Tetapkan `DIGIPUS_PUBLIC_ORIGIN` ke alamat frontend yang dapat diakses penerima tautan. Konfigurasi SMTP bawaan memakai STARTTLS pada port 587.

## API utama

| Akses | Endpoint | Fungsi |
| --- | --- | --- |
| Publik | `GET /api/books`, `GET /api/books/{id}`, `GET /api/books/{id}/cover` | Katalog, detail, dan cover buku. |
| Publik | `POST /api/accounts/register`, `POST /api/accounts/verify` | Minta tautan dengan `email`, lalu aktifkan akun dengan `token`, `name`, dan `password`. |
| Sesi | `GET /api/session/csrf`, `POST /api/session/login`, `GET /api/session/me`, `POST /api/session/logout` | Ambil token CSRF, masuk, lihat profil, dan keluar. |
| Petugas | `/api/staff/books`, `POST /api/staff/books/{id}/pdf`, `PUT /api/staff/books/{id}/cover` | Kelola koleksi dan unggah aset. |
| Petugas | `GET /api/staff/dashboard`, `GET /api/staff/loans`, `/api/staff/policy` | Statistik, daftar pinjaman, dan kebijakan. |
| Anggota | `/api/member/**`, `/api/books/{id}/reader/**` | Aktivitas anggota dan akses pembaca. |

Login menerima data formulir `username` dan `password`. Klien mengambil token dari `GET /api/session/csrf` dan mengirimkannya melalui header yang dikembalikan ketika menjalankan operasi mutasi. Operasi yang memerlukan pengguna aktif juga mengandalkan cookie sesi.

## Penyimpanan dan migrasi

File PDF asli tersimpan di direktori yang ditentukan oleh `DIGIPUS_PDF_DIRECTORY`. Backend memeriksa pinjaman aktif sebelum menyajikan gambar halaman. Perubahan skema baru ditambahkan melalui migrasi Flyway dengan versi berikutnya.

## Verifikasi build

```powershell
.\mvnw.cmd verify
```
