# DigiPus Backend

API Spring Boot untuk pendaftaran anggota, pengelolaan koleksi, dan sirkulasi e-book. PostgreSQL menyimpan data aplikasi. Flyway menerapkan migrasi saat startup.

## Requirements

- JDK 21.
- Database PostgreSQL yang dapat diakses dan role aplikasi dengan izin untuk menjalankan migrasi.
- Akun Gmail pengirim dan App Password untuk mengirim tautan verifikasi anggota.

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
$env:DIGIPUS_MEMBER_PASSWORD = 'DigiPus-Anggota'
$env:DIGIPUS_STAFF_PASSWORD = 'DigiPus-Petugas'
```

### Pengiriman tautan verifikasi

Saat menjalankan backend langsung dari IntelliJ atau Maven Wrapper, isi variabel berikut di terminal yang sama. Docker Compose menggunakan [konfigurasi pada README utama](../README.md#konfigurasi).

```powershell
$env:SPRING_MAIL_HOST = 'smtp.gmail.com'
$env:SPRING_MAIL_USERNAME = Read-Host 'Alamat Gmail pengirim'
$env:DIGIPUS_MAIL_FROM = $env:SPRING_MAIL_USERNAME
$env:SPRING_MAIL_PASSWORD = [System.Net.NetworkCredential]::new(
    '', (Read-Host 'App Password Google' -AsSecureString)
).Password
$env:DIGIPUS_PUBLIC_ORIGIN = 'http://localhost:5173'
```

[Konfigurasi aplikasi](src/main/resources/application.properties) memakai port 587 dengan STARTTLS. Gunakan alamat frontend yang bisa diakses penerima untuk pengujian di perangkat lain.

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

Untuk menjalankan backend bersama frontend dan PostgreSQL, ikuti [instalasi dengan Docker Compose](../README.md#instalasi).

## Testing

```powershell
.\mvnw.cmd verify
```

Untuk menjalankan pengiriman Gmail dari container, ikuti [konfigurasi Gmail
SMTP](../README.md#konfigurasi) di README utama.
Endpoint `POST /api/accounts/register` mengirim tautan aktivasi melalui
`JavaMailSender` ke alamat yang diajukan anggota.
