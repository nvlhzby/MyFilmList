<p align="center">
  <img src="assets/logo_readme.png" alt="MyFilmList Logo" width="130" />
</p>

<h1 align="center">MyFilmList</h1>

<p align="center">
  A personal film catalog and tracking Android app built with <b>Kotlin</b> and <b>Firebase</b>.
  Log films you have watched, rate them, manage your watchlist, keep a viewing diary, and explore other users' activity.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white" alt="Android" />
  <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Backend-Firebase-FFCA28?logo=firebase&logoColor=black" alt="Firebase" />
  <img src="https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-blue" alt="Min SDK 24" />
</p>

---

## Features

### User Mode
- **Account Authentication**: Sign up and log in with Firebase Authentication and local session persistence.
- **Browse & Filter Films**: 3-column poster grid, real-time title search, filters by **release year** and **genre**, plus an option to hide watched films.
- **Add Films**: Users can add new film entries (title, year, director, actors, genre, synopsis, poster & backdrop URLs).
- **Film Details & Personal Interactions**:
  - Mark films as **Watched**, **Liked**, or add them to your **Watchlist**.
  - Submit half-star **Ratings** (0.5 to 5.0 stars).
  - Record viewing dates with **Log to Diary**.
- **Social Proof & User Profiles**: See who else has watched, liked, or watchlisted a film, and visit their profiles.
- **Profile & Statistics**:
  - Edit profile details (avatar via URL, username, location, Instagram, bio, and top 4 favorite films).
  - Interactive rating distribution chart (*touch scrubbing* to inspect film counts per star rating).
  - Dedicated **My Films**, **Watchlist**, and monthly-grouped **Diary** views.

### Admin Mode
- **Dedicated Admin Dashboard**: Separate bottom navigation for managing films, adding new films, and managing users.
- **Catalog Management**: Add, edit film metadata, and delete films (automatically cleans up related user interactions).
- **User Management**: Inspect user profiles and activity, send **Password Reset** emails via Firebase Auth, and ban user accounts.

---

## Tech Stack

- **Language**: Kotlin (Java 11)
- **UI & Navigation**: XML Layouts, Material Components, ConstraintLayout, ViewPager2, RecyclerView, SwipeRefreshLayout
- **Backend & Database**: Firebase Authentication & Cloud Firestore
- **Image Loading**: Glide (`4.16.0`)
- **Build System**: Gradle Kotlin DSL (Min SDK 24, Target & Compile SDK 36)

---

## Download & Setup

### 1. Download the App (APK)
When available, download the latest `.apk` directly from the **[Releases](https://github.com/nvlhzby/MyFilmList/releases)** page and install it on your Android device (Android 7.0 / API 24 or higher).

### 2. Build from Source (Android Studio)
1. Clone this repository:
   ```bash
   git clone https://github.com/nvlhzby/MyFilmList.git
   ```
2. Open the project in **Android Studio**.
3. Create a project in the [Firebase Console](https://console.firebase.google.com/), enable **Firebase Authentication (Email/Password)** and **Cloud Firestore**, and register an Android app with package name `com.example.myfilmlist`.
4. Download `google-services.json` from the Firebase Console and place it at:
   ```text
   app/google-services.json
   ```
5. Run **Gradle Sync**, then click **Run** to launch the app on an emulator or physical Android device.

---

## Project Structure

```text
app/src/main/java/com/example/myfilmlist/
├── LoginActivity.kt               # User & Admin login screen
├── RegisterActivity.kt            # New account registration
├── MainActivity.kt                # Main user navigation (Films, Watchlist, Profile)
├── FilmsFragment.kt               # Film catalog, search, filters, & add-film form
├── FilmDetailActivity.kt          # Film details, ratings, watchlist, diary, & social proof
├── WatchlistFragment.kt           # My Films & Watchlist tabs
├── ProfileFragment.kt             # User profile, top 4 favorites, rating chart, & diary
├── OtherUserProfileActivity.kt    # Other users' profiles & Admin moderation options
├── UserFilmsActivity.kt           # Watched films / watchlist grid for a specific user
├── AdminMainActivity.kt           # Main Admin dashboard navigation
├── AdminFilmsFragment.kt          # Admin film catalog
├── AdminAddFilmFragment.kt        # Admin add-film form
├── AdminUserManagementFragment.kt # Admin user list & management
└── Film.kt                        # Film data model
```

---

<p align="center">
  Created by <a href="https://github.com/nvlhzby">Hazby Nouval</a>
</p>
