# DigiPus Backend

API Spring Boot untuk pendaftaran anggota, pengelolaan koleksi, dan sirkulasi e-book. PostgreSQL menyimpan data aplikasi. Flyway menerapkan migrasi saat startup.

## Requirements

- JDK 21.
- Database PostgreSQL yang dapat diakses dan role aplikasi dengan izin untuk menjalankan migrasi.
- Akses SMTP jika pendaftaran melalui email akan diuji di luar Docker Compose.

## Installation

Buka [`pom.xml`](pom.xml) sebagai proyek Maven di IntelliJ IDEA dan pilih JDK 21. Perintah di bawah dijalankan dari direktori `backend/`. Maven Wrapper menyediakan versi Maven yang digunakan proyek.

## Configuration

Atur koneksi PostgreSQL pada tab PowerShell yang akan menjalankan backend.

```powershell
$env:DIGIPUS_DB_URL = 'jdbc:postgresql://127.0.0.1:5432/digipus'
$env:DIGIPUS_DB_USER = 'digipus_app'
$env:DIGIPUS_DB_PASSWORD = [System.Net.NetworkCredential]::new(
    '', (Read-Host 'Kata sandi PostgreSQL' -AsSecureString)
).Password
```

Untuk menyiapkan akun demo pada database baru, atur variabel berikut di tab yang sama. Profil `demo` membuat akun yang belum tersedia di database.

```powershell
$env:SPRING_PROFILES_ACTIVE = 'demo'
$env:DIGIPUS_MEMBER_PASSWORD = 'DigiPus-Anggota-Uji-26'
$env:DIGIPUS_STAFF_PASSWORD = 'DigiPus-Petugas-Uji-26'
```

Untuk verifikasi melalui SMTP eksternal, tetapkan `SPRING_MAIL_HOST`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD`, dan `DIGIPUS_MAIL_FROM`. Gunakan `DIGIPUS_PUBLIC_ORIGIN` untuk alamat frontend pada tautan verifikasi. [Konfigurasi aplikasi](src/main/resources/application.properties) menggunakan port SMTP 587 dengan STARTTLS secara bawaan.

## Quick start

```powershell
.\mvnw.cmd spring-boot:run
```

Pada macOS atau Linux, ekspor variabel yang sama melalui shell lalu jalankan `sh ./mvnw spring-boot:run`.

Setelah Spring Boot siap, buka [`GET /api/books?size=1`](http://127.0.0.1:8080/api/books?size=1). Respons JSON dengan satu judul dari katalog awal menunjukkan bahwa API dan database sudah terhubung.

## Documentation

| Rute | Fungsi |
| --- | --- |
| `/api/accounts/register`, `/api/accounts/verify` | Permintaan tautan verifikasi dan aktivasi akun. |
| `/api/session/**` | Token CSRF, login, profil, dan logout. |
| `/api/books`, `/api/books/{id}` | Katalog dan detail judul. |
| `/api/staff/**` | Koleksi, aset, kebijakan, dashboard, dan daftar pinjaman. |
| `/api/member/**`, `/api/books/{id}/reader/**` | Aktivitas anggota dan akses baca. |

Klien memperoleh nama header dan token dari `GET /api/session/csrf` untuk permintaan yang mengubah data. Login menerima formulir `username` dan `password`. Permintaan yang memerlukan autentikasi menggunakan cookie sesi.

Migrasi tersimpan di [`src/main/resources/db/migration/`](src/main/resources/db/migration/). Dokumen PDF asli tersimpan pada direktori `DIGIPUS_PDF_DIRECTORY`. API pembaca memeriksa pinjaman aktif sebelum menyajikan gambar halaman.

Untuk menjalankan backend bersama frontend, PostgreSQL, dan Mailpit, ikuti [instalasi dengan Docker Compose](../README.md#installation).

## Testing

```powershell
.\mvnw.cmd verify
```

Untuk menjalankan pengiriman Gmail dari container, ikuti [konfigurasi Gmail
SMTP](../README.md#pengiriman-tautan-verifikasi-lewat-gmail) di README utama.
Endpoint `POST /api/accounts/register` mengirim tautan aktivasi melalui
`JavaMailSender` ke alamat yang diajukan anggota.
