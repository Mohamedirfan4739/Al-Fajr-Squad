# FAJR CHAMPIONS – Native Android App

**FAJR CHAMPIONS** is a production-ready **native Android (Kotlin + Jetpack Compose + Material 3 + MVVM)** application for a **single mosque**, tracking **FAJR PRAYER ONLY**.

## Key Rules Implemented
- **Android-only, Single-Mosque, Fajr-Only**: No Dhuhr, Asr, Maghrib, Isha, or other prayers.
- **Two Roles Only**:
  - `OWNER` (single authorized mosque Owner enforced at DB level via unique partial index `uq_single_owner`).
  - `STUDENT` (created manually by Owner; public self-registration is disabled).
- **Manual Attendance Only**: No QR attendance, no GPS, no face recognition, no biometrics. Closing a Fajr session automatically marks remaining unmarked active students `ABSENT`.
- **Fajr Coins – Strict System**:
  - Present: `+20` Fajr Coins
  - Absent: `-10` Fajr Coins
  - Approved Leave: `-10` Fajr Coins
  - **Zero bonus coins** (no 7-day, weekly, monthly, +50, +200, or hidden bonuses). Enforced both in `FajrRulesEngine` and PostgreSQL `CHECK (amount IN (20, -10))`.
- **30-Day Consecutive Fajr Streak – Sweater Only**:
  - 30 consecutive Present days unlock **ONE Sweater reward** (`UNLOCKED` → `DELIVERED`) with zero bonus coins.
  - Duplicate rewards for the same 30-day block are prevented by unique database constraints.
- **Bilingual**: Tamil (`ta`) is the default language, with English (`en`) switching in-app.

---

## Project Structure

- `app/` — Native Android Kotlin + Jetpack Compose + Material 3 app (`minSdk = 26`, `targetSdk = 35`).
  - `domain/model/Models.kt` & `domain/rules/FajrRulesEngine.kt` — Pure domain models and strict Fajr coin/streak rules.
  - `data/local/LanguagePreferences.kt` — DataStore + `AppCompatDelegate` locale manager (Tamil default).
  - `data/remote/SupabaseClientProvider.kt` & `data/repository/FajrRepository.kt` — Supabase Auth, Postgrest, Edge Functions, Realtime.
  - `ui/screens/` — All 15 Compose screens:
    1. `SplashScreen`
    2. `LoginScreen`
    3. `OwnerDashboardScreen`
    4. `StudentDashboardScreen`
    5. `ManualRegistrationScreen`
    6. `StudentListScreen`
    7. `StudentProfileScreen`
    8. `DailyAttendanceScreen`
    9. `AttendanceHistoryScreen`
    10. `CoinsHistoryScreen`
    11. `StreakProgressScreen`
    12. `SweaterRewardsScreen`
    13. `NotificationsScreen`
    14. `SettingsScreen`
    15. `LanguageSelectionScreen`
  - `notifications/FajrFirebaseMessagingService.kt` — Firebase Cloud Messaging handler.
  - `app/src/test/java/com/fajrchampions/FajrRulesEngineTest.kt` — JUnit tests for all strict business rules.
- `supabase/`
  - `migrations/001_initial_schema.sql` — Tables, constraints, indexes.
  - `migrations/002_rls_and_functions.sql` — Row Level Security & atomic PostgreSQL RPC functions.
  - `migrations/003_owner_bootstrap_template.sql` — Single Owner profile bootstrap script.
  - `functions/create-student/index.ts` — Owner-only student creation Edge Function (keeps `SUPABASE_SERVICE_ROLE_KEY` strictly on server).
  - `functions/send-fcm-notification/index.ts` — FCM HTTP v1 push dispatch Edge Function.

---

## Setup Instructions

### 1. Configure Supabase Backend
1. Create a Supabase project.
2. In **Supabase SQL Editor**, run in order:
   - `supabase/migrations/001_initial_schema.sql`
   - `supabase/migrations/002_rls_and_functions.sql`
3. In **Authentication → Providers → Email**, disable public signups (**Enable Email Signup = OFF**) or keep registration Owner-controlled.
4. Create the single Owner user in **Authentication → Users → Add user**, copy the User UUID, replace the UUID in `supabase/migrations/003_owner_bootstrap_template.sql`, and execute it in SQL Editor.
5. Deploy Supabase Edge Functions using Supabase CLI:
   ```bash
   supabase functions deploy create-student
   supabase functions deploy send-fcm-notification
   ```
6. Set Edge Function secrets (for FCM push):
   ```bash
   supabase secrets set FIREBASE_SERVICE_ACCOUNT_JSON='<service-account-json>'
   supabase secrets set WEBHOOK_SECRET='<random-webhook-secret>'
   ```
7. Create a **Database Webhook** in Supabase on table `public.notifications` (`INSERT`) pointing to the `send-fcm-notification` Edge Function with header `x-webhook-secret`.

### 2. Configure Firebase Cloud Messaging (FCM)
1. Create a Firebase project and register Android app with package name `com.fajrchampions`.
2. Download `google-services.json` and place it at `app/google-services.json` (see `app/google-services.json.example`).

### 3. Configure Android App (`local.properties`)
1. Copy `local.properties.example` to `local.properties`.
2. Fill in `sdk.dir`, `SUPABASE_URL`, and `SUPABASE_ANON_KEY`.
   > **Security Warning:** Never place `SUPABASE_SERVICE_ROLE_KEY` in `local.properties` or anywhere inside the Android app.

### 4. Build Signed APK & Android App Bundle (AAB)
1. Open the root folder in **Android Studio** (JDK 17+ / Gradle 8.11.1) and sync Gradle, or run from terminal once Android SDK & Gradle wrapper are initialized:
   ```powershell
   .\scripts\generate-release-keystore.ps1
   Copy-Item keystore.properties.example keystore.properties
   # Edit keystore.properties with your keystore passwords
   ```
2. Run unit tests:
   ```powershell
   ./gradlew testDebugUnitTest
   ```
3. Build signed release **APK** and **AAB**:
   ```powershell
   ./gradlew assembleRelease bundleRelease
   ```
   Outputs:
   - Signed APK: `app/build/outputs/apk/release/app-release.apk`
   - Signed AAB: `app/build/outputs/bundle/release/app-release.aab`

### 5. Download QR Code (Post-Deployment Only)
Per project requirements, do **not** generate a QR code with a placeholder URL. After uploading `app-release.aab` to Google Play Console (or `app-release.apk` to your mosque's verified HTTPS hosting), generate a QR code pointing directly to that live Play Store / HTTPS download URL.
