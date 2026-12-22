# SaiyanStrong — privacy audit (Prompt 11, v0.83.0)

Done by reading the code (every URL, HTTP client and SDK in `app/src/main`, plus the Gradle
dependencies). Not checked with a network proxy on a phone.

## Every network call the app makes

| What | Where in the code | Sends | When |
|---|---|---|---|
| Update check (GitHub releases API) | `CheckForUpdateUseCase` | A GET with a fixed `User-Agent`. No user data. | App start / Settings, **github build only** (the Play build has no updater) |
| Update download (GitHub release asset) | `util/UpdateInstaller` | A GET for the APK. No user data. | When the user taps UPDATE |
| Exercise photos + instructions (free-exercise-db on GitHub) | `ExerciseMediaRepositoryImpl`, Coil `AsyncImage` | GETs for a JSON file and images. No user data. | Opening an exercise's ABOUT tab |
| Google sign-in (Credential Manager) | `util/GoogleSignInHelper` | Google account sign-in (handled by Google Play services) | Only when the user taps SIGN IN WITH GOOGLE |
| Supabase Auth | `AuthRepositoryImpl` | Google ID token → Supabase session; the account's email is stored by Supabase | Sign-in / app start while signed in |
| Supabase Storage — cloud backup | `BackupRepositoryImpl`, `BackupWorker` | One JSON file of the user's training data (see below) to the user's private folder | Only when signed in: BACKUP NOW, and automatically after a workout on Wi-Fi |
| Supabase Storage — restore | `BackupRepositoryImpl` | Downloads the user's own backup | RESTORE FROM BACKUP |
| Supabase Postgres — Coach mode | `CoachRepositoryImpl` | Invite codes, coach–athlete links, pushed templates, `is_coach()` check | Coach screens, signed in only |
| Supabase Storage — coach reads athlete backups | `CoachRepositoryImpl` | Downloads linked athletes' backup JSON (athlete accepted the invite in a consent dialog) | Coach Dashboard, Coach tier only |
| Supabase Edge Function `vbt-summary` | `CoachSummaryRepositoryImpl` | One rep's numbers: lift name, weight, RPE, velocities, heights, ROM, drift direction. **No video, frames, name or time series.** The function forwards them to the Claude API. | **Only when a Coach-tier user taps GET COACH SUMMARY** (changed from automatic in v0.83.0). The function isn't deployed yet. |
| Coach checkout page (GitHub Pages + Paddle) | `CoachSettingsScreen` | Opens the browser with the Supabase user id; payment happens on the web page | Only when the user taps BECOME A COACH |

## SDKs that can send data
- **Supabase (auth-kt, storage-kt, postgrest-kt, functions-kt) + Ktor**: only the calls above; only after sign-in.
- **Google Credential Manager / googleid**: sign-in only.
- **Coil**: loads the exercise images above.
- **WorkManager**: runs the backup and the daily recap check on the phone; it sends nothing itself.
- **No analytics, no ads, no remote crash reporting.** `CrashReporter` saves the crash on the phone and shows it on the next launch; it's sent only if the user copies it.
- CameraX, Media3/ExoPlayer, MediaCodec, OpenCV (incl. the bundled TrackerVit model), Room, DataStore, Lottie: on-device only.

## Videos, frames and fitness data
- **Videos and frames never leave the phone.** Recording, trimming, tracking (OpenCV) and every
  measurement run on the phone. Kept clips and thumbnails stay in the app's private storage.
- **The cloud backup holds numbers, not media:** sessions, sets (weight, reps, RPE, set type),
  templates, bodyweight, bar-path metrics (incl. per-rep speed/height series), video-analysis rows
  (trim range, scale, confidence, speed loss; the file paths point at the phone but the files are not
  uploaded), and some settings. It is sent only when the user has signed in.
- **A tracking-problem report** (new in v0.83.0) is a zip built on the phone: frames.csv, analysis.json,
  app version, phone model, Android version, and the trimmed clip **only if the user ticks the box**. It
  is opened in the share sheet; nothing is sent unless the user picks an app and sends it.
- **Share cards** (session, rep, recap) are images the user shares themselves.

## Gaps found
1. Fixed in v0.83.0: the Coach summary sent rep numbers automatically when DETAILS opened. It is now
   tap-to-request.
2. Still open (from Sprint 21): Play's account-deletion requirement. There's no self-service "delete my
   account and cloud backup" in the app or on the web yet. Needed before a Play release with sign-in.
3. The analysis privacy note says videos stay on the phone. True for the app; a user who ticks "include
   the clip" in a report and sends it is sharing it themselves.

## Play Store "Data safety" draft

**Does the app collect or share user data?** Yes — only for optional features.

**Data collected** (all optional, only after the user signs in or asks for it):
| Data type | Collected | Shared | Purpose | Optional |
|---|---|---|---|---|
| Personal info → Email address | Yes (Supabase account) | No | Account management | Yes (sign-in is optional) |
| Personal info → User IDs | Yes (account id) | No | Account management, Coach checkout | Yes |
| Health and fitness → Fitness info (workouts, sets, bar-speed metrics, bodyweight) | Yes (cloud backup) | Yes — with the user's linked coach, only after the user accepts the coach's invite; and one rep's numbers with our AI service provider when a Coach user taps GET COACH SUMMARY | App functionality (backup/restore, coaching) | Yes |
| Photos and videos | **No** — videos are processed on the device and never uploaded | No | — | — |
| App activity, location, contacts, messages, financial info, device IDs | No | No | — | — |
| Crash logs / diagnostics | No (crash report stays on the phone unless the user copies it; a tracking-problem report is sent only by the user via the share sheet) | No | — | — |

**Security practices**
- Data is encrypted in transit (HTTPS to Supabase / GitHub).
- Users can't yet request deletion in the app — **add before submitting** (see gap 2), then answer "Yes, users can request that data is deleted".
- Payments happen on the web (Paddle); the app processes no payment data.

**One-line note shown in the app** (confirm and analysis screens):
"Analysis runs on your phone. Your videos stay on your phone."
