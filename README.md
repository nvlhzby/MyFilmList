<p align="center">
  <img src="app/src/main/res/drawable/logo_myfilmlist.png" alt="MyFilmList Logo" width="120" />
</p>

<h1 align="center">MyFilmList</h1>

<p align="center">
  Aplikasi Android katalog dan pelacak film pribadi berbasis <b>Kotlin</b> dan <b>Firebase</b>.
  Catat film yang sudah ditonton, beri rating, kelola watchlist, simpan diary tontonan, dan lihat aktivitas pengguna lain.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white" alt="Android" />
  <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Backend-Firebase-FFCA28?logo=firebase&logoColor=black" alt="Firebase" />
  <img src="https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-blue" alt="Min SDK 24" />
</p>

---

## Fitur Utama

### Mode Pengguna (User)
- **Autentikasi Akun**: Registrasi dan login menggunakan Firebase Authentication dengan penyimpanan sesi lokal.
- **Jelajah & Filter Film**: Tampilan katalog film 3 kolom, pencarian judul secara real-time, filter berdasarkan **tahun rilis**, **genre**, serta opsi menyembunyikan film yang sudah ditonton.
- **Tambah Film Mandiri**: Pengguna dapat menambahkan entri film baru (judul, tahun, sutradara, aktor, genre, sinopsis, URL poster & backdrop).
- **Detail Film & Interaksi Personal**:
  - Tandai sebagai **Watched**, **Like**, atau masukkan ke **Watchlist**.
  - Berikan **Rating** (0.5 hingga 5.0 bintang).
  - Catat tanggal tontonan ke **Diary** (*Log to Diary*).
- **Social Proof & Profil Pengguna Lain**: Lihat daftar pengguna yang sudah menonton, menyukai, atau menyimpan film ke watchlist, lalu kunjungi profil mereka.
- **Profil & Statistik**:
  - Edit profil (foto avatar via URL, username, lokasi, Instagram, bio, dan 4 film favorit).
  - Grafik distribusi rating interaktif (*touch scrubbing* untuk melihat jumlah film per nilai bintang).
  - Daftar **My Films**, **Watchlist**, dan **Diary** yang dikelompokkan per bulan & tahun.

### Mode Admin
- **Dashboard Admin Terpisah**: Navigasi khusus untuk manajemen film, penambahan film, dan manajemen pengguna.
- **Kelola Katalog Film**: Tambah, edit detail film, dan hapus film (otomatis membersihkan interaksi terkait).
- **Manajemen Pengguna**: Pantau profil & aktivitas pengguna, kirim tautan **Reset Password** via Firebase Auth, dan nonaktifkan (*ban*) akun pengguna.

---

## Teknologi yang Digunakan

- **Bahasa**: Kotlin (Java 11)
- **UI & Navigasi**: XML Layouts, Material Components, ConstraintLayout, ViewPager2, RecyclerView, SwipeRefreshLayout
- **Backend & Database**: Firebase Authentication & Cloud Firestore
- **Image Loading**: Glide (`4.16.0`)
- **Build System**: Gradle Kotlin DSL (Min SDK 24, Target & Compile SDK 36)

---

## Cara Mengunduh & Menjalankan

### 1. Unduh Aplikasi (APK)
Jika tersedia, unduh file `.apk` terbaru langsung melalui halaman **[Releases](https://github.com/nvlhzby/MyFilmList/releases)** pada repository ini, lalu instal di perangkat Android Anda (minimal Android 7.0 / API 24).

### 2. Menjalankan dari Source Code (Android Studio)
1. Clone repository ini:
   ```bash
   git clone https://github.com/nvlhzby/MyFilmList.git
   ```
2. Buka folder proyek di **Android Studio**.
3. Buat proyek di [Firebase Console](https://console.firebase.google.com/), aktifkan **Firebase Authentication (Email/Password)** dan **Cloud Firestore**, lalu daftarkan aplikasi Android dengan package name `com.example.myfilmlist`.
4. Unduh file `google-services.json` dari Firebase Console dan letakkan di dalam folder:
   ```text
   app/google-services.json
   ```
5. Lakukan **Gradle Sync**, lalu klik **Run** untuk menjalankan aplikasi di emulator atau perangkat Android.

---

## Struktur Proyek

```text
app/src/main/java/com/example/myfilmlist/
├── LoginActivity.kt               # Halaman login User & Admin
├── RegisterActivity.kt            # Halaman pendaftaran akun baru
├── MainActivity.kt                # Navigasi utama User (Films, Watchlist, Profile)
├── FilmsFragment.kt               # Katalog film, pencarian, filter, & form tambah film
├── FilmDetailActivity.kt          # Detail film, rating, watchlist, diary, & social proof
├── WatchlistFragment.kt           # Daftar My Films & Watchlist
├── ProfileFragment.kt             # Profil user, 4 film favorit, grafik rating, & diary
├── OtherUserProfileActivity.kt    # Tampilan profil pengguna lain & opsi Admin
├── UserFilmsActivity.kt           # Daftar film/watchlist milik user tertentu
├── AdminMainActivity.kt           # Navigasi utama Dashboard Admin
├── AdminFilmsFragment.kt          # Katalog film khusus Admin
├── AdminAddFilmFragment.kt        # Form tambah film khusus Admin
├── AdminUserManagementFragment.kt # Daftar & manajemen pengguna untuk Admin
└── Film.kt                        # Model data Film
```

---

<p align="center">
  Dibuat oleh <a href="https://github.com/nvlhzby">Hazby Nouval</a>
</p>
