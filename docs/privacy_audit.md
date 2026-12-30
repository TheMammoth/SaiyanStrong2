# ZUDON: privacy audit (v0.83.0, checked again for v0.150.0)

Done by reading the code (every URL, HTTP client and SDK in `app/src/main`, plus the Gradle
dependencies and the merged manifest of the `github` flavor; `play` only leaves out `REQUEST_INSTALL_PACKAGES`). Not checked with a network proxy on a phone.

## Every network call the app makes

| What | Where in the code | Sends | When |
|---|---|---|---|
| Update check (GitHub releases API) | `CheckForUpdateUseCase` | A GET with a fixed `User-Agent`. No user data. | App start / Settings, **github build only** (the Play build has no updater) |
| Update download (GitHub release asset) | `util/UpdateInstaller` | A GET for the APK. No user data. | When the user taps UPDATE |
| Exercise instructions (free-exercise-db on GitHub) | `ExerciseMediaRepositoryImpl` | One GET for a JSON file, then kept on the phone. No images. No user data. | Opening an exercise's page |
| Google sign-in (Credential Manager) | `util/GoogleSignInHelper` | Google account sign-in (handled by Google Play services) | Only when the user taps SIGN IN WITH GOOGLE |
| Supabase Auth | `AuthRepositoryImpl` | Google ID token → Supabase session; the account's email is stored by Supabase | Sign-in / app start while signed in |
| Supabase Storage — cloud backup | `BackupRepositoryImpl`, `BackupWorker` | One JSON file of the user's training and body data (see below) to the user's private folder | Only when signed in: "Back up now", and automatically on Wi-Fi after a workout or after the exercise of a saved video was changed |
| Supabase Storage — restore | `BackupRepositoryImpl` | Downloads the user's own backup | RESTORE FROM BACKUP |
| Supabase Storage — is there a backup? | `BackupRepositoryImpl` | Reads the first bytes (time and app version) of the user's own backup, and the list of the user's own folder when there is none | After signing in, when Settings opens signed in, before every backup |
| Supabase Postgres — Coach mode | `CoachRepositoryImpl` | Invite codes, coach–athlete links, pushed templates, `is_coach()` check | Coach screens, signed in only |
| Supabase Storage — coach reads athlete backups | `CoachRepositoryImpl` | Downloads linked athletes' backup JSON (athlete accepted the invite in a consent dialog) | Coach Dashboard, Coach tier only |
| Supabase Edge Function `delete-account` | `AuthRepositoryImpl` | Only the sign-in token | "Delete account and cloud data". **Not deployed, and the button is hidden** (`ACCOUNT_DELETION_READY = false`). |
| Privacy policy (GitHub Pages) | `AppSection` | Opens the browser | Settings → Privacy policy |
| Supabase Edge Function `vbt-summary` | `CoachSummaryRepositoryImpl` | One rep's numbers: lift name, weight, RPE, velocities, heights, ROM, drift direction. **No video, frames, name or time series.** The function forwards them to the Claude API. | **Only when a Coach-tier user taps GET COACH SUMMARY** (changed from automatic in v0.83.0). The function isn't deployed yet. |
| Coach checkout page (GitHub Pages + Paddle) | `CoachSettingsScreen` | Opens the browser with the Supabase user id; payment happens on the web page | Only when the user taps BECOME A COACH |

## SDKs that can send data
- **Supabase (auth-kt, storage-kt, postgrest-kt, functions-kt) + Ktor**: only the calls above; only after sign-in.
- **Google Credential Manager / googleid**: sign-in only.
- **Coil**: shows the video thumbnails saved on the phone. Loads nothing from the internet.
- **WorkManager**: runs the backup and the daily recap check on the phone; it sends nothing itself.
- **No analytics, no ads, no remote crash reporting.** `CrashReporter` saves the crash on the phone and shows it on the next launch; it's sent only if the user copies it.
- CameraX, Media3/ExoPlayer, MediaCodec, OpenCV, Room, DataStore: on-device only.

## Videos, frames and fitness data
- **Videos and frames never leave the phone.** Recording, trimming, tracking (OpenCV) and every
  measurement run on the phone. Kept clips and thumbnails stay in the app's private storage.
- **The cloud backup holds numbers, not media:** sessions, sets (weight, reps, RPE, set type),
  templates, programs, notes, bodyweight, body measurements, lift styles, bar-path metrics (incl. per-rep speed/height series), video-analysis rows
  (trim range, scale, confidence, speed loss; the file paths point at the phone but the files are not
  uploaded), and the settings. It is sent only when the user has signed in.
- **A tracking-problem report** (new in v0.83.0) is a zip built on the phone: frames.csv, analysis.json,
  app version, phone model, Android version, and the trimmed clip **only if the user ticks the box**. It
  is opened in the share sheet; nothing is sent unless the user picks an app and sends it.
- **Share cards** (session, rep, recap) are images the user shares themselves.
- **Camera:** asked on the filming screen; no sound is recorded (no `RECORD_AUDIO`, saved and posted videos have no sound track).
- **Gallery:** the phone's gallery app or Android's file list (the photo picker if there is none), videos only and without a permission, so the app sees only the picked one. It works on a copy in the cache, cleared at the next start.
- **Motion sensors:** gyroscope and gravity, only while filming.
- **Android's own backup:** `allowBackup="true"` without rules, so everything outside the cache and `noBackupFilesDir` can go to the user's Google
  account or to a new phone: database, settings, the Supabase session, saved videos (`filesDir/analyses`). Google's limit is 25 MB per app; above it nothing is
  backed up. Videos waiting to be analysed are in `noBackupFilesDir`. Not changed, only described in the policy.
- **A linked coach** can read the athlete's whole backup file (storage policy in migration 0001), so also bodyweight and body measurements, although the
  screens show only the training.

## Gaps found
1. Fixed in v0.83.0: the Coach summary sent rep numbers automatically when DETAILS opened. It is now
   tap-to-request.
2. Built in v0.150.0, not switched on: deleting the account and the cloud data in the app. Steps: `docs/deploy_delete_account.md`. The web page
   `docs/delete-account.html` explains how to ask for it. Both are needed before a Play release with sign-in.
3. The analysis privacy note says videos stay on the phone. True for the app; a user who ticks "include
   the clip" in a report and sends it is sharing it themselves.
4. Open: contact is only the public GitHub Issues page. The policy needs an e-mail address and the name of who is responsible.
5. Fixed in v0.151.0: `RestException` of supabase-kt puts the request headers, with the sign-in token, into its message, and Settings and the coach screens
   showed it. Now every Supabase call goes through `cloudCall` (`data/remote/CloudCall.kt`), which replaces the real error, and screens only show
   `userText` (`domain/util/ErrorText.kt`): our own text, "no internet", or the text of the action. Two more ways out are closed: supabase-kt's own log is
   off, and a failed sign-out no longer crashes the app (the crash screen showed the message). Unit test: `CloudCallTest`.

## Play Store "Data safety" draft

**Does the app collect or share user data?** Yes — only for optional features.

**Data collected** (all optional, only after the user signs in or asks for it):
| Data type | Collected | Shared | Purpose | Optional |
|---|---|---|---|---|
| Personal info → Email address | Yes (Supabase account) | Yes, with the user's linked coach or athlete | Account management | Yes (sign-in is optional) |
| Personal info → Name | Yes (from the Google account, with the address of the profile picture) | Yes, with the user's linked coach | Account management, coaching | Yes |
| Personal info → User IDs | Yes (account id) | No | Account management, Coach checkout | Yes |
| Health and fitness → Fitness info (workouts, sets, bar-speed metrics, bodyweight, body measurements) | Yes (cloud backup) | Yes — with the user's linked coach, only after the user accepts the coach's invite. (When the coach summary is ever switched on: also one rep's numbers with the AI service provider.) | App functionality (backup/restore, coaching) | Yes |
| Photos and videos | **No** — videos are processed on the device and never uploaded | No | — | — |
| Purchases | Yes, only for coaches: if the subscription runs, until when, and its Paddle numbers | No | Coach mode | Yes |
| App activity, location, contacts, messages, card data, device IDs | No | No | — | — |
| Crash logs / diagnostics | No (crash report stays on the phone unless the user copies it; a tracking-problem report is sent only by the user via the share sheet) | No | — | — |

**Security practices**
- Data is encrypted in transit (HTTPS to Supabase / GitHub).
- Deletion: the web address for the form is `https://themammoth.github.io/ZUDON/delete-account.html`. Switch on the button in the app **before submitting** (see gap 2), then answer "Yes, users can request that data is deleted".
- Payments happen on the web (Paddle); the app processes no payment data.

**One-line note shown in the app** (confirm and analysis screens):
"Analysis runs on your phone. Your videos stay on your phone."
