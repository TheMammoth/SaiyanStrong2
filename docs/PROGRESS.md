# SaiyanStrong — progress log

Every change since Phase 1, oldest first. Moved out of CLAUDE.md on 2026-12-23 so it isn't loaded
into every Claude Code session. Add new entries at the END, max 6 lines each. Search with grep; don't read it whole.

_(Claude Code appends here after each completed task)_

- [x] Phase 1 — data foundation: gradle wrapper/version catalog, app module wired
  (AGP 8.7.3, Kotlin 2.1.0, KSP 2.1.0-1.0.29); 4 Room entities + DAOs; AppDatabase;
  DatabaseModule + empty RepositoryModule stub; ExerciseSeeder (Big 4); SaiyanStrongApp
  seeds on IO coroutine; MainActivity + minimal SaiyanTheme/Color (added ahead of
  schedule since MainActivity requires it to compile); WeightFormatter. No "lb" found
  in app/src. NOT YET VERIFIED: `./gradlew assembleDebug` — no Gradle/Android SDK on
  this machine, and no gradlew wrapper jar generated (open in Android Studio once to
  auto-create it, or run `gradle wrapper` if a system Gradle is available).
- [x] Phase 2 — domain layer: 6 models (MuscleGroup, Exercise+ExerciseCategory, SetLog,
  ExerciseLog, WorkoutSession, PowerLevel+SaiyanStage) verbatim from spec; 3 repository
  interfaces (Exercise/Session/User — no impls yet, that's pending repo-impl work,
  not listed as its own phase); 5 use cases (EstimateOneRepMax, CalculatePowerLevel,
  GetEvolutionStage, LogSet, CompleteSession), all `@Inject constructor` for Hilt.
  RepositoryModule is still the Phase 1 empty stub — ViewModels in Phase 3 will need
  ExerciseRepositoryImpl/SessionRepositoryImpl/UserRepositoryImpl + @Binds before the
  Hilt graph that uses them resolves.
- [x] Repository implementations: ExerciseRepositoryImpl, SessionRepositoryImpl
  (transactional save via `AppDatabase.withTransaction`, manual entity↔domain joins
  across session/exercise_log/set_log since there's no Room @Relation yet),
  UserRepositoryImpl backed by new UserPreferencesDataStore (DataStore Preferences,
  lifetime power earned). Added ExerciseMapper/SessionMapper/SetLogMapper. RepositoryModule
  now binds all three via @Binds (changed from object to abstract class). Added
  lifecycle-runtime-compose dep (needed for collectAsStateWithLifecycle, was missing
  from Phase 1 catalog).
- [x] Phase 3 — active workout screen: ActiveWorkoutViewModel (set logging against
  LogSetUseCase, 90s rest timer via coroutine countdown, finish-workout calls
  CompleteSessionUseCase), ActiveWorkoutScreen + stateless ActiveWorkoutContent
  (previewable without Hilt) + ExercisePickerSheet (ModalBottomSheet). MainActivity
  now hosts ActiveWorkoutScreen directly as a temporary measure — Screen.kt,
  NavGraph.kt, and HomeScreen don't exist yet (no phase explicitly owns them), so
  there's nowhere to navigate on workout-finished; onWorkoutFinished is a no-op.
- [x] Phase 4 — visualizer: VisualizerState.kt verbatim from spec; VisualizerViewModel
  is its own @HiltViewModel (not bound to a nav route — there isn't one for it in
  Screen.kt — instead it's hoisted in ActiveWorkoutScreen alongside ActiveWorkoutViewModel
  and shares its lifetime). All 4 transitions wired: exercise-select → Static,
  Begin Set → DynamicTransition (drives poseIndex 0..2 on a 600ms coroutine tick,
  cosmetic only — the FullActivation transition is gated on the user actually
  logging the set, not on the pose animation finishing), log set → FullActivation
  (power/1RM computed by reusing CalculatePowerLevelUseCase.sessionPowerGained on a
  1-set list + EstimateOneRepMaxUseCase), Next Set → back to Static. Added
  TelemetryLog (typewriter component) and ParticleTendrilCanvas (Canvas API,
  rendered only in FullActivation). Reworked ActiveWorkoutScreen: the per-exercise
  set-entry form only shows during DynamicTransition now; the old inline
  `"${weightKg} kg"` string in the summary rows is gone too — that was a rule-2
  violation from Phase 3, now goes through WeightFormatter.
  KNOWN GAP: VisualizerState.Static/DynamicTransition show plain text, not the real
  anatomy SVG / Lottie pose sequence — no lottie/svg asset files exist in
  res/assets yet (lottie-compose dep has been in the catalog since Phase 1 but is
  still unused). Wire real rendering once those assets land.
- [x] Phase 5 — session complete + history: SessionCompleteScreen (workout summary,
  power earned, PowerLevelBar), SessionCompleteViewModel (combines SessionRepository
  + GetEvolutionStageUseCase flows via `combine`), HistoryScreen (lazy list of past
  sessions, date + volume + power per row), HistoryViewModel (streams getAllSessions).
  Screen.kt + NavGraph.kt wire all routes: ActiveWorkout → SessionComplete (sessionId
  arg), History → SessionComplete (tap row), back-stack pops to ActiveWorkout on Done.
  MainActivity now hosts NavGraph() instead of ActiveWorkoutScreen directly. PowerLevelBar
  composable in components/ shows stage label, numeric power, and LinearProgressIndicator.
- [x] UI visual design — dark industrial theme applied to all screens:
  Type.kt (SaiyanTypography — FontWeight.Black titles, Monospace bodySmall/label);
  SaiyanButton.kt (neon green BorderStroke button, WeightKnobButton circular knob,
  saiyanGlowBorder + scanlineTexture Modifier extensions); SaiyanTheme wired to
  SaiyanTypography. ActiveWorkoutScreen rewritten: amber "SAIYAN STRONG" header,
  NeonGreen-bordered ExerciseLogCard, SetInputPanel with WeightKnobButton +10/+25
  and reps ±, "LOG SET >>>" SaiyanButton, amber-bordered RestTimerRow, telemetry bar
  in TelemetryGreen on black. SessionCompleteScreen rewritten: StatCard row
  (VOLUME/POWER/TIME), PowerLevelBar card, ExerciseResultCard with Epley 1RM in kg
  (WeightFormatter), "DONE >>>" SaiyanButton. HomeScreen + HomeViewModel created:
  power level via GetEvolutionStageUseCase.execute() → StateFlow, "BEGIN TRAINING"
  and "SESSION HISTORY" SaiyanButtons, telemetry bar. NavGraph updated: Home is now
  startDestination; ActiveWorkout → SessionComplete pops to Home; Done → Home clears
  back-stack. Anatomy PNG overlay committed (AnatomyOverlayCanvas). Hilt bumped to
  2.54.1 to resolve Kotlin 2.1.0 metadata incompatibility.
- [x] Logic hardening (SPEC.md): two bugs fixed. (1) SetInputPanel:
  `remember(initialWeightKg)` → `remember` (no key) — prevents weight/reps
  resetting to initial values mid-composition if a parent recomposition fires
  while user is adjusting inputs. (2) SessionCompleteViewModel: `isLoading = false`
  → `isLoading = session == null` — keeps loading state true until Room actually
  returns the session row, preventing a blank flash on the SessionComplete screen.
  All other spec items already correct: rest timer cancels on skip/finish and
  nulls on expiry; DataStore.edit accumulates atomically; Epley uses 30.0 (no
  integer division); CompleteSessionUseCase computes volume+power before save;
  SessionRepositoryImpl wraps save in withTransaction (session→exercise_log→set_log);
  SessionDao orders by date_ms DESC; completedSessionId emitted only after suspend
  resolves; 150 exercises seeded (IDs 1–150); ExercisePickerSheet has search + chips.
- [x] Sprint 4 — workout table UI + history intelligence: ExerciseLogCard rewritten
  as a compact set-table (SET | PREV | KG | REPS columns); HistoryScreen now groups
  sessions by month with MonthHeaderRow and SessionCard showing best set per exercise
  + Epley-based PR count badge; HistoryViewModel computes 8-week bar chart data
  (HomeViewModel WeekBar); HomeScreen WorkoutsPerWeekChart via Canvas; ExerciseLogDao
  adds getUsageCounts() + getMostRecentExerciseLogId; GetLastSessionSetsUseCase added;
  ExercisePickerSheet gains A-Z/RECENT sort chips and usage badge. DB version → 3
  (migration adds is_failure INTEGER column to set_logs).
- [x] Sprint 5 — UX overhaul: Visualizer removed from ActiveWorkoutScreen (source
  files kept). VisualizerViewModel, VisualizerScreen, onBeginSet, onNextSet all
  removed from the workout flow. ExerciseLogCard gains inline InlineSetInput +
  `+ ADD SET >>>` button + × delete on set rows. ActiveWorkoutUiState: replaced
  activeExerciseId with expandedExerciseId + restTimerForExerciseId. SetLog.isFailure
  and SetLogEntity.is_failure added.
- [x] Sprint 6 — app icon + Canvas PowerLevelBar + SessionCompleteScreen HUD:
  App icon committed at all mipmap densities (barbell/POWER:9001 scouter aesthetic)
  with adaptive foreground PNGs + mipmap-anydpi-v26 XML. PowerLevelBar completely
  rewritten as native Canvas segmented bar: 10 segments, 2dp gaps, tapers 100%→65%
  width bottom-to-top, active brush Brush.verticalGradient(DangerRed→PowerAmber),
  inactive SolidColor(SaiyanGray), litSegments from (progress × 10).roundToInt();
  all Brushes remembered with density key for performance. Flame placeholder:
  Icons.Filled.LocalFireDepartment tinted #F5A623, alpha pulsing 0.5f→1.0f via
  rememberInfiniteTransition (800ms FastOutSlowInEasing RepeatMode.Reverse). Added
  material-icons-extended to libs.versions.toml + build.gradle.kts.
  SessionCompleteScreen rebuilt as Dragon Ball HUD: NeonGreen centered header
  "SESSION COMPLETE!", hero Row with OutlinedCard (SaiyanGray + NeonGreen border)
  showing total volume in headline monospace + per-exercise best-set table, paired
  with PowerLevelBar on right; stat chips row (POWER/TIME/EXERCISES); side-by-side
  EST. 1RM and SETS LOG OutlinedCards; session title input; DONE/DELETE buttons;
  telemetry bar. Build verified: assembleDebug SUCCESSFUL.
- [x] Sprint 7a — in-app updater: CheckForUpdateUseCase polls GitHub Releases API
  (api.github.com/repos/TheMammoth/SaiyanStrong2/releases/latest), compares tag_name
  against BuildConfig.VERSION_NAME, returns AppUpdate with APK browser_download_url.
  UpdateInstaller wraps DownloadManager: enqueue to public Downloads, poll
  STATUS_SUCCESSFUL every 500ms, return content:// URI via getUriForDownloadedFile().
  HomeViewModel checks on init; exposes updateAvailable + UpdateDownloadState (Idle/
  Downloading/Ready). HomeScreen amber banner slides in with animated visibility;
  UPDATE button checks canRequestPackageInstalls() first — if not granted opens
  Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES; on Ready fires ACTION_VIEW with APK
  MIME type. Permissions: INTERNET, REQUEST_INSTALL_PACKAGES, WRITE_EXTERNAL_STORAGE
  (maxSdkVersion=28). buildConfig=true; versionCode 1→4, versionName 1.0→0.4.0.
- [x] Sprint 7b — HomeScreen this-week stats row: WeekStats data class (sessions,
  volumeKg, topLiftKg, topLiftName) computed from getAllSessions() filtered to current
  ISO week. HomeViewModel exposes thisWeekStats: StateFlow<WeekStats>. HomeScreen
  shows ThisWeekRow with three MiniStatChip composables (SESSIONS / VOLUME / TOP LIFT)
  in NeonGreen on SaiyanGray cards, visible only when sessions > 0.
- [x] Sprint 8 — icon gradient + updater hardening (v0.6.1–v0.6.4):
  (1) Icon background: replaced @color/ic_launcher_background (#0D0D0D) with
  @drawable/ic_launcher_background — a 135° linear gradient #FFD600 → #FF8F00 →
  #E64A19 (SSJ gold → Goku orange). Both adaptive icon XMLs updated. Fallback color
  updated to #E64A19.
  (2) Transparent foreground: ic_launcher_foreground PNGs at all densities had solid
  black background baked in, covering the gradient. BFS flood-fill from corners (threshold
  < 40 per channel) made background pixels transparent — barbell + POWER:9001 scouter
  now float on the gradient.
  (3) Updater retry: checkForUpdate() retries at 0s / 5s / 15s if GitHub API returns
  null — covers devices where WiFi connects after app launch.
  (4) User-Agent fix: GitHub API returns 403 for requests without User-Agent header;
  added 'SaiyanStrong-Android'. This was the root cause of the banner never appearing.
  (5) Version in UI: BuildConfig.VERSION_NAME shown in HomeScreen telemetry bar so
  installed version is always visible.
  (6) versionName kept in sync with release tags from v0.6.1 onward (versionCode 8,
  versionName 0.6.3 as of v0.6.4 build). Rule: bump both on every release.

- [x] Sprint 11 — equipment variants + 5-tab nav + multi-pending rows (v0.9.0–v0.9.1):
  19 exercises renamed with (Barbell)/(Dumbbell) suffixes; DB version 3→4, MIGRATION_3_4
  clears and re-seeds exercises. 5-tab NavigationBar (Home|History|Workout|Exercises|Settings)
  in NavGraph; hidden on ActiveWorkout + SessionComplete routes; ExerciseBrowserScreen +
  ExerciseBrowserViewModel added for Exercises tab. ActiveWorkoutUiState: replaced
  expandedExerciseId with `pendingSetCounts: Map<Int,Int>` — each exercise tracks its own
  visible pending row count independently. HomeScreen gear icon removed (Settings = bottom tab).
  CheckForUpdateUseCase no longer swallows exceptions (was returning null = "Up to date"
  on network errors); HomeViewModel retry loop now shows real error. Root cause was private
  GitHub repo; fixed by making repo public. Released v0.9.0 and v0.9.1.
- [x] Sprint 12 — ActiveWorkoutScreen full redesign (v0.9.2):
  Flat table layout: SET | PREVIOUS | KG | REPS | ✓. No +/- buttons anywhere.
  Completed rows: Color(0xFF1A3A1A) full green background, visual-only ✓, long-press=delete,
  tap SET number=toggle failure (F). Active rest timer: full-width PowerAmber bar with
  large countdown + -30s/+30s/SKIP text buttons. Rest label: small centered green text
  between sets. Pending rows: muted gray style, NeonGreen-outlined ✓ button logs set.
  Exercise header: NeonGreen bold name + Link + MoreVert placeholder icons. Top bar:
  ExpandMore + Refresh left, session timer center, FINISH right. ADD SET (X:XX) per card.
  All weight through WeightFormatter.format().replace(" kg",""). lint.checkReleaseBuilds=false
  to bypass UAST/SDK crash in lintVitalAnalyzeRelease.
- [x] Fixed signing — persistent keystore (v0.9.2):
  app/saiyanstrong.keystore generated (RSA-2048, 10000 days, alias=saiyanstrong).
  keystore.properties added to .gitignore (credentials never committed). build.gradle.kts
  reads keystore.properties via Properties() and wires signingConfigs.release to both
  debug and release buildTypes. APKs from any machine with keystore.properties install
  as upgrades over previous builds.
- [x] Sprint 12b — inline KG/REPS editing, no dialogs (v0.9.3):
  AlertDialog NumberInputDialog removed entirely. KG and REPS cells are now BasicTextField
  (SetCell composable): KeyboardType.Decimal/Number, ImeAction.Next moves focus KG→REPS,
  ImeAction.Done logs/saves. Active cell gets NeonGreen border + faint green background.
  NeonGreen cursor. ✓ button on pending rows still works as alternative to DONE.
- [x] Bug fixes (v0.9.4):
  (1) Update banner reappear fix: last_dismissed_update_version stringPreferencesKey added
  to DataStore; UserRepository interface + UserRepositoryImpl expose getLastDismissedUpdateVersion()
  / saveDismissedUpdateVersion(); HomeViewModel reads dismissed tag at check time and skips
  banner if tag matches; saves on both dismiss (✕) and UPDATE tap. Banner never reappears
  for the same release.
  (2) KG/REPS select-all on focus: SetCell switched from String to TextFieldValue state;
  LaunchedEffect(isFocused) with rememberUpdatedState selects TextRange(0, length) when
  field gains focus — first keystroke replaces the old number instead of appending.
- [x] Sprint 13 — templates + exercise progress + bodyweight/DOTS (v0.10.0):
  DB v4→5 (MIGRATION_4_5 creates templates, template_exercises, body_weight_logs).
  (1) Workout templates: TemplateEntity/TemplateExerciseEntity + TemplateDao (join query
  for exercise names), WorkoutTemplate domain model, TemplateRepository+Impl (transactional
  save), bound in RepositoryModule. ActiveWorkoutScreen shows QuickStartPanel when workout
  is empty: REPEAT LAST WORKOUT (amber) + saved template cards (tap=load exercises,
  long-press=delete). SessionCompleteScreen gains SAVE AS TEMPLATE button (uses session
  title or "Workout M/D" fallback; disabled after save showing TEMPLATE SAVED ✓).
  (2) Exercise progress page: SetLogDao.getHistoryForExercise (3-table join → SetWithDate),
  SessionRepository.getExerciseHistory, ExerciseSetHistory model. ExerciseDetailScreen +
  ExerciseDetailViewModel: stat chips (best set / est 1RM / total sets / volume), Canvas
  e1RM-over-time line chart (date-proportional X axis), per-session set history list.
  ExerciseBrowserScreen rows now clickable → Screen.ExerciseDetail route wired in NavGraph.
  (3) Bodyweight + DOTS: BodyWeightEntity/BodyWeightDao, BodyWeightLog model, UserRepository
  bodyweight CRUD + useFemaleDotsFormula pref (DataStore booleanPreferencesKey).
  HomeScreen BodyWeightCard: latest kg + delta vs previous, 15-point sparkline, inline
  BasicTextField LOG input (comma tolerated as decimal), DOTS score chip. DOTS computed in
  HomeViewModel from best e1RM of Squat(Barbell)/Bench Press(Barbell)/Deadlift (excl.
  Romanian/Stiff) + latest bodyweight, male/female polynomial coefficients; toggle row in
  Settings under new TRAINING section. versionCode 18, versionName 0.10.0.
  NOTE: rtk hook rewrites `./gradlew` → `rtk gradlew` in Bash tool and hangs — build via
  PowerShell `.\gradlew assembleDebug` instead. Build verified SUCCESSFUL.
- [x] Sprint 14 — scouter dashboard (v0.10.1): HomeScreen fully reworked.
  New components/ScouterGauge.kt: 250dp Canvas arc gauge (240° sweep from 150°, round-cap
  stroke, 25 radial ticks w/ brighter majors, amber reticle dot at sweep tip, inner hairline
  ring), center readout POWER LEVEL / %,d number / stage label; progress animates via
  animateFloatAsState tween 900ms. HomeContent rebuilt: quiet header (SAIYAN STRONG +
  "SCOUTER ONLINE"), gauge hero + "NEXT: stage · threshold" line, 3 stat tiles
  (STREAK / THIS WEEK volume+sessions / DOTS amber), BIG THREE row (SQ/BP/DL chips with
  best e1RM + 10-point sparkline), 12-week CONSISTENCY heat strip (alpha by session count,
  amber border marks current week, tap → History), slim BodyWeightCard retained (DOTS chip
  suppressed there — lives in tile row), pinned "▶ BEGIN TRAINING" CTA + telemetry bar,
  content scrolls above pinned footer. HomeViewModel: WeekBar/buildWeekBars/weeklyBars
  removed; DashboardStats(streakWeeks, bigThree: List<LiftStat>, heat 12wk) computed from
  sessions; streak tolerates empty current week; matchesLift(SQ/BP/DL) shared by DOTS +
  big-three (DOTS refactored onto it). SESSION HISTORY button dropped (bottom tab covers it).
  versionCode 19, versionName 0.10.1.
- [x] Sprint 14b — bottom-nav padding fix + SessionComplete rework (v0.10.2):
  (1) BUG: NavGraph Scaffold computed innerPadding for the bottom NavigationBar but never
  applied it — every tab screen's content (incl. Home BEGIN TRAINING button) slid under
  the bar. Fixed: NavHost(modifier = Modifier.padding(innerPadding)).
  (2) SessionCompleteScreen rebuilt from scratch: the 3-panel HUD (7–9sp text, colliding
  1RM/REPS columns, 58%-height panels of dead space, floating barbell image) replaced with
  single-column dashboard-language layout — SESSION COMPLETE header + date, volume hero
  tile (32sp mono volume + POWER EARNED amber), DURATION/SETS/EXERCISES tiles, power stage
  card w/ thin amber StageProgressBar Canvas, RESULTS list (name + sets·reps | BEST kg +
  e1RM per row), title input, SAVE AS TEMPLATE; DELETE/DONE pinned at bottom outside the
  scroll so they're always visible. SessionCompleteViewModel: weeklyBars/strengthProgressPct/
  buildWeekBars/allSessions removed (charts gone). versionCode 20, versionName 0.10.2.
- [x] Sprint 15 — Strong-inspired UX (v0.11.0), four features from reference screenshots:
  (1) Workout landing page: new Screen.WorkoutLanding ("workout_landing") is the Workout
  tab + Home BEGIN TRAINING target — START AN EMPTY WORKOUT SaiyanButton, REPEAT LAST
  WORKOUT row (amber, exercise-name preview), MY TEMPLATES (n) 2-col LazyVerticalGrid
  (TemplateCard: tap=start, long-press=delete). ActiveWorkout route now
  "workout?templateId={id}&repeatLast={bool}" (nav args, defaults -1/false);
  ActiveWorkoutViewModel takes SavedStateHandle and preloads exercises from template or
  last session; QuickStartPanel + templates/lastSessionExerciseIds removed from active
  screen/uiState. WorkoutLandingViewModel/Screen added.
  (2) Rest timer inline bar: restTimerTotalSeconds in uiState (set on every
  startRestTimerFrom); RestTimerBar restyled Strong-like — slim 36dp pill, PowerAmber fill
  fraction = remaining/total draining left-to-right, countdown centered (flips amber when
  fill < 45%), -30s/+30s/SKIP small text row. Active-workout header shows time-of-day
  title (MORNING/AFTERNOON/EVENING/NIGHT WORKOUT).
  (3) Exercise detail tabs: ABOUT (category, primary/secondary muscles, lifetime chips) /
  CHARTS (est. 1RM, max weight, session volume line charts w/ peak value) / RECORDS
  (Estimated 1RM, Max weight, Max session volume rows + rep-max table 1–10: best
  performance + date + Epley est.) / HISTORY (per-session set list). ChartPoint replaces
  E1RmChartPoint; RepMaxRecord + maxSessionVolumeKg + weight/volume charts added to VM.
  (4) History cards Strong-style: title + "EEEE, MMMM d, yyyy 'at' h:mm a" date,
  Sets | Best set two-column exercise list ("6 × Deadlift (Barbell)" | "190 kg × 6 [F]"),
  footer icon chips (Schedule=duration, FitnessCenter=volume, EmojiEvents=PR count amber
  when >0). versionCode 21, versionName 0.11.0.
- [x] Sprint 16 — exercise media on ABOUT tab (v0.12.0): free-exercise-db integration
  (github.com/yuhonas/free-exercise-db, Unlicense/public domain, 800+ exercises).
  ExerciseMedia model + ExerciseMediaRepository interface; ExerciseMediaRepositoryImpl
  downloads dist/exercises.json once (User-Agent header, cached to filesDir/
  free_exercise_db.json, parsed lazily under Mutex with org.json), matches our exercise
  names by token-overlap score (|ours∩theirs|/|ours| ≥ 0.75, prefers highest coverage then
  fewest extra tokens), returns raw.githubusercontent image URLs + step instructions.
  Coil 2.7.0 added (coil-compose in catalog). ExerciseDetailViewModel exposes
  media: StateFlow<ExerciseMedia?> loaded after exercise name resolves. AboutTab (now
  default tab): FlipBookImage — white 1.5:1 card, Crossfade(350ms) between start/end
  photos every 900ms = flip-book animation; numbered INSTRUCTIONS section; unmatched
  exercises gracefully show text-only as before. Manifest: android:theme
  Theme.Material.NoActionBar (kills redundant "SaiyanStrong" ActionBar on every screen +
  suspected top-gap decor bug on detail screen). versionCode 22, versionName 0.12.0.
- [x] Updater rewrite (v0.12.1) — root cause of "can't update": DownloadManager stalls on
  GitHub's 302→objects.githubusercontent.com redirect chain and the 500ms poll loop only
  exits on SUCCESSFUL/FAILED, so downloads spun forever. UpdateInstaller rewritten:
  suspend downloadToCache() does direct HttpURLConnection download (manual redirect
  follow ≤5 hops, User-Agent, 64KB buffer, onProgress callback %) into
  cacheDir/updates/, returns FileProvider uri (new provider com.saiyanstrong.fileprovider
  + res/xml/file_paths.xml cache-path). DownloadManager/poll code deleted from both
  HomeViewModel and SettingsViewModel; Downloading/InProgress states now carry percent
  (shown in banner + Settings row). Second bug fixed: onDownloadUpdate no longer saves
  dismissed version on UPDATE tap (a failed download used to hide the banner forever);
  dismissed is saved only on ✕. Verified v0.11.0↔v0.12.0 APKs share signing cert
  59ae14f6… and release asset is byte-identical to local build — install path was fine,
  only download was broken. NOTE: devices on ≤0.12.0 must sideload once (old downloader);
  updater self-heals from 0.12.1 onward. versionCode 23, versionName 0.12.1.
- [x] Sprint 17 — deletes with confirm, steppers, adjustable rest timers (v0.13.0):
  (1) components/ConfirmDialog.kt (dark AlertDialog, DELETE red / CANCEL green) used
  everywhere destructive: set delete (long-press completed row), REMOVE EXERCISE (new —
  ⋮ DropdownMenu on exercise card, was a dead placeholder icon; Link icon dropped),
  History swipe (confirmValueChange now returns false and opens dialog — row snaps back
  on cancel), SessionComplete DELETE button, template long-press on workout landing.
  ActiveWorkoutViewModel.onRemoveExercise reindexes orderIndex + clears pending/prev-perf
  + cancels rest timer if it was that exercise's.
  (2) KG/REPS steppers: SetCell gained onFocusChanged; focused cell shows a StepperRow
  (−step/+step chips) under the row — kg step 2.0 dumbbell/kettlebell else 2.5, reps ±1;
  completed rows commit the edit immediately, pending rows stay local until ✓.
  (3) Rest timers: DataStore default_rest_seconds (90 default, clamp 10–600) —
  UserRepository get/setDefaultRestSeconds; Settings TRAINING gains "Default rest timer"
  −15s/+15s row. Per-exercise override: DB v6 (MIGRATION_5_6 adds exercises.rest_timer_sec
  INTEGER nullable), Exercise.restTimerSec, ExerciseDao.updateRestTimer,
  ExerciseRepository.setRestTimerSec; ⋮ → REST TIMER opens RestTimerDialog (−15s/+15s,
  SAVE / USE DEFAULT=null). onLogSet + ADD SET label use restSecondsFor(exerciseId) =
  override ?: default; VM defaultRestSeconds StateFlow feeds the screen.
  versionCode 24, versionName 0.13.0.
- [x] Sprint 18 — Supabase auth + cloud backup (v0.14.0): highest-priority feature per
  SPEC.md — users no longer lose training history on phone loss. Auth is optional,
  local-first stays the default; app fully usable signed-out.
  (1) Google Sign-In via Credential Manager (androidx.credentials + googleid, not the
  legacy GoogleSignInClient). util/GoogleSignInHelper.kt builds a GetGoogleIdOption with
  a SHA-256-hashed nonce, returns (idToken, rawNonce) from CredentialManager.getCredential.
  (2) domain/model/AuthUser+BackupInfo, domain/repository/AuthRepository+BackupRepository,
  4 use cases (SignInWithGoogle, SignOut, BackupNow, RestoreBackup) — Clean Architecture
  layers held throughout, ViewModels never touch data/ directly.
  (3) data/remote/SupabaseClientProvider.kt builds a SupabaseClient (Auth + Storage
  plugins) from BuildConfig fields (SUPABASE_URL/ANON_KEY/GOOGLE_WEB_CLIENT_ID), sourced
  from local.properties — never hardcoded, never committed. AuthRepositoryImpl wraps
  supabase-kt Auth (signInWith(IDToken), sessionStatus → Flow<AuthUser?>, currentUserOrNull).
  (4) data/backup/BackupPayload.kt (@Serializable DTOs, all 6 user-data tables + DOTS/rest
  prefs + exercise rest-timer overrides — exercises themselves aren't backed up since
  ExerciseSeeder re-seeds them every launch) + BackupSerializer.kt (DAOs+DataStore ↔ JSON,
  restore does one AppDatabase.withTransaction wiping + reinserting all tables with
  original PKs preserved so FKs stay intact, no remapping needed).
  BackupRepositoryImpl uploads/downloads a single {userId}/latest.json in a private
  Supabase Storage bucket (`backups`, RLS-restricted to auth.uid() folder — SQL in
  scripts/supabase_backups_rls.sql); restore rejects backups with a higher
  appVersionCode than the installed app.
  (5) Auto-backup: BackupWorker (HiltWorker, WorkManager, NetworkType.UNMETERED) enqueued
  via BackupRepository.scheduleAutoBackup() (no-op signed-out) from the end of
  CompleteSessionUseCase.execute — every finished workout backs up on Wi-Fi without user
  action. SaiyanStrongApp now implements Configuration.Provider for HiltWorkerFactory;
  manifest disables WorkManager's default (non-Hilt) initializer.
  (6) Settings gains an ACCOUNT section (top of the scroll, above TRAINING): signed-out
  shows one SIGN IN WITH GOOGLE button; signed-in shows email, last-backup timestamp,
  BACKUP NOW / RESTORE FROM BACKUP / SIGN OUT. Restore reuses the existing ConfirmDialog
  ("local data will be replaced ... cannot be undone"). All errors surface via a themed
  Snackbar (new to this screen) instead of failing silently.
  (7) New deps (version catalog only, no hardcoded versions): supabase-kt 3.1.4
  (auth-kt, storage-kt) + ktor-client-android 3.0.3, androidx.credentials 1.3.0 +
  googleid 1.1.1, work-runtime-ktx 2.10.0 + hilt-work 1.2.0, kotlinx-serialization-json
  1.7.3 (+ kotlin-serialization plugin). No Room schema change — backup is fully external
  to the local DB shape.
  Infra set up outside the repo: new dedicated Google Cloud project "saiyanstrong" (OAuth
  consent screen published to production, Web + Android OAuth clients), Supabase project
  barbell-io has Google auth provider enabled and the `backups` bucket + RLS policies.
  KNOWN GAP: build verified (assembleDebug SUCCESSFUL, zero " lb" hits) but the actual
  sign-in/backup/restore flow has not been runtime-tested on a device — no
  emulator/device was available this session. Test per SPEC.md `## 6. Testing strategy`
  checklist before fully trusting it in production use.
  versionCode 25, versionName 0.14.0.
- [x] Sprint 19 — first-launch onboarding + Power Level info sheet (v0.15.0):
  (1) presentation/screens/onboarding/OnboardingScreen.kt + OnboardingViewModel.kt: 4-page
  Compose HorizontalPager (LOG YOUR SETS static set-table mock → EARN POWER with the real
  ScouterGauge animating 0→68% progress each time the page becomes current → EVOLVE listing
  every SaiyanStage with its threshold → final TIME TO TRAIN page with BEGIN TRAINING CTA
  + optional "Back up your power" Google sign-in reusing GoogleSignInHelper/
  SignInWithGoogleUseCase from the auth sprint). SKIP button top-right (hidden on the last
  page), dot PageIndicator, NEXT button advances the pager (final page has no NEXT — its
  own CTA finishes instead).
  (2) Shown-once gating: UserPreferencesDataStore.onboardingComplete (new boolean key) +
  UserRepository get/setOnboardingComplete. Screen.Onboarding is now the NavGraph
  startDestination (route `onboarding?replay={replay}`); OnboardingViewModel exposes a
  3-state gate (Loading/ShowOnboarding/SkipToHome) so a completed user never sees a pager
  flash — SkipToHome fires onFinished() before any page renders. Finishing for real (not
  replay) writes onboarding_complete=true and navigates to Home with
  popUpTo(Onboarding){inclusive=true}; replay mode (from Settings) ignores the flag,
  always shows the pager, and just pops back to Settings on finish.
  (3) Settings → ABOUT gains a "Replay intro" row → Screen.Onboarding.createRoute(replay
  = true).
  (4) Home scouter gauge gains a small "?" (HelpOutline) IconButton, top-right of the
  gauge area → PowerLevelInfoSheet, a ModalBottomSheet explaining how Power Level is
  earned and listing all 6 SaiyanStage thresholds with the current one highlighted
  (▶ amber row) — answers "is 34,200 good?" for first-time users without leaving Home.
  No new dependencies (HorizontalPager + ModalBottomSheet are both already part of the
  existing Compose BOM/foundation).
  versionCode 26, versionName 0.15.0.
- [x] Sprint 20 — DBZ-styled session share card (v0.16.0): SessionCompleteScreen gains a
  SHARE button that renders a 1080×1350 portrait card and opens the Android share sheet
  (WhatsApp-first — plain ACTION_SEND image/png via FileProvider, no platform-specific SDK).
  (1) presentation/screens/session_complete/ShareCard.kt: pure offscreen Compose content —
  amber "⚡ SAIYAN STRONG" logo header, session title + long-form date, hero total volume
  (WeightFormatter.format, 92sp mono) + "POWER EARNED +X" in amber, a bordered Power Level
  card whose border/label color comes from a new private SaiyanStage.glowColor() mapping
  (BASE→white, SSJ1-3→amber, SSJ_GOD→red, ULTRA→neon-green — all existing SaiyanTheme
  tokens, nothing hardcoded), top-3 exercises by summed set volume with each one's best
  set, a real ScouterGauge at 10% alpha bleeding off the top-right corner as the "subtle
  scouter graphic," and a pinned "TRACKED WITH SAIYANSTRONG" footer (the growth-loop line
  — every share is free marketing).
  (2) presentation/components/ComposeCapture.kt: rememberComposeGraphicsLayer() — the
  project's Compose UI is pinned to 1.7.6 (via compose-bom 2024.12.01), which predates the
  official rememberGraphicsLayer() convenience function, so this hand-rolls it from
  LocalGraphicsContext.createGraphicsLayer()/releaseGraphicsLayer() (verified against the
  actual 1.7.6 AAR bytecode before writing, since this API surface isn't in training data
  for this exact version). SessionCompleteScreen renders ShareCardContent offscreen inside
  a CompositionLocalProvider(LocalDensity provides Density(1f)) (so 1.dp==1px → pixel-exact
  1080×1350 regardless of device density) wrapped in a zero-size clipToBounds() Box so nothing
  overflows onto the visible screen; a drawWithContent modifier records every draw pass into
  the GraphicsLayer. Tapping SHARE awaits two frames (withFrameNanos) for safety, then calls
  the suspend graphicsLayer.toImageBitmap().asAndroidBitmap().
  (3) util/SessionShareImageSaver.kt (new, mirrors UpdateInstaller.kt's FileProvider
  pattern): writes the PNG to cacheDir/shares/, wraps it via the existing
  com.saiyanstrong.fileprovider authority, fires ACTION_SEND with EXTRA_STREAM +
  FLAG_GRANT_READ_URI_PERMISSION through Intent.createChooser. res/xml/file_paths.xml
  gained a second cache-path entry (name="shares", path="shares/") alongside the updater's.
  SessionCompleteViewModel.onShare(bitmap) is the only new ViewModel surface — capture stays
  in the UI layer, file IO/Intent launch stays in the util layer, matching how
  UpdateInstaller is already used from ViewModels elsewhere.
  No new dependencies — GraphicsLayer/LocalGraphicsContext ship in the ui-graphics/ui
  artifacts already on the classpath.
  versionCode 27, versionName 0.16.0.
- [x] Sprint 21 — Play Store submission prep (v0.17.0): no new features — this sprint is
  entirely build/config/docs hardening ahead of a Play Console submission.
  (1) **DISTRIBUTION build flavors**: new `distribution` flavor dimension, two flavors —
  `github` (BuildConfig.DISTRIBUTION="github", keeps the self-updater) and `play`
  (BuildConfig.DISTRIBUTION="play", self-updater fully dark — Play policy forbids
  self-updating apps). Both flavors share the same applicationId and the same
  versionCode/versionName stream (no flavor-specific version overrides) — this is one
  app on two channels, not two separate installs. `HomeViewModel.checkForUpdate()`
  no-ops immediately when DISTRIBUTION != "github" (covers both its init-time call and
  the Settings retry button); HomeScreen's telemetry line and SettingsScreen's whole
  UPDATES section (plus the "Update API" debug row) are conditionally rendered on the
  same flag. The update banner on Home already self-gated for free since
  `updateAvailable` simply never gets set when the check never runs.
  (2) **Permission audit**: `WRITE_EXTERNAL_STORAGE` removed entirely — it was vestigial
  from the pre-v0.12.1 DownloadManager-based updater; the rewrite moved to
  cacheDir+FileProvider, which needs no storage permission, and grep confirmed zero
  remaining usages anywhere in app/src. `REQUEST_INSTALL_PACKAGES` moved out of the main
  manifest into `app/src/github/AndroidManifest.xml`, a flavor-specific manifest that
  only merges into github builds — verified via the actual merged manifests
  (`app/build/intermediates/merged_manifest/{flavor}Release/AndroidManifest.xml`) that
  play builds declare neither permission while github builds still declare
  REQUEST_INSTALL_PACKAGES. The remaining permissions in both flavors (WAKE_LOCK,
  ACCESS_NETWORK_STATE, RECEIVE_BOOT_COMPLETED, FOREGROUND_SERVICE,
  DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION) are auto-merged in by WorkManager itself
  (needed for the auto-backup job) and aren't something the app declares directly.
  (3) **R8/ProGuard hardening**: `app/proguard-rules.pro` created and wired into the
  release buildType (previously `isMinifyEnabled = true` had zero custom rules —
  release builds were relying entirely on whatever consumer-rules.txt each AAR happened
  to bundle). Verified library-by-library by decompiling the actual AARs in the Gradle
  cache rather than assuming: Room/Hilt/Coil ship their own consumer rules and needed
  nothing extra; `androidx.hilt:hilt-work` ships a `-keepnames @HiltWorker` rule
  covering BackupWorker already; `googleid`'s Bundle-based credential parsing is
  reflection-free so needs no rule (kept it anyway as cheap insurance). The real gap:
  **supabase-kt (auth-kt, storage-kt) and the whole kotlinx.serialization/Ktor chain
  ship literally zero consumer ProGuard rules** — confirmed by unzipping the AARs and
  finding no proguard.txt/consumer-rules.txt at all. Added the official
  kotlinx.serialization rule set for our own `data/backup/BackupPayload.kt` DTOs, plus
  a broad `-keep class io.github.jan.supabase.** { *; }` since the library's
  JSON-parsed models (UserInfo, UserSession, etc.) live entirely in library bytecode we
  don't control — verified in the R8 mapping.txt after a real `assembleGithubRelease`
  build that both `BackupPayload` and `UserSession`/`UserInfo` came through unrenamed
  and unremoved. **Not verified**: an actual signed release APK installed and exercised
  on a device — see the KNOWN GAP note below.
  (4) **Signing**: added a second signing config, `playRelease`, reading from a new
  `play-keystore.properties` (gitignored, same pattern as `keystore.properties`) so the
  eventual Play upload key stays fully separate from the GitHub-distribution keystore —
  a compromise of one never touches the other. Falls back to the GitHub keystore when
  `play-keystore.properties` doesn't exist yet (it doesn't, as of this sprint) purely so
  `assemblePlayRelease` still builds locally for verification; **the user must create
  play-keystore.properties pointing at a real, dedicated Play upload keystore before
  ever uploading a playRelease build to Play Console** — a shared debug/GitHub key
  reaching Play Console would be a real security mistake, not just a style nit.
  (5) **Docs**: `PRIVACY_POLICY.md` (local-first storage, what the optional Supabase
  backup uploads and why, no ads/tracking, permission-by-permission rationale, contact
  via GitHub Issues) — flagged as a real compliance gap: Play's Account Deletion
  requirement (apps with sign-in need an in-app *and* web-reachable deletion path) isn't
  fully met yet, since there's no self-service "delete my cloud backup" flow, only a
  support-request path. `store/LISTING.md` (short description, 77/80 chars; full
  description, ~3.6k/4000 chars) built around "Log sets. Earn Power. Evolve."
  `store/play_store_icon_512.png` — flat 512×512 Play hi-res icon, composited from the
  existing adaptive icon's gradient background + barbell/scouter foreground layers via
  a PowerShell System.Drawing script (no image-gen tooling used or needed — the
  in-app/launcher adaptive icon from Sprint 8 was already final, this is just the
  separate flat export Play's listing page requires).
  KNOWN GAP: both `assembleGithubRelease` and `assemblePlayRelease` build clean with R8
  and the manifest/BuildConfig differences were verified directly, but nothing here was
  installed and run on a real device or emulator this session — "release build runs
  identically to debug" is unverified beyond compiling and the R8 mapping-file spot
  checks described above. Do a real install-and-test pass (sign-in, backup/restore,
  session share, exercise photos, updater on the github flavor) before trusting a
  release build in production.
  versionCode 28, versionName 0.17.0.
- [x] Coach Mode (v0.18.0) — the monetization tier, built as 7 incremental slices per
  SPEC.md, each independently verified and committed. Full stack: Postgres schema on the
  existing `barbell-io` Supabase project, Paddle subscription billing, and the client-side
  Coach Dashboard/invite/template-push UI.
  (1) **Schema + RLS** (Slice 1, migration 0001): `profiles` gains
  `coach_entitlement_active`/`coach_entitlement_expires_at`/`paddle_subscription_id`/
  `paddle_customer_id` (additive — this Supabase project turned out to already have an
  unrelated `profiles` table + 5 empty scaffolding tables from something else; none of
  those were touched). `is_coach()` is the single entitlement-check function, backed by
  role='coach' AND entitlement_active AND not expired — every client-side gate calls this,
  nothing re-implements the check. New tables: `coach_invite_codes`, `coach_athletes`,
  `coach_pushed_templates`, each with RLS plus BEFORE UPDATE triggers restricting an
  athlete to exactly the one state transition they're allowed (revoke / accept — never
  reassigning `coach_id`). Along the way, found and fixed a real pre-existing hole: the
  original `profiles` table had a permissive UPDATE policy letting any signed-in user set
  `role='admin'` on themselves; `profiles` is now client-read-only, writable only via the
  service role (the webhook).
  (2) **Client entitlement plumbing** (Slice 2): added `postgrest-kt` (verified against
  actual 3.1.4 bytecode before use). `IsCoachUseCase` → `CoachRepository.isCoach()` →
  `is_coach()` RPC is the only gating path anywhere in the app. Settings shows live COACH
  MODE status for signed-in users.
  (3) **Invite/consent/linking** (Slice 3, migration 0002): `profiles.email` added
  (populated server-side via the sign-up trigger — Google Sign-In never fills
  display_name, and profiles has no client-writable columns after the Slice 1 fix) plus a
  `linked_profile_public` view (`security_invoker`, id/email/display_name only) so a
  linked coach/athlete never sees the other side's billing columns. New
  `CoachSettingsScreen`: coaches generate/share an 8-char invite code; any signed-in user
  can redeem one behind an explicit consent dialog; "Linked Coaches" list with revoke.
  (4) **Coach Dashboard** (Slice 4): athlete list (last session, this-week volume, Saiyan
  stage, red flag at 7+ days quiet) built by downloading and decoding each linked
  athlete's existing cloud backup (`BackupSerializer.decode()` — never `restore()`, so a
  coach's device never writes an athlete's data locally) rather than a new sync table.
  Tapping an athlete opens a read-only session history reconstructed from the same
  payload. KNOWN GAP: no per-exercise e1RM progression charts for athletes (session-level
  history and best-set breakdown only) — a reasonable follow-up, not built this round.
  (5) **Push templates to athletes** (Slice 5): Room DB v6→7 adds
  `templates.is_from_coach` (threaded through `BackupSerializer`/`BackupPayload` too, so
  it survives cloud backup/restore) for a permanent "FROM COACH" badge. Coach picks one of
  their own existing templates from `AthleteDetailScreen`; athlete sees a "FROM YOUR
  COACH" banner on the Workout tab and accepts it into their own MY TEMPLATES.
  `AcceptPushedTemplateUseCase` is the one place that orchestrates across both
  `CoachRepository` and `TemplateRepository` — repositories never call each other.
  (6) **Paddle checkout + entitlement sync** (Slice 6): new "SaiyanStrong Coach" Paddle
  product (monthly €12, annual €120) created alongside the pre-existing unrelated "Zona X
  Premium" product in the same vendor account — nothing there was touched.
  `supabase/functions/paddle-webhook` verifies Paddle's HMAC signature, maps the event to
  a Supabase user via `custom_data.supabase_user_id` (set at checkout time), writes
  entitlement via the service role key, then re-queries and verifies the write actually
  landed before returning success — the payment-reliability rule, not skipped. Checkout
  itself is a static page (`docs/checkout.html` + `checkout-success.html`, Paddle.js
  overlay) hosted on GitHub Pages — enabled for this repo, now also solves the
  PRIVACY_POLICY.md hosting gap from the Play-prep sprint. The app never processes
  payment in-app on either flavor; `CoachSettingsScreen`'s "BECOME A COACH" section just
  opens the web page with the signed-in user's id.
  (7) **Entitlement reconcile** (Slice 7, migrations 0003–0004): `reconcile-entitlements`
  Edge Function runs daily via pg_cron, lists Paddle's active subscriptions (a new
  read-only `saiyanstrong-reconcile` Paddle API key, Subscriptions:Read only — **expires
  Oct 7, 2026, needs manual rotation**), compares against Supabase entitlements, flags
  mismatches into `entitlement_reconcile_flags` (service-role-only, no RLS grants at
  all) without ever auto-correcting anything. First design attempt (a custom shared
  secret stored via `vault.create_secret()` typed into the SQL Editor) was correctly
  blocked mid-session — the raw value would have sat in the editor's saved query history
  indefinitely. Redesigned instead: the function keeps Supabase's own "Verify JWT" gate
  ON (unlike paddle-webhook) and the cron job authenticates with the project's anon key,
  safe to commit since it's public by design and already ships inside the compiled app.
  Deployment was also interrupted mid-slice by a confirmed Supabase platform incident
  (dashboard hangs, verified via status.supabase.com) — waited it out rather than working
  around it.
  KNOWN GAPS carried forward, not silently dropped: (a) the actual Paddle purchase flow
  has never been exercised against a real card — this is a live production Paddle
  account, so a real test means either a real charge or standing up Paddle sandbox
  separately; (b) the Play-flavor billing-policy question from SPEC.md §7 (web checkout
  satisfies "no in-app payment processing," confirmed acceptable) is resolved, but Play
  Console submission itself is still the unfinished item from the Sprint 21 Play-prep
  KNOWN GAP, unchanged by this feature; (c) reconcile function has been deployed and
  scheduled but not yet manually invoked end-to-end — first real run is the scheduled
  03:00 UTC cron fire, worth checking `entitlement_reconcile_flags` + function logs after.
  versionCode 29, versionName 0.18.0.
- [x] Bug fix (v0.18.1): Power Level stayed inflated after deleting sessions from History
  (a user reported seeing Power Level 19,971 with History showing "NO SESSIONS LOGGED
  YET" after deleting everything). Root cause: `CompleteSessionUseCase` incremented a
  separate `lifetimePowerEarned` counter in DataStore on every finished session, but
  nothing ever decremented it when a session was deleted (`HistoryViewModel.deleteSession`
  and `SessionCompleteViewModel.onDeleteSession` both called
  `sessionRepository.deleteSession()` directly) — the counter only ever went up,
  permanently drifting from reality.
  Real fix, not a patch: Power Level is now derived live from `SUM(sessions.power_earned)`
  via a new `SessionDao.getTotalPowerEarned()` query, not from the separately-maintained
  counter — `GetEvolutionStageUseCase` sources from `SessionRepository` instead of
  `UserRepository`. This self-heals any already-corrupted install with no reset step
  needed (0 sessions → 0 power, automatically) and eliminates the whole bug class going
  forward, since nothing needs to remember to keep a counter in sync. Same latent bug
  existed in the Coach Dashboard (Slice 4) — `CoachRepositoryImpl.getAthleteSummaries()`
  was trusting an athlete's backed-up `lifetimePowerEarned` field, which could be
  corrupted by this exact bug on their device too; now sums `payload.sessions` directly
  instead. Added `DeleteSessionUseCase` (orchestrates `SessionRepository` +
  `UserRepository`, subtracting the deleted session's power from the legacy DataStore
  counter too, clamped at 0) so the vestigial counter — still kept for
  `BackupPayload.lifetimePowerEarned` backup-format compatibility, no longer read for
  display — doesn't drift either, even though nothing authoritative depends on it anymore.
  versionCode 30, versionName 0.18.1.
- [x] Sprint 22 — editable, fully-detailed session results (v0.19.0): user feedback was
  that SessionCompleteScreen (also the read-only view opened from History) only showed a
  best-set summary per exercise ("1 sets · 5 reps — BEST 60kg") with no way to see or
  correct individual sets after the fact.
  (1) Data layer: `SetLogDao.update`/`deleteById` + `SessionDao.updateTotals` added.
  `SessionRepository`/`SessionRepositoryImpl` gain `updateSet`/`deleteSet`, both
  transactional (`AppDatabase.withTransaction`) and both end by recomputing the parent
  session's `total_volume_kg`/`power_earned` from every remaining set via
  `CalculatePowerLevelUseCase.sessionPowerGained` — same pattern `CoachRepositoryImpl`
  already used for deriving power from raw sets, so an edited/deleted set can never leave
  the session's stored totals stale or double-counted.
  (2) `ExerciseRow` (SessionCompleteViewModel) now carries the full `sets: List<SetLog>`
  for its exercise, not just the aggregated best/e1RM numbers. New `onEditSet`/
  `onDeleteSet` ViewModel functions call straight through to the repository (matching the
  existing `onTitleChange`/`updateTitle` precedent of simple pass-through ops bypassing a
  dedicated use case).
  (3) UI: new `ExerciseResultCard`/`EditableResultSetRow` (session_complete/
  SessionResultsSection.kt) render every logged set per exercise — SET/KG/REPS row,
  inline-editable KG/REPS (BasicTextField, select-all-on-focus, ±step chips while
  focused), tap SET number to toggle failure, long-press a row for a delete
  ConfirmDialog — reusing the exact interaction language ActiveWorkoutScreen already
  taught users during a live workout, just now also available after DONE and from
  History (History → session card tap already routed here; no History changes needed).
  (4) Extracted `SetCell`/`StepperRow` out of ActiveWorkoutScreen.kt into shared
  `presentation/components/SetInputCell.kt` (identical behavior, now reused by both
  screens instead of duplicated) — incidental cleanup, not a rewrite; trimmed
  ActiveWorkoutScreen.kt from 792→707 lines in the process.
  KNOWN GAP: not device/emulator-tested this session (no device available) — verified via
  `assembleGithubDebug` compiling clean only. Test the edit/delete-set flow on a real
  session before trusting it fully; also note repeated set edits on a very large session
  are O(n) per edit (re-reads every set to recompute totals) — fine at real-world set
  counts, would need a SUM query instead of the Kotlin-side fold if that ever mattered.
  versionCode 31, versionName 0.19.0.
- [x] Power Level base changed to 0 (v0.19.1): `BASE_POWER` was a `9_001` "over 9000" easter
  egg added into every user's total from Phase 1 onward (`getPowerLevel` = `BASE_POWER +
  lifetimePowerEarned`). User feedback: prefer starting from 0 so the number and stage
  thresholds map directly onto power actually earned. Changed `CalculatePowerLevelUseCase.
  BASE_POWER` to `0` — no other logic changes needed, since it was already a single
  additive constant read at display time (not stored per-session), so every screen that
  shows Power Level picks up the new baseline immediately with no migration. Updated the
  onboarding "EARN POWER" demo animation (`OnboardingScreen.kt` `EarnPowerPage`), which had
  `9_001 + 25_199 * progress` hardcoded to land inside the Super Saiyan band at its 0.68
  demo progress — replaced with `35_000 * progress` so the demo still lands inside the
  same Super Saiyan (20,000–50,000) band, just re-based from 0. The launcher icon artwork
  itself still shows "POWER:9001" as a baked-in scouter aesthetic graphic (Sprint 8) — that
  is static image asset text, unrelated to this runtime constant, and was left untouched.
  versionCode 32, versionName 0.19.1.
- [x] Sprint 23 — rest timer sound cues + RPE entry (v0.20.0), per SPEC.md (both features
  approved via clarifying questions before building — synthesized sounds, bottom-sheet RPE
  picker, active-workout-only scope, RPE editable on both pending and already-logged rows).
  (1) `util/RestTimerSoundPlayer.kt` (new, `@Singleton`): `playTick()` via
  `ToneGenerator(STREAM_MUSIC, TONE_PROP_BEEP2)`; `playGong()` via a hand-rolled `AudioTrack`
  playing a procedurally generated ~900ms PCM buffer (two detuned low sine partials + an
  exponential-decay envelope) — no bundled audio assets, no licensing/sourcing question, no new
  permissions. Both use `STREAM_MUSIC` deliberately (not `STREAM_ALARM`) so a silenced/media-muted
  phone stays silent.
  (2) `ActiveWorkoutViewModel.startRestTimerFrom` — the existing countdown coroutine — now calls
  `playTick()` when `secondsLeft == 3` and `playGong()` right after the `downTo 1` loop completes
  naturally; cancellation (SKIP, or restarting via `onAdjustRestTimer`) throws
  `CancellationException` mid-`delay`, so an interrupted countdown never fires the gong — no
  extra guard needed, it fell out of the existing coroutine shape for free.
  (3) Mute toggle: `UserPreferencesDataStore.restTimerSoundsEnabled` (boolean key, default true) +
  `UserRepository`/`Impl` get/set, following the exact `useFemaleDotsFormula`/`defaultRestSeconds`
  precedent. Settings TRAINING section gains a tap-to-toggle "Rest timer sounds" ON/OFF row,
  same interaction language as the existing DOTS-formula row right above it.
  (4) `presentation/components/RpeBottomSheet.kt` (new): `ModalBottomSheet` with the reference
  screenshot's explanatory line + a 5-column chip grid (6, 6.5, 7, 7.5, 8, 8.5, 9, 9.5, 10) plus
  a "NO RPE" clear row. `SetLog.rpe`/`set_logs.rpe` already existed end-to-end since Phase 1 —
  this was purely a UI gap; `PendingSetRow.logSet()` was hardcoding `onLogSet(kg, r, null,
  isFailure)`, now passes the picked value.
  (5) Both `PendingSetRow` and `CompletedSetRow` (ActiveWorkoutScreen.kt) gain a small "+ RPE" /
  "RPE 8.5" chip below the SET/KG/REPS row, tapping it opens `RpeBottomSheet`; selecting a value
  updates local state immediately for pending rows, and calls `onEdit(...)` immediately for
  completed rows (same "commit on change" behavior the failure-toggle and steppers already use).
  `CompletedSetRow.onEdit` and `ActiveWorkoutViewModel.onEditSet` both extended with an `rpe:
  Float?` parameter threaded alongside the existing weight/reps/failure fields.
  KNOWN GAP: not device/emulator-tested this session — verified via `assembleGithubDebug`
  compiling clean only. The gong/tick tone character (frequencies, envelope, duration) is a
  first-pass guess with no way to preview audio without a real device this session — flagged in
  SPEC.md as something to tune after hearing it once. Test the full flow (timer running to
  completion, SKIP suppressing the gong, mute toggle, RPE picker on both pending and completed
  rows, RPE surviving through to the exercise detail HISTORY tab) on a real device before fully
  trusting it.
  versionCode 33, versionName 0.20.0.
- [x] Sprint 24 — RPE-based progression hints (v0.21.0), per SPEC.md: since RPE entry now exists
  (Sprint 23) but nothing read it back, the PREVIOUS column in the active workout stayed a plain
  readout. Closed that loop with a real autoregulation hint, not a guess.
  (1) `domain/util/RpeChart.kt` (new, pure object): the standard published RTS/Tuchscherer
  %1RM-by-RPE table (12 rep rows × 9 RPE columns, 6.0–10.0 in 0.5 steps).
  `percentOf1Rm(reps, rpe)` clamps reps to 1..12 and RPE to 6.0–10.0 (documented, explicit
  approximations, not silent ones); `estimateTrue1Rm(weightKg, reps, rpe)` backs out an estimated
  true 1RM from *any* logged set, not just an AMRAP one like the existing Epley-based
  `EstimateOneRepMaxUseCase` (left completely untouched — this is additive, not a replacement).
  (2) `domain/model/LoadSuggestion.kt` (sealed class: `MoreWeight`/`MoreReps`/`Hold`/`EaseOff`) +
  `domain/usecase/SuggestNextLoadUseCase.kt`: reads the previous set's RPE and applies a real
  coaching rule, not a fixed percentage-progression scheme — RPE ≤8 → more weight at the same
  reps (targeting RPE9 next time); RPE 8.5–9 → **one more rep** if reps ≤6 (the gentler
  progression at lower rep counts) else a small weight bump (adding a whole rep at already-high
  rep counts is the bigger relative jump, not the safer one); RPE9.5 → hold; RPE10 → ease off.
  No previous RPE recorded → returns `null`, existing plain PREVIOUS text is unchanged. Weight
  suggestions round to the exercise's existing step convention (2.0kg dumbbell/kettlebell, 2.5kg
  else) and are floored to strictly exceed the previous weight (a monotonic-table rounding-edge
  guard, not expected to trigger in practice since targeting a harder RPE than what was actually
  logged is always heavier on this chart).
  (3) `ActiveWorkoutScreen.kt`: `PendingSetRow`/`CompletedSetRow` compute the suggestion from
  their existing `previousSet` prop (`remember(previousSet, stepKg) { ... }`, `
  SuggestNextLoadUseCase` instantiated inline — a zero-dependency pure class, no Hilt/ViewModel
  plumbing needed) and render it as a second `NeonGreen` line under the existing PREVIOUS text —
  "100kg × 5 @9" / "→ try 6 reps". No changes to `ExerciseDetailScreen`, `HistoryScreen`,
  `SessionCompleteScreen`, or any DOTS/big-three calculation — scoped to the active workout only,
  per spec.
  (4) First real unit tests in this project: `app/src/test/java/com/saiyanstrong/domain/`
  (`RpeChartTest.kt`, `SuggestNextLoadUseCaseTest.kt`, 16 tests total, all passing via
  `testGithubDebugUnitTest`) — added `junit:junit:4.13.2` as `testImplementation` (version
  catalog). Pure-function domain logic with zero Android dependencies made this the first
  genuinely test-friendly code in the project; every other sprint's verification stays
  manual/build-only as before.
  KNOWN GAP: not device/emulator-tested this session — the math itself is now unit-tested and
  verified correct, but the actual on-screen rendering (second PREVIOUS line, real RPE-logged
  history feeding it) has not been eyeballed on a device. Hint wording is a first pass per
  SPEC.md, adjustable once seen.
  versionCode 34, versionName 0.21.0.
- [x] Sprint 25 — velocity-based training (VBT) foundation, per SPEC.md (v0.22.0): this is
  deliberately **half a feature**, per your own choice when scoping it — the physics engine and
  a place to store results, not a working camera feature yet. Nothing changed visibly in the app.
  Real bar-marker tracking and the camera recording screen need a real device/real footage to
  build honestly and are explicitly deferred (see SPEC.md §8 for exactly where this picks up).
  (1) `domain/model/BarPathSample.kt` (tracked marker position + timestamp), `VelocityZone.kt`
  (the Bryan Mann VBT zone table — Absolute Strength/Strength-Speed/Speed-Strength/Speed
  Accelerative/Speed Max, population-level and explicitly documented as an approximation, not
  lift-specific), `BarPathAnalysis.kt` (the computed result: peak/mean velocity, peak/mean power,
  range of motion, bar-path deviation, zone).
  (2) `domain/usecase/AnalyzeBarPathUseCase.kt`: pure physics, zero Android dependencies. Converts
  pixel positions to real-world meters (with the up/down image-coordinate inversion handled and
  specifically unit-tested, since it's exactly the kind of sign-flip bug that's invisible without
  a test), computes instantaneous velocity/acceleration/force (`F = m·(g+a)`, mass from the
  set's logged `weightKg`)/power per frame pair, and reports `meanConcentricVelocityMs` as total
  displacement ÷ total time (the actual VBT "MCV" metric — not an average of instantaneous
  velocities, a different and wrong number). Fixed a real alignment bug during development: an
  early version silently dropped zero-`Δt` frame pairs mid-loop, which would have desynced the
  velocity/power arrays from the sample window by index on any duplicate-timestamp frame; fixed
  by deduplicating timestamps up front so every consecutive pair is guaranteed `Δt > 0`, removing
  the skip-logic (and the bug) entirely.
  (3) Room v7→8 (`MIGRATION_7_8`): new `bar_path_metrics` table (own table, not nullable columns
  bolted onto `set_logs`, since this data only exists for sets recorded with the not-yet-built
  camera flow), FK CASCADE to `set_logs`, unique index on `set_log_id`. New
  `BarPathMetricsEntity`/`BarPathMetricsDao`, `domain/repository/BarPathRepository.kt` +
  `BarPathRepositoryImpl` (its own repository, matching the one-repository-per-concern pattern
  already used for `TemplateRepository`/`ExerciseMediaRepository`), bound in `RepositoryModule`.
  (4) 11 new unit tests (`AnalyzeBarPathUseCaseTest.kt`, alongside the RPE tests from Sprint 24) —
  hand-computed synthetic sample lists: constant-velocity rep, a sticking-point profile (verifying
  peak velocity reflects the fastest instant, not an average), coordinate-inversion sign checks,
  range-of-motion/bar-path-deviation against known values, and the &lt;2-sample degenerate case.
  Brought the "Room schema (source of truth)" reference section in CLAUDE.md up to date while
  touching schema — it had drifted stale since v0.13.0 (still said "Room DB version: 5").
  KNOWN GAPS, explicitly deferred, not forgotten (SPEC.md §8 has the full list): no calibration
  UI, no CameraX recording screen, no actual marker-tracking algorithm, no rep-window detection,
  no UI anywhere showing this data, and `BackupSerializer`/`BackupPayload` do not yet include
  `bar_path_metrics` — harmless today since nothing populates the table yet, but must be added
  before this feature goes live or a backup/restore would silently drop real velocity data.
  versionCode 35, versionName 0.22.0.
- [x] Sprint 26 — VBT camera capture + marker tracking (v0.23.0): closes out SPEC.md §8 on top of
  Sprint 25's physics/schema foundation, per your explicit instruction to build it now rather than
  wait for a device session. **Read the KNOWN GAP at the end of this entry before trusting any
  number this produces** — the tracking algorithm itself is unverified against real footage.
  (1) CameraX added (`camera-core`/`camera2`/`lifecycle`/`video`/`view` 1.4.0) — first native
  camera dependency in this project. `CAMERA` permission + `android.hardware.camera.any`
  (`required=false`, so devices without a camera can still install) added to the manifest.
  `util/barpath/BarPathVideoRecorder.kt`: thin wrapper — binds `Preview`+`VideoCapture` to a
  `PreviewView` via `ProcessCameraProvider`, records silently (no audio track — one less
  permission, audio isn't used for anything) to a cache file.
  (2) `util/barpath/MarkerColorMatcher.kt`: pure Kotlin RGB→HSV conversion + thresholding (no
  `android.graphics.Color` dependency, so the *entire* color-matching pipeline including the RGB→
  HSV math is unit-testable without Robolectric) — tuned for a bright magenta/pink marker (hue
  300–345°, sat/value floors to reject skin tones and gray plates). 11 new unit tests covering
  known-color conversions and true/false-positive cases (skin tone, desaturated pink, dark gray
  plate). `util/barpath/BarPathFrameTracker.kt`: extracts frames via `MediaMetadataRetriever`
  (33ms/~30fps sampling, frames downscaled 4× before pixel-scanning for speed), finds the
  marker's centroid per frame (rejects frames with too few matching pixels rather than guessing),
  returns a `List<BarPathSample>` feeding directly into last sprint's `AnalyzeBarPathUseCase`.
  (3) `presentation/screens/barpath/BarPathCaptureScreen.kt` + `BarPathCaptureViewModel.kt`: a
  4-step flow — RECORD (camera preview + record/stop) → CALIBRATE (tap two points on the first
  frame + enter their real-world distance in cm — a plate diameter or the bar sleeve) → PROCESSING
  (frame extraction + tracking + physics, off the main thread) → RESULTS (peak/mean velocity,
  zone, peak/mean power, ROM, bar path deviation) → SAVE writes to `BarPathRepository`. MVP scope:
  one rep per recording (the whole clip is treated as a single concentric phase) — automatic
  multi-rep segmentation is still a documented future item, not built.
  (4) Entry point: `ExerciseLogCard`'s existing ⋮ menu (REST TIMER / REMOVE EXERCISE) gains
  "RECORD BAR PATH (SET n)" for the exercise's most recently logged set, only shown once at least
  one set exists. New route `Screen.BarPathCapture` (`bar_path_capture/{setLogId}/{weightKg}`),
  hidden from the bottom nav bar like `ActiveWorkout`/`SessionComplete`.
  (5) Closed the backup gap flagged at the end of Sprint 25: `BackupPayload` gains
  `barPathMetrics: List<BarPathMetricsDto> = emptyList()` (defaulted, so older backup JSON without
  this field still decodes — same pattern as `TemplateDto.isFromCoach`), `BackupSerializer`
  reads/writes/restores it, `BarPathMetricsDao` gained `getAll`/`insertAll`/`deleteAll` to support
  it. A backup/restore cycle no longer silently drops recorded velocity data.
  KNOWN GAP — the important one: **the actual marker-tracking algorithm has not been run against
  a single real video this session.** `MarkerColorMatcher`'s pure color math is unit-tested and
  correct on its own terms; `BarPathFrameTracker`/`BarPathVideoRecorder`/the whole CameraX binding
  path compile but are unverified — real gym lighting, real marker visibility, real motion blur,
  and CameraX's actual runtime behavior on a physical device are all unknowns until this is tried
  against one real recorded lift. Treat every number this pipeline produces as untrusted until
  that happens. Also not built: automatic multi-rep segmentation (one recording = one rep for
  now), any UI surfacing saved `BarPathAnalysis` data back on `SessionCompleteScreen`/
  `ExerciseDetailScreen` (it saves, but nothing displays it yet), and the personal
  load-velocity-profile upgrade over the generic Bryan Mann zone table (SPEC.md §8, still future).
  versionCode 36, versionName 0.23.0.
- [x] Sprint 27 — VBT results UI (v0.24.0), per SPEC.md: closes the display gap from the last two
  sprints — `BarPathAnalysis` has been saveable since v0.22.0 but nothing read it back until now.
  Lower-risk than the camera/tracking sprint — pure UI wiring over already-unit-tested logic.
  (1) Real plumbing gap fixed first: `ExerciseSetHistory`/`SetWithDate`/`SetLogDao
  .getHistoryForExercise` never carried the set's own id, so there was no way to join a history
  row against `bar_path_metrics` (keyed by `set_log_id`). Added `id`/`setLogId` through the whole
  chain (query → DAO projection → domain model → repository mapper) — additive, no other caller
  of `ExerciseSetHistory` broke.
  (2) Batch lookup over per-row subscriptions: `BarPathMetricsDao.getForSetLogIds` +
  `BarPathRepository.getBarPathMetricsForSets(List<Long>): Flow<Map<Long, BarPathAnalysis>>` —
  both `SessionCompleteViewModel` and `ExerciseDetailViewModel` fetch once for all relevant set
  ids via `flatMapLatest`, not N independent Flows.
  (3) `SessionCompleteScreen`: a tracked set (one with saved `BarPathAnalysis`) shows a small ⚡
  badge next to its KG/REPS cells; tapping expands an inline detail block (zone, peak/mean
  velocity, peak/mean power, ROM, bar path deviation) below the row, same "expand below" language
  the KG/REPS steppers already use. Untracked sets render byte-for-byte as before.
  (4) `ExerciseDetailScreen`: new `internal fun buildVelocityChart` (top-level, not a ViewModel
  method, specifically so it's unit-testable without touching Hilt/SavedStateHandle) picks the
  heaviest tracked set per session and plots its mean concentric velocity — same "best of session"
  convention `weightChart`/`e1RmChart` already use. Reuses the existing `ChartCard`/
  `DetailLineChart` composables verbatim; the new "BAR SPEED" card only appears once ≥2 sessions
  have tracked data, so exercises nobody's recorded yet look untouched. 5 new unit tests
  (`ExerciseDetailViewModelTest.kt`) covering the "heaviest tracked set wins, even if an untracked
  set was heavier" rule and chronological ordering.
  KNOWN GAP unchanged from Sprint 26: this displays whatever the marker-tracking pipeline
  produces, and that pipeline is still unverified against real footage. This sprint made the
  *data* visible, not the *tracking* trustworthy — those are still two separate open items.
  versionCode 37, versionName 0.24.0.
- [x] Sprint 28 — calibration scroll fix + standalone bar path analysis + free/Coach quota
  (v0.25.0): a real device test surfaced a genuine bug and a real UX gap, fixed together.
  (0) **Calibration screen scroll fix**: after recording and tapping the two calibration
  points, the reference-length field and ANALYZE button were unreachable. Root cause:
  `CalibrationStep`'s outer `Column` had no scroll and the portrait video frame preview
  (`fillMaxWidth().aspectRatio(...)`) consumed the whole viewport height on a tall clip,
  pushing the rest of the screen below the fold with no way to reach it. Fixed: capped the
  frame preview to `heightIn(max = 420.dp)` and wrapped the step in `verticalScroll`. Not a
  tracking/logic bug — `BarPathCaptureViewModel.onConfirmCalibration` was already correct and
  reachable, just not visible. While diagnosing this the user separately reported a genuine
  discoverability gap: no way to find bar path capture outside an active workout. That's the
  rest of this sprint.
  (1) **Schema**: Room v8→9 (`MIGRATION_8_9`, table-recreate — SQLite can't alter `NOT NULL`/
  drop a unique index in place). `bar_path_metrics.set_log_id` is now nullable; gained
  `exercise_id` (NOT NULL) and `created_at_ms` (NOT NULL), backfilled for existing rows via a
  `set_logs → exercise_logs` join. The old unique index on `set_log_id` is dropped — SQLite
  partial unique indexes aren't expressible via Room's `@Index`, so "one bar-path row per set"
  for the existing linked flow is now enforced in `BarPathRepositoryImpl.saveBarPathMetrics`
  (delete-then-insert) instead of the DB layer, a deliberate simplification, not an oversight.
  (2) **Repository**: `BarPathRepository` gained `saveFreestandingBarPathMetrics`,
  `getFreestandingAnalysesForExercise`, `getFreestandingCountThisMonth` (new
  `TimestampedBarPathAnalysis` — a freestanding row has no set to hang a date off of, so it
  carries its own timestamp). `GetBarPathQuotaUseCase` (mirrors `IsCoachUseCase`'s "one shared
  check" precedent) combines the live monthly count with `IsCoachUseCase` into a `BarPathQuota`;
  the count is derived from `COUNT(*) WHERE created_at_ms >= monthStart`, never a separately
  maintained counter — the same fix pattern as the Power Level drift bug (v0.18.1). Free limit:
  5/calendar month; Coach entitlement (existing, reused as-is — no new Paddle product) =
  unlimited.
  (3) **Home card**: new `BarPathCard` on `HomeScreen` (after `BodyWeightCard`) shows
  "X/5 analyses this month" or "UNLIMITED · COACH"; NEW ANALYSIS opens the existing
  `ExercisePickerSheet` (reused verbatim) when quota allows, or a `ConfirmDialog`-based upsell
  pointing at `CoachSettingsScreen` when exhausted. `HomeViewModel` gained `exercises` and
  `barPathQuota` StateFlows.
  (4) **Capture flow, standalone mode**: `Screen.BarPathCapture` route changed shape
  (`bar_path_capture?exerciseId={}&setLogId={}&weightKg={}`, sentinel `-1` for the latter two
  matching the existing `templateId=-1` convention) — the workout ⋮-menu path is unchanged
  behaviorally, just now also passes `exerciseId` (threaded through
  `ActiveWorkoutScreen`/`ExerciseLogCard`'s `onRecordBarPath` callback, which gained an
  `exerciseId` parameter). `BarPathCaptureViewModel.isStandalone = setLogId <= 0`.
  `RecordingStep` gains a RECORD/IMPORT FROM GALLERY choice, standalone-only — gallery import
  uses `ActivityResultContracts.PickVisualMedia` (Android Photo Picker, no storage permission)
  and a new `util/barpath/BarPathVideoImporter.kt` copies the picked `content://` Uri to a
  cache file (mirrors `SessionShareImageSaver`'s existing cache-copy pattern in reverse) since
  `MediaMetadataRetriever`/`BarPathFrameTracker` both need a real path. `CalibrationStep` gains
  a "Weight lifted (kg)" field, standalone-only, validated the same way `referenceLengthCm`
  already is.
  (5) **ExerciseDetailScreen**: `buildVelocityChart` (Sprint 27) is unchanged; new pure
  `mergeVelocityChart` folds in freestanding analyses (keyed by their own timestamp, not a
  session) so the existing "BAR SPEED" chart card picks up standalone-recorded data for free,
  including exercises with freestanding-only tracked data and no session history at all.
  (6) **Backup**: `BarPathMetricsDto` gained `exerciseId`/`createdAtMs` (both defaulted so
  pre-v0.25.0 backups still decode); `BackupSerializer.restore` backfills a missing
  `exerciseId` from the payload's own `setLogs`/`exerciseLogs` lists (in-memory join, no extra
  DB query needed since those are already loaded for the restore).
  (7) Unit tests: `GetBarPathQuotaUseCaseTest` (3 tests, pure `computeBarPathQuota` extracted
  for testability without faking the repository chain) + 2 new `ExerciseDetailViewModelTest`
  cases for `mergeVelocityChart`.
  KNOWN GAP unchanged: the marker-tracking pipeline itself is still unverified against real
  footage — this sprint adds more ways to trigger it (gallery import, standalone entry), not
  less risk on that front. Real-device testing of the now-fixed calibration flow, gallery
  import, and the Home card end-to-end is still owed before trusting any of this in production.
  Also not built: any UI listing past freestanding analyses directly (they surface only via the
  ExerciseDetailScreen velocity chart, per spec — no dedicated history list this sprint).
  versionCode 38, versionName 0.25.0.
- [x] First real-footage test + marker-tracking fix (v0.25.1): this is the milestone the VBT
  feature has been waiting on since Sprint 26 — a real recorded lift, run end to end through
  record → calibrate → track → analyze. It "worked" in the sense of not crashing, but the
  numbers were nonsense: peak velocity 13.34 m/s (world-class bar speed tops out ~2 m/s), peak
  power 916,357 W (human peak output tops out a few thousand watts), mean concentric velocity
  0.00 m/s despite a nonzero peak, bar path deviation 33.7cm (very jittery). That exact
  signature — huge peak, ~zero mean, high deviation — means the tracked centroid jumped to a
  false-positive match somewhere else in frame for one instant and then returned close to
  where it started.
  Root cause, found by inspection (not yet re-verified on device): `BarPathFrameTracker.
  findMarkerCentroid` averaged *every* pixel in the frame matching the color threshold into
  one centroid, regardless of whether they were spatially contiguous. The test video's
  background had other pink/magenta-ish objects (a bucket, a towel) in frame — if any of them
  passed `MarkerColorMatcher`'s threshold even briefly, the averaged centroid snapped toward
  it, producing exactly this kind of spurious one-frame velocity spike.
  Fix: connected-component blob detection (`findBlobs`, 4-connected BFS flood fill over the
  match mask) replaces the naive whole-frame average, and `chooseTrackedBlob` picks whichever
  blob is nearest to the previous frame's tracked position once tracking has started (falling
  back to the largest blob to seed the very first frame) — a real marker can't teleport across
  a room in 33ms, so nearest-neighbor tracking rejects most false positives for free. Both
  functions are pure top-level `internal fun`s (no `Bitmap`/Android dependency) specifically so
  this exact failure mode is unit-testable going forward — 6 new tests in
  `BarPathFrameTrackerTest.kt`, including one that directly encodes the bug ("a small nearby
  blob wins over a large but distant one").
  Also fixed a real UX gap flagged in the same test: gallery import + first-frame extraction
  had no loading indicator, so the screen looked frozen for several seconds. `BarPathCaptureUiState`
  gained `isPreparingVideo`; `BarPathCaptureScreen` shows a dimmed overlay + spinner during that
  window (the existing PROCESSING step's spinner already covered the tracking/analysis phase).
  **Not built**: real-time/live tracking during recording (analyzing camera preview frames as
  they're captured, rather than post-processing the saved clip) — this was suggested by the
  user as a way to avoid the wait entirely, but it's a materially different architecture
  (CameraX `ImageAnalysis` use case + on-frame processing + a live overlay) from the current
  record-then-post-process pipeline, and wasn't built this pass. Worth scoping as its own
  spec if the post-processing wait remains a problem after this fix.
  KNOWN GAP: the blob/nearest-neighbor fix is unit-tested on synthetic data but **not yet
  re-verified against a real recorded lift** — it should meaningfully improve tracking
  robustness against background clutter, but whether it produces genuinely plausible velocity
  numbers this time still needs a real device retest.
  versionCode 39, versionName 0.25.1.
- [x] Sprint 29 — best-effort VBT: tap-to-calibrate color, tracked-path preview, usage tips
  (v0.26.0): user asked "build me the best VBT option possible" after the first real-footage
  test. Also answered a real technical question in the same session: NFC/AirTags are not viable
  for this — NFC is proximity-only with no positional tracking, and AirTags' UWB ranging data
  isn't exposed to third-party apps via any public API even in principle, so camera + colored
  marker remains the correct (not just cheapest) approach; a physical linear position
  transducer or wearable IMU would work but requires the user to buy separate hardware, out of
  scope for an app feature.
  (1) **Tap-to-calibrate marker color** — the single highest-leverage fix available without new
  hardware, targeting the exact failure mode from the first real test (a fixed guessed
  hue/saturation/value threshold matched a background object). New `util/barpath/
  MarkerColorProfile.kt` (pure, no Android dependency): `sample(r,g,b)` builds a profile
  centered on a real sampled color (saturation/value floors set below the sample — an explicit,
  documented approximation for lighting variation across a clip, same style as `RpeChart`);
  `matches(r,g,b)` uses circular hue distance (hue wraps at 360°, so 350° and 10° are 20° apart,
  not 340° — directly unit-tested); `default()` is a defensive-only fallback matching the old
  fixed range. Calibration is now a 3-tap sequence: tap the marker itself first (averaged over a
  small pixel neighborhood around the tap to reduce single-pixel noise — new
  `BarPathCaptureViewModel.sampleMarkerColor`), then the existing two reference-length taps;
  dynamic instruction text tracks which tap is next, and the marker-sample dot renders in
  `PowerAmber` distinct from the green reference-point dots. `BarPathFrameTracker.trackMarker`/
  `findMarkerCentroid` now take a `MarkerColorProfile` parameter instead of the hardcoded
  `MarkerColorMatcher.matchesRgb` call — Sprint 28's blob-detection + nearest-neighbor tracking
  fix is unchanged, only *what counts as a match* changed. 6 new unit tests
  (`MarkerColorProfileTest.kt`).
  (2) **Tracked path preview** — turns "trust the number" into "see the tracking worked."
  `BarPathCaptureUiState` gained `trackedSamples: List<BarPathSample>`, populated from the same
  samples already used to compute `BarPathAnalysis` (no extra tracking pass). New
  `TrackedPathPreview` composable on the RESULTS screen draws the tracked path as a polyline
  over the calibration frame (reusing `CalibrationStep`'s existing frame-to-box scaling
  approach), green dot at the start, red dot at the end — a jagged or jumping line makes bad
  tracking visually obvious before the user taps SAVE TO SET, rather than presenting an opaque
  number as gospel.
  (3) **Dismissible usage tips** — `UserPreferencesDataStore`/`UserRepository`/`Impl` gained
  `barPathTipsDismissed` (same dismiss-and-remember pattern as `lastDismissedUpdateVersion`).
  `RecordingStep` shows a small card (marker-vs-background contrast, calibration object choice,
  camera placement) until dismissed once, then never again — same UX language as the existing
  update banner's dismiss.
  KNOWN GAP unchanged: none of this has been re-tested against real footage yet this session —
  the tap-to-calibrate color sampling and path preview are new surface area that should help,
  but "should help" isn't "verified." Real-time/live tracking during recording remains
  explicitly out of scope (different architecture, noted again per the user's original
  question) — worth its own spec if the post-record wait is still a problem after this.
  versionCode 40, versionName 0.26.0.
- [x] Sprint 30 — Savitzky-Golay velocity smoothing (v0.27.0): replaces frame-to-frame finite
  differences (spiky, chases single-frame tracking jitter) with a proper local-quadratic
  smoothing filter, the standard fix for exactly this class of noise in motion-tracking data.
  New `domain/util/SavitzkyGolayFilter.kt` (pure Kotlin `object`, no Android dependency, same
  home as `RpeChart` — not `domain/analysis/` as originally requested, since that package
  doesn't exist in this project and this is the established location for stateless
  computational utilities): `smooth(positions, windowSize=7)` fits a local quadratic over
  integer index offsets; `differentiate(positions, timestamps, windowSize=7)` fits a local
  quadratic against each window's REAL timestamps (not assumed evenly-spaced — genuine frame
  extraction timestamps aren't perfectly uniform) and returns the analytical derivative at the
  center, which is what actually feeds `AnalyzeBarPathUseCase` now. Both the smoothing and
  differentiation math go through one shared `fitLocalQuadratic` (Gaussian elimination with
  partial pivoting on the 3x3 normal-equations system) rather than hand-derived closed-form
  coefficient formulas — fewer places for an algebra mistake to hide, and it naturally handles
  non-uniform timestamps for free. Edge handling: the first/last `windowSize/2` points (not
  enough neighbors for a full symmetric window) fall back to finite differences per-point;
  fewer than `windowSize` samples total falls back to finite differences for the whole series.
  `AnalyzeBarPathUseCase.execute` swaps its inline finite-difference velocity loop for
  `SavitzkyGolayFilter.differentiate(heightsMeters, timestamps)` — clean replacement, no
  commented-out "legacy" implementation kept alongside it (that was explicitly requested but
  conflicts with this project's own no-dead-code rule; git history is the real A/B mechanism —
  `git show <previous-commit>:app/src/.../AnalyzeBarPathUseCase.kt` recovers the old version
  if a side-by-side numeric comparison is ever actually needed).
  Verified the swap doesn't silently break the physics: every existing
  `AnalyzeBarPathUseCaseTest` fixture has fewer than 7 samples in its window, so with the
  default `windowSize=7` every existing test hits the finite-difference fallback path and
  produces byte-identical output to before — confirmed by hand-tracing the math, not assumed,
  before touching the file. Added one new integration test with 9 samples (enough to actually
  exercise the real SG-fit code path) simulating a single jittered tracked frame — asserts the
  smoothed peak velocity stays well below what a raw one-sided finite difference would report
  for that spike, while staying non-degenerate. 7 new unit tests in
  `SavitzkyGolayFilterTest.kt`, including a sine-wave-vs-analytical-cosine-derivative check
  (within 5%) and a too-short-series-doesn't-throw check.
  KNOWN GAP unchanged: this improves velocity/power *precision* for a given (already tracked)
  position series — it does nothing for the underlying marker-tracking accuracy itself (still
  the Sprint 28/29 territory: blob detection, tap-to-calibrate color, perpendicularity). Not
  yet re-verified against real footage this session.
  versionCode 41, versionName 0.27.0.
- [x] Sprint 31 — weighted subpixel blob centroid (v0.28.0): every matching pixel in a blob was
  previously weighted equally when computing its centroid; a pixel right at the edge of the
  color-match tolerance pulled the centroid just as hard as one dead-center on the sample. This
  swaps in a color-distance-weighted centroid so a poor-but-still-passing match barely moves it.
  `MarkerColorProfile` gains `satCenter`/`satTolerance`/`valCenter`/`valTolerance` (previously
  only asymmetric floors — `minSaturation`/`minValue` — existed, with no symmetric center/range
  to measure distance from) and a new `matchScore(r,g,b): Double` — 1.0 for a pixel exactly on
  the sample, trending toward 0 as hue/saturation/value distance from the sample approaches its
  tolerance, **clamped at 0 rather than allowed negative**: a pixel can pass the asymmetric,
  floor-based `matches()` test (e.g. a pixel brighter than the sample still clears the value
  floor) while scoring poorly on this symmetric, distance-based scale — confirmed by a new test
  (`a pixel brighter than the sample can still pass matches but score below the maximum`) rather
  than assumed. `matches()` itself — the actual accept/reject gate — is completely unchanged;
  `matchScore` is purely an additional weight for pixels that already passed it.
  `findBlobs` (Sprint 28) now takes a parallel `weights: DoubleArray` alongside the existing
  `mask: BooleanArray` — **connectivity is still driven entirely by `mask`, exactly as before**,
  so blob shape/detection is unaffected; only the centroid within an unchanged blob shifts
  toward higher-scoring pixels. A blob whose every pixel happens to score exactly 0 falls back
  to the old unweighted (count-based) centroid rather than dividing by zero. `matchScore` is
  floored at a small constant (`MIN_WEIGHT = 0.01`) before being written into the weights array
  so a boundary-scoring pixel still contributes a token amount rather than literally vanishing
  from the weighted average (its blob membership was already decided by `mask`, unaffected
  either way — this only keeps the weighted-centroid math itself well-behaved).
  4 new/updated tests in `BarPathFrameTrackerTest.kt` (heavily-weighted pixel pulls the
  centroid, all-zero-weight blob falls back correctly) and 4 new in `MarkerColorProfileTest.kt`
  (score at the sample ≈1.0, score decreases with distance, never goes negative, the
  brighter-pixel edge case above).
  KNOWN GAP unchanged: still no real-footage re-verification this session. This is a precision
  refinement on top of Sprint 28's blob detection + Sprint 29's tap-to-calibrate color — it
  doesn't change what counts as a match, only how confidently the centroid trusts each match.
  versionCode 42, versionName 0.28.0.
- [x] Sprint 32 — depth-drift scale correction (v0.29.0): the standing accuracy caveat since
  Sprint 25 ("a single 2D camera has no depth — if the bar drifts toward/away during a rep,
  that foreshortens apparent displacement and under-reports velocity") now has a real, if
  partial, fix. Uses the tracked marker's own apparent size as a depth proxy: if it shrinks
  relative to its first successfully-tracked-frame baseline, the bar has moved farther away and
  its real displacement is being under-represented in pixels, so displacement gets scaled back
  up (and vice versa for a marker growing larger).
  New `domain/util/ScaleCorrection.kt` (pure, `domain/util/` — not `domain/analysis/`, which
  doesn't exist in this project, same correction as the last two requests): `compute(baseline,
  current)` returns `baseline/current` clamped to `[0.5, 2.0]` (one bad frame can't corrupt a
  whole rep), falling back to `1.0` (no correction) when either diameter is missing or below a
  3px reliability floor.
  `Blob` (Sprint 28) gains `diameterPx` — the bounding-box diameter (larger of width/height)
  tracked during the same BFS flood fill that already computes the weighted centroid (Sprint
  31), no second pass over the mask. `BarPathSample` gains `apparentDiameterPx: Double?`
  (defaulted, so every existing test fixture that constructs one positionally still compiles
  unchanged), populated by `BarPathFrameTracker` alongside centroid x/y, scaled back to
  full-frame pixels the same way centroid already is.
  **A real bug caught before it shipped**: the first implementation attempt applied the scale
  correction by multiplying the raw `yPx` pixel coordinate directly — wrong, because pixel Y
  has no true physical zero to scale from (it's an arbitrary frame-relative coordinate, not a
  displacement). Caught by hand-deriving a concrete worked example (marker shrinking 40px→20px
  should double a 0.8 m/s reading to 1.6 m/s) before trusting the code, which the flawed version
  did not produce. Fixed by correcting each frame-to-frame PIXEL DISPLACEMENT and rebuilding the
  position series via cumulative sum instead — proven algebraically (not just tested) to
  telescope back to the exact original formula when no diameter data is present, and the new
  `depth-drift correction doubles apparent displacement...` test locks in the corrected 1.6 m/s
  result so this can't silently regress back to the broken version.
  Declined to build (per the user's own admission they're not needed for this correction):
  a "marker diameter (cm)" session-setup input field and a debug overlay showing `apparentDiameterPx`
  — both were requested as groundwork for a hypothetical future absolute-depth-estimation
  feature with nothing yet to connect them to.
  9 new tests in `ScaleCorrectionTest.kt`, 2 new integration tests in
  `AnalyzeBarPathUseCaseTest.kt`, 2 new/updated in `BarPathFrameTrackerTest.kt` (bounding-box
  diameter, larger-of-width/height selection).
  KNOWN GAP unchanged: still no real-footage re-verification this session, and this only
  corrects the Y-axis (vertical, velocity-relevant) displacement — `barPathDeviationCm` (X-axis
  range) is untouched, matching the minimal-scope precedent from prior sprints.
  versionCode 43, versionName 0.29.0.
- [x] Sprint 33 — high-speed (120fps) capture attempt, redirected mid-request (v0.30.0): user
  asked for raw-Camera2 `CameraConstrainedHighSpeedCaptureSession`. **This app's camera pipeline
  is CameraX** (`BarPathVideoRecorder.kt`), and that session type has no CameraX equivalent —
  reaching it literally would mean dropping CameraX for the recording path and hand-rolling raw
  Camera2 session management, losing CameraX's device-compatibility/lifecycle handling in the
  process. Flagged this before writing anything (per the user's own instruction to flag
  architecture conflicts rather than silently do something unexpected) and got direction: stay
  on CameraX, nudge frame rate via Camera2Interop instead — narrower device coverage than the
  constrained high-speed API guarantees, but no rewrite.
  Two things resolved without new code: the "don't add ImageAnalysis surfaces to a high-speed
  session" warning doesn't apply — this pipeline records to a file and analyzes it afterward via
  `MediaMetadataRetriever`, there's no live `ImageAnalysis`/`ImageReader` surface here at all.
  And "derive dt from real timestamps, never hardcode 1/30 or 1/120" was already true —
  `AnalyzeBarPathUseCase`/`SavitzkyGolayFilter` have always computed dt from each sample's
  actual `timestampMs`, never a frame-rate constant.
  A separate, real bottleneck the user hadn't asked about but which made the whole feature
  pointless without fixing it: `BarPathFrameTracker.trackMarker`'s frame-extraction interval was
  hardcoded to 33ms (~30fps) regardless of the source video's actual frame rate — recording
  faster footage would have changed nothing, since the tracker would still only pull ~30
  samples/second. Fixed: `sampleIntervalMs` now defaults to null, deriving the interval from
  `METADATA_KEY_CAPTURE_FRAMERATE` (falling back to the historical 33ms when an encoder doesn't
  report it — not guaranteed present on every device).
  (1) New `util/barpath/HighSpeedCapabilityChecker.kt`: checks
  `CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES` via `Camera2CameraInfo` (not
  `SCALER_STREAM_CONFIGURATION_MAP`'s high-speed sizes, which is specifically for the
  constrained-high-speed session type this app isn't using) — returns `FPS_120`/`FPS_60`/
  `STANDARD_30`.
  (2) `BarPathVideoRecorder.bindCamera` gains `highSpeedEnabled`/`onHighSpeedUnavailable`:
  applies `CONTROL_AE_TARGET_FPS_RANGE` via `Camera2Interop.Extender` on the `Preview.Builder`
  (a session-wide 3A parameter, not stream-specific, so this influences the whole bound session
  including what `VideoCapture` records — applying it to any one bound use case's interop point
  is sufficient). This is a *request*, not the guarantee `CameraConstrainedHighSpeedCaptureSession`
  provides — some devices will silently record at a lower rate than requested rather than throw,
  which the already-derived-from-real-timestamps dt handling absorbs gracefully. Bind failure
  while high-speed was requested retries once at standard rate and invokes the callback.
  (3) `RecordingStep` (standalone flow only — capability check needs a `ProcessCameraProvider`,
  meaningless for gallery-imported footage recorded by some other app): checks capability on
  compose, shows a toggle only when the device supports it, defaults to on unless the user has
  explicitly chosen otherwise (new `UserPreferencesDataStore`/`UserRepository` nullable
  `highSpeedModeEnabled` — null means "never explicitly set," same dismiss-and-remember
  DataStore pattern as `barPathTipsDismissed` but tri-state instead of defaulting to a fixed
  boolean). Toggle copy dropped the "reduces resolution to 720p" framing from the original ask —
  this app's `Quality.HD` is already fixed at 720p regardless of high-speed mode, so there's no
  resolution tradeoff to warn about here. Bind-failure fallback surfaces via a `SnackbarHost`
  local to `RecordingStep`, matching the exact requested copy ("High-speed mode unavailable on
  this device, using 30fps").
  KNOWN GAP, larger than usual for this feature: **none of this has been tested on a real
  device**, and unlike prior VBT sprints this one carries a real, not-yet-measured performance
  risk — extracting frames at ~8ms intervals (120fps) via `MediaMetadataRetriever.getFrameAtTime`
  means several times more individual seek+decode calls than the 30fps path, and this session
  had no device to check whether that's fast enough to be usable or a real problem. Test high-
  speed mode's actual achieved frame rate, the toggle's device-support detection, and frame-
  extraction performance before trusting this feature. Also known and accepted: toggling
  high-speed mode after the camera preview is already showing doesn't re-bind live — takes
  effect next time this screen opens, an `AndroidView` factory-runs-once limitation already
  present in this file before this sprint, not fixed here (out of scope, real risk to a live
  camera session for a toggle that's expected to be set before recording anyway).
  versionCode 44, versionName 0.30.0.
- [x] Sprint 34 — dual-marker depth calibration (v0.31.0): the biggest single VBT addition this
  session. Two independently color-tracked markers a known real-world distance apart (e.g. the
  bar's two sleeve end-caps) give a directly-measured pixels-per-meter for every single frame,
  replacing the whole session-wide-constant + diameter-heuristic calibration stack with a real
  geometric measurement.
  **The interaction this needed to get right, not mentioned in the request**: dual-marker
  per-frame ppm and Sprint 32's single-marker diameter-based `ScaleCorrection` both correct for
  the exact same physical effect (depth drift). Running both at once would double-correct. They
  are now strictly mutually exclusive — `AnalyzeBarPathUseCase.execute`'s new
  `effectivePixelsPerMeter(sample)` picks `sample.perFramePixelsPerMeter` outright when present
  (dual-marker), otherwise falls through to the existing diameter/`ScaleCorrection` path
  unchanged. Proved algebraically (not just tested) that this reduces to the *exact* pre-Sprint-34
  formula, including the first-sample edge case, when `perFramePixelsPerMeter` is absent — a new
  test (`dual-marker ppm takes priority over apparentDiameterPx — never both corrections at
  once`) locks in that a sample carrying both a real depth-implying diameter AND a
  no-depth-change ppm produces the ppm's answer, not a blend.
  **A real efficiency adaptation from the literal request**: rather than two independent
  `MarkerTracker` objects each running their own frame-decode loop (doubling the video seek+decode
  cost already flagged as an unmeasured performance risk in Sprint 33), `BarPathFrameTracker`
  decodes each frame once and runs blob detection against it twice — once per marker's color
  profile — via a new shared `findMarkerCentroidInScaledBitmap` (refactored out of the existing
  single-marker `findMarkerCentroid`, which is now a thin wrapper over it, completely unchanged
  in behavior). New `trackMarkerPair(videoPath, primaryProfile, referenceProfile,
  referenceDistanceMeters, ...)`: for each frame, finds both markers independently (each with its
  own nearest-neighbor tracking continuity, exactly like the single-marker path), computes
  `pixelDist(A, B) / referenceDistanceMeters`, and carries the last successfully-measured ppm
  forward when the reference marker (but not the primary) is occluded for a frame — per the
  literal request, not left null to silently fall through to a different fallback mechanism.
  `BarPathSample` gains `perFramePixelsPerMeter: Double?` (defaulted, existing single-marker path
  and every existing test fixture untouched).
  Calibration is now a genuine mode choice, not additive taps on top of the existing flow:
  **dual-marker mode** (default, "recommended") — tap marker A, tap marker B, type the known
  distance between them (default 130cm, "standard bar sleeve-to-sleeve distance" per the
  request) — 2 taps + a number, actually *simpler* than before. **Manual mode** (the pre-existing
  flow, fully preserved as a toggle-away fallback) — tap the marker, tap two reference points,
  type their known length — unchanged. Switching modes clears all taps, since a tap means
  something different in each mode. `CalibrationStep` gained a two-button mode row (matching the
  existing RECORD/IMPORT visual pattern) and a third tap-dot color (`MarkerBlue`) so marker A/B/
  reference-points are visually distinguishable at a glance.
  `ResultsStep` gains a small `PpmChart` (a new local `Canvas` line chart — `ExerciseDetailScreen`'s
  `ChartCard`/`DetailLineChart` are private to that file, not reused across packages) plotting
  `perFramePixelsPerMeter` over the rep when dual-marker data exists, titled "SCALE (PX/M) OVER
  REP — FLAT = NO DEPTH DRIFT" per the request's own framing for validating the correction.
  KNOWN GAP, larger than most: **zero device testing**, on top of the already-substantial
  untested surface from the last several sprints (marker tracking, high-speed capture, frame
  extraction performance). This sprint is pure logic + UI wiring, algebraically verified where it
  touches existing math, but the actual two-marker tracking reliability, the mode-toggle UX, and
  whether users can realistically place and track two distinguishable-colored markers on a
  barbell sleeve are all real open questions a real device session needs to answer.
  versionCode 45, versionName 0.31.0.
- [x] Sprint 35 — Kalman filter foundation for live velocity smoothing (v0.32.0), scoped down
  from the request via a clarifying question: the request asked to build a 2D Kalman filter AND
  wire it into "the live capture loop" to smooth a "real-time velocity number that updates each
  frame." **That live loop does not exist** — grep-confirmed no `ImageAnalysis`, no live
  per-frame analysis, no live velocity anywhere; the pipeline records to a file and analyzes it
  afterward (`BarPathFrameTracker` via `MediaMetadataRetriever`). So the ViewModel injection +
  live-loop wiring + "don't feed Kalman into SG" tasks all referenced infrastructure that isn't
  there (and "don't feed Kalman into SG" is already true by construction). Asked how to proceed;
  user chose "build the Kalman class + constants only, as an unwired foundation."
  (1) `domain/util/KalmanTracker2D.kt` (pure Kotlin, no Android dependency — `domain/util/` not
  the requested `domain/analysis/`, which doesn't exist here): constant-acceleration 6-state
  filter `[x,y,vx,vy,ax,ay]`, `predict(dt)`/`update(x,y)`/`reset(x,y)`, `smoothedPosition`
  (returns a pure `Point2D`, substituted for the requested `android.graphics.PointF` to honor
  "no Android dependencies"), `smoothedVelocityMps` and `accelerationMagnitudeMps2` properties.
  Physical sanity clamp on predicted acceleration at 15 m/s² (≈1.5g) — a magnitude above that is
  a tracking error, not real barbell motion; the clamp needs a pixels-per-meter scale to convert
  m/s²↔pixel-space, supplied via a `pixelsPerMeter` field the caller sets each frame (can vary
  per frame in dual-marker mode), which also keeps `predict(dt)` at its requested signature and
  makes `smoothedVelocityMps` a real property rather than a contradictory parameterized one.
  Matrix math via minimal dense helpers + a closed-form 2×2 innovation-covariance inverse; the
  process-noise covariance is the standard σ²·G·Gᵀ constant-acceleration form (noise-gain
  G=[½dt²,dt,1] per axis, independent x/y blocks). Stateful, so when eventually wired it must be
  instantiated per rep/session, never injected as a singleton — documented in the class.
  (2) `domain/util/VbtConstants.kt`: `KALMAN_MEASUREMENT_NOISE = 2.0`, `KALMAN_PROCESS_NOISE =
  50.0`, wired as the filter's constructor defaults (an `object` for greppable namespacing rather
  than bare top-level `const val`s).
  (3) 6 unit tests (`KalmanTracker2DTest.kt`): constant-velocity convergence, missed-frame
  coasting on momentum, reset zeroing, the acceleration clamp holding its physical bound,
  stationary→~zero velocity, and defaults-wire-through-from-VbtConstants.
  KNOWN GAP: this is a deliberately unwired building block — nothing in the app calls it, because
  there's no live-analysis loop to call it from. It does nothing user-visible; it's the correct
  foundation IF a live velocity display is ever built (which would be a materially new subsystem:
  a CameraX `ImageAnalysis` use case + on-device live blob detection, explicitly out of scope).
  The final build/test verification for this was interrupted last session by a transient platform
  outage; verified green (all 6 tests pass) at the start of the following session before release.
  versionCode 46, versionName 0.32.0.
- [x] Sprint 36 — MediaCodec/MediaExtractor streaming decode path (v0.33.0): a faster frame-
  extraction alternative to `BarPathFrameTracker`'s per-timestamp `getFrameAtTime()` seeks (which
  re-seek to a sync frame and decode forward on every sampled timestamp — expensive at high fps,
  the bottleneck flagged since Sprint 33). Preceded by a read-only camera-pipeline audit (the
  user asked for one to plan this) that re-confirmed: the pipeline is CameraX, record-to-file
  then extract-and-analyze, no live/ImageAnalysis path, no raw Camera2 classes anywhere.
  (1) New `util/barpath/BarPathVideoDecoder.kt`: `MediaExtractor` selects the video track →
  `MediaCodec` decoder in ByteBuffer mode (no Surface) → `getOutputImage()` yields a YUV_420_888
  `Image` per frame → converted to a full-res ARGB_8888 `Bitmap`. Decodes the track once,
  sequentially, emitting one frame per sample interval (kept when presentationTime ≥ next sample
  point) via a synchronous callback; the Bitmap is recycled right after the callback returns.
  The one pure/testable piece — `yuvToRgb(y,u,v)` (BT.601, clamped, opaque) — is a top-level
  `internal fun` with 5 unit tests (gray/black/white, red primary, opacity, clamping).
  (2) Wired into `BarPathFrameTracker` (now `@Inject`ing the decoder) behind a
  `useStreamingDecode: Boolean = false` opt-in flag on both `trackMarker`/`trackMarkerPair`, with
  automatic fallback: if streaming throws OR yields zero frames, it falls back to the unchanged
  retriever loop. Achieved via a refactor extracting the shared frame-driving into a `collect {
  drive -> ... }` helper that builds a FRESH sample list per attempt (so a failed streaming
  attempt's partial list is discarded — no double-counting), plus `readTiming` (metadata-only
  interval/duration read) and `driveRetrieverFrames` (the proven getFrameAtTime loop, behavior-
  preserved: same grid timestamps, same recycle). The retriever path's semantics are byte-for-
  byte what they were; the streaming path uses real frame presentation timestamps (marginally
  more accurate, and SG handles non-uniform timestamps).
  **Deliberately opt-in / default-off** — the two judgment calls: (a) MediaCodec is the most
  device-fragile Android API and could not be run even once this session, so the fallback keeps
  the feature working if it fails on a device; (b) whether it's actually *faster* is unmeasurable
  here — sequential decode beating repeated seeks is the expectation, but the software YUV→RGB
  conversion adds cost the hardware getFrameAtTime path doesn't have, so it could even be a
  regression on some devices. Default-off keeps the user's real-footage validation baseline
  (retriever) unchanged and lets them A/B on a device before flipping the default (a one-line
  change: pass `useStreamingDecode = true` from `BarPathCaptureViewModel`, or change the param
  default). Nothing calls it with `true` yet.
  KNOWN GAP: the entire MediaCodec/MediaExtractor/YUV-plane path is unverified on a real device —
  only `yuvToRgb`'s color math is unit-tested. Codec support, output color format, YUV plane
  strides, and actual decode performance all vary by device and are unknown until run against
  real footage. This adds a *ready* faster path, not a *proven* one.
  versionCode 47, versionName 0.33.0.
- [x] Sprint 37 — live analysis loop, slice 1 (v0.34.0): the subsystem that did NOT exist and was
  the shared blocker behind two earlier requests (the Kalman filter, Sprint 35; a live motion-trail
  overlay, declined). Both depended on a live per-frame centroid+velocity stream during recording;
  the pipeline only ever recorded-to-file-then-analyzed. The trail-overlay request also assumed a
  `VbtSessionViewModel`, a camera Fragment, a `TextureView`/`SurfaceView`, and XML/FrameLayout —
  none of which exist (Compose-only, no fragments, `PreviewView` in an `AndroidView`). Flagged all
  that; user chose "build the live analysis loop first."
  (1) `util/barpath/BarPathLiveAnalyzer.kt` — a CameraX `ImageAnalysis.Analyzer`: per frame it
  converts the YUV_420_888 `ImageProxy` to a downsampled ARGB grid (reusing the tested `yuvToRgb`),
  runs marker detection, feeds the centroid through a `KalmanTracker2D` (the filter's FIRST real
  consumer — Sprint 35's foundation finally wired up), and emits a `LiveFrameResult(detected, x, y,
  smoothedVelocity)`. The detection core is a pure top-level `detectMarkerCentroidInPixels()`
  (reuses `findBlobs`/`chooseTrackedBlob`/`MarkerColorProfile`), unit-tested with synthetic pixel
  grids (4 tests: centroid, no-match, below-min-pixels, nearest-neighbor of two blobs).
  (2) `BarPathVideoRecorder.bindCamera` gains an optional `onLiveResult` callback: when non-null it
  binds `ImageAnalysis` alongside preview+video and reports per-frame tracking. **Fully guarded** —
  binding a third camera stream (preview+video+analysis) exceeds some devices' supported
  combination, so if that bind fails it falls back to preview+video only; recording always
  survives, only the live loop degrades. Null (the prior signature's behavior) leaves recording
  untouched. Analyzer runs on a dedicated executor (shut down/recreated per bind); Kalman resets on
  `startRecording` (rep start).
  (3) `BarPathCaptureViewModel` exposes `liveTracking`/`liveVelocity` StateFlows fed from the
  analyzer's background-thread callback (MutableStateFlow.value is thread-safe). `RecordingStep`
  shows a small live readout over the preview: "● TRACKING"/"○ SEARCHING" + the smoothed speed.
  DELIBERATE SLICE-1 LIMITS, all documented in code:
  - Detection uses `MarkerColorProfile.default()` (magenta/pink) — the user's real marker color is
    only sampled AFTER recording today, so arbitrary colors need a pre-record color-sampling step
    (calibration-ordering rework, follow-up). The user's tested marker was pinkish, so default may
    actually detect it.
  - Velocity is UNCALIBRATED (relative, not true m/s) — real m/s needs a pixels-per-meter scale,
    also only known post-record. Labelled "~X.XX (rel. speed)", not "m/s", to avoid implying a real
    reading.
  - Centroid is in downsampled analysis-image space, NOT mapped onto the preview — the positioned
    motion-trail overlay (with the CameraX rotation/crop/mirror transform) is the next slice, now
    unblocked by this centroid stream.
  KNOWN GAP: the entire CameraX ImageAnalysis + YUV-plane + live-detection path is unverified on a
  real device — only the pure pixel-grid detection is unit-tested. Whether the third stream binds,
  whether detection keeps up at frame rate, and whether the default color profile actually finds the
  user's marker are all unknown until run on a device. This establishes the loop; it does not prove
  it works.
  versionCode 48, versionName 0.34.0.
- [x] Sprint 38 — post-rep video replay with synced bar-path overlay (v0.35.0): plays the recorded
  lift back with the tracked path overlaid, velocity-colour-coded, synced to playback. Request
  assumed a `VbtReplayFragment` + custom `View` + a persisted `List<TrackedFrame>`; none fit — this
  app is Compose-only (no fragments/XML), and NO per-frame path is persisted (only the aggregate
  `BarPathAnalysis` reaches the DB; per-frame velocities were computed-then-discarded inside
  `AnalyzeBarPathUseCase`; the video lives only in cache). Flagged that replay is therefore
  inherently EPHEMERAL — feasible only right after a rep from the cached video + in-memory path,
  not from saved History. User chose the ephemeral in-session scope.
  (1) Data: new `AnalyzeBarPathUseCase.trackFrames(...)` returns the per-frame `TrackedFrame`
  (timestamp, x, y, SG-velocity) series — refactored the shared windowing/velocity math out of
  `execute` into a private `computeSeries` so both paths use identical numbers (all 16 existing
  analyzer tests still pass, confirming behavior-preserving). New `domain/model/TrackedFrame.kt`.
  `BarPathFrameTracker.videoDimensions()` reads rotation-applied display W/H (so centroid coords,
  which come from rotation-applied getFrameAtTime frames, map correctly onto playback).
  (2) Dependency: added `androidx.media3:media3-exoplayer` + `media3-ui` 1.4.1 (first video-playback
  lib; version-pinned in the catalog as always).
  (3) `BarPathReplayContent.kt` — a Compose screen (NOT a Fragment/custom-View), hosting an
  ExoPlayer `PlayerView` via `AndroidView` (paused-on-load, looping, muted) with a Compose `Canvas`
  overlay: LAYER 1 full-path ghost + LAYER 3 peak(green)/sticking(red) markers + start/end triangles
  are cached via `drawWithCache` (rebuilt only on frames/size change, honoring the O(n) perf note);
  LAYER 2 velocity-coloured progressive path + LAYER 4 white cursor with velocity-coloured ring
  redraw every frame; a top-end HUD (Mean/Peak/ROM/Current) and a Material3 scrub slider + play/pause
  drive playback. 60fps position poll via a `LaunchedEffect` loop (Compose idiom, not a Handler).
  The velocity→colour mapping (`velocityColorArgb`, smooth interpolation red→orange→yellow→green,
  no Android `ArgbEvaluator` so it's pure) and the letterbox `computeFittedVideoRect` are pure
  top-level `internal fun`s with 7 unit tests.
  (4) Wired in-session: `BarPathCaptureViewModel` computes `trackedFrames` + video dims after
  analysis and exposes a `showReplay` flag; the RESULTS screen gets a "▶ REPLAY WITH BAR PATH"
  button (shown only when frames+video+dims are available); `BarPathCaptureScreen` renders the
  replay over the results when toggled, with a BACK button.
  KNOWN GAPS: ephemeral only (no History replay — would need persisting video + per-frame path,
  the bigger option deliberately not taken). Entirely unverified on a real device — the ExoPlayer
  playback, the overlay coordinate mapping (esp. the rotation assumption), and sync are all
  untested. Coordinate mapping assumes both getFrameAtTime and PlayerView render in the same
  rotation-applied display space — plausible but a real thing to verify on a device.
  versionCode 49, versionName 0.35.0.
- [x] Sprint 39 — shareable "rep card" image (v0.36.0): generates a 1080×1920 (9:16 Stories) PNG
  combining the bar-path viz + metrics, for sharing to Instagram/WhatsApp. Fits the codebase well —
  most of what it needs already existed (TrackedFrame series from Sprint 38, `SessionShareImageSaver`
  + the `shares/` FileProvider path from Sprint 20, `velocityColorArgb` from Sprint 38).
  (1) `presentation/screens/barpath/RepCardGenerator.kt` (`object`, `android.graphics` only — no XML,
  no third-party libs): `generateRepCard(data): Bitmap` draws a dark-crimson→black gradient, then
  top 40% = bar-path viz (white ghost + velocity-coloured path reusing `velocityColorArgb` + peak/
  sticking markers + subtle rack-upright line art), middle 30% = 2×2 metric grid, bottom 30% =
  exercise/weight/date + "TRACKED WITH SAIYANSTRONG". The path-fitting geometry (`boundsOf`,
  `fitTransform`/`RepCardTransform`) is pure and unit-tested (5 tests incl. the still-marker
  zero-size guard).
  (2) `RepCardData` — adapted from the requested `VbtSessionResult`, honestly: sets/reps omitted
  (a VBT recording is one rep; standalone analyses have no logged set), "Mean Propulsive Velocity"
  is the app's mean *concentric* velocity (labelled "MEAN VELOCITY", not mis-claimed as MPV), Time
  Under Tension derived from the tracked frame span (not a stored metric). `generateRepCard` takes
  no `Context` (pure Canvas, hardcoded theme colours/typeface, no resources needed).
  (3) `BarPathCaptureViewModel.onShareRep()` (injects `ExerciseRepository` for the name +
  `SessionShareImageSaver`) assembles the data, generates the bitmap on `Dispatchers.Default`, and
  shares it via the existing util (cache PNG → FileProvider → ACTION_SEND — the requested steps b/c/d,
  already built in Sprint 20, reused not reinvented). A "SHARE REP CARD" button on the RESULTS
  screen (shown when ≥2 tracked frames exist) triggers it — a button on the review screen rather
  than the requested FAB in the replay screen; RESULTS is where all the post-rep actions live and
  it works without entering replay (video not required — the card is path + metrics only, so it
  also works for gallery-imported analyses).
  KNOWN GAP: `RepCardGenerator`'s actual Canvas drawing (layout, gradient, text placement) is
  unverified — `android.graphics.Bitmap` can't run in plain unit tests, so only the geometry
  helpers + colour mapping are tested; the visual result needs a device to eyeball. The share
  path itself (FileProvider/ACTION_SEND) is the proven Sprint-20 util, unchanged.
  versionCode 50, versionName 0.36.0.
- [x] Sprint 40 — lift-phase state machine (settling/onset gating for camera-shake jitter),
  v0.37.0: the tracker treated camera shake during the stationary pre-lift phase as bar movement;
  this adds a rep-phase state machine that gates velocity to the actual lift.
  (1) `domain/util/LiftPhaseDetector.kt` (pure Kotlin, no Android — `domain/util/`, not the
  requested `domain/analysis/`; `Point2D` substituted for `PointF`): IDLE → SETTLING (via
  `startRep()`) → READY → MOVING → COMPLETE → READY. Settling measures a per-session baseline
  centroid + variance (what "stationary" looks like on THIS device); READY clamps a near-baseline
  centroid to (0,0) so a still bar produces no phantom velocity; onset (READY→MOVING) requires
  displacement > 12px AND direction-consistent motion (positive dot of consecutive motion vectors)
  for 8 consecutive frames — random back-and-forth jitter resets the run; completion (MOVING→
  COMPLETE) requires sustained low velocity (15 frames < 0.05 m/s) AND real ROM (> 0.05 m), so a
  camera bump can't end a rep; COMPLETE→READY after 500ms, rebaselining. **10 unit tests** cover
  every transition incl. the jitter-rejection and ROM-gated-completion cases — the most thoroughly
  tested piece of the whole VBT feature, and (unlike everything camera-side) genuinely verified.
  SPEC BUG FIXED: the READY clamp was specified as "displacement < baselineVariance * 2.0", but
  displacement is px and variance px² — dimensionally invalid and pathological as noise scales;
  implemented as 2 standard deviations (2·√variance), the correct "within settling noise" band,
  and documented.
  (2) Full live integration: `BarPathLiveAnalyzer` runs each centroid through the detector before
  the Kalman filter and only computes/reports velocity in MOVING (resetting the Kalman at movement
  onset so the READY→MOVING coordinate jump doesn't spike velocity — a deliberate deviation from
  the literal "feed baseline-subtracted coords into the Kalman", which would create exactly that
  spike). `LiveFrameResult` gains `phase` + `repJustCompleted`. `BarPathVideoRecorder.startRep()`
  and `BarPathLiveAnalyzer.startRep()` added; `startRecording` no longer resets the analyzer (the
  phase machine owns its own lifecycle now). `BarPathCaptureViewModel` exposes `livePhase`.
  (3) UI: the live readout is phase-aware (TAP START REP / SETTLING… / ● READY / ▲ MOVING + speed /
  REP COMPLETE), velocity shown only in MOVING; a large "START REP" button overlays the preview
  when IDLE/COMPLETE. Adaptations from the request, flagged: "remove automatic velocity-threshold
  rep-start" — there was none to remove (recording is manual). "MOVING: show the full velocity-
  coloured trail" — no live trail exists (declined earlier), so the readout shows phase + gated
  speed instead. START REP drives the live phase machine independently of the video RECORD/STOP
  (which still produces the file for post-hoc analysis) — a coexistence rough edge worth unifying
  later.
  KNOWN GAP: the detector itself is fully unit-tested and trustworthy, but its LIVE behaviour
  (running on real camera frames at frame rate, the uncalibrated m/s completion threshold, the
  whole live-analysis path) is unverified on a device — same standing caveat as the rest of the
  live loop.
  versionCode 51, versionName 0.37.0.
- [x] Sprint 41 — gyroscope shake compensation, offline path (v0.39.0 "Sensor Fusion Active",
  through v0.41.0): compensates for camera rotation by subtracting the gyro-predicted apparent
  centroid shift, so shaking the phone during a stationary/lifting bar doesn't corrupt the tracked
  path. User chose (over live-only) to fix the SAVED numbers, so this runs in the OFFLINE analysis
  path (the one that produces the persisted results / rep card / replay), not just the live
  overlay. NOTE: this sprint was completed partly by parallel work on the repo — the version
  stream advanced 0.37→0.41 and releases v0.38–v0.41 were cut outside this session's own
  build/commit flow (a GitHub release workflow was also added/fixed), and this CLAUDE.md entry was
  written after the fact to close the progress-log gap.
  (1) Pure, unit-tested cores (`domain/util/`, not the requested `domain/analysis/`): `ShakeCompensator`
  (`compensate` subtracts `focalLengthPx × cumulativeAngle`; `focalLengthPx` = pinhole formula) —
  4 tests; `GyroTimeline` (records cumulative integrated angle keyed by device-uptime ns, linear
  interpolation with end-clamping) — 4 tests. **SPEC CORRECTNESS FIX**: the spec passed the angle
  *since the last frame* and subtracted it from the raw centroid — mathematically wrong (the raw
  centroid carries the *accumulated* rotation, so per-frame subtraction leaves position and
  frame-to-frame velocity corrupted). Uses the CUMULATIVE angle since a reference instead, which
  makes compensated frame-to-frame displacement = real motion − that interval's rotation (correct
  for velocity). `PointF` → pure `Point2D`.
  (2) `BarPathVideoRecorder.startRecording` records the gyro (`TYPE_GYROSCOPE_UNCALIBRATED` with
  `TYPE_GYROSCOPE` fallback, `SENSOR_DELAY_FASTEST`) into a `GyroTimeline` for the duration of the
  capture, anchors the video-timeline↔gyro-timeline alignment on `SystemClock.elapsedRealtimeNanos()`
  captured at `VideoRecordEvent.Start`, reads focal length + sensor width from the back camera's
  `CameraCharacteristics`, and hands all of it to the callback on finalize (gracefully null when no
  gyro). `BarPathCaptureViewModel` threads it through; `BarPathFrameTracker.trackMarker`/
  `trackMarkerPair` map each frame's video-PTS → uptime via the anchor, look up the cumulative
  angle, and compensate the centroid before it enters the pipeline.
  KNOWN GAP — the important one: the offline gyro↔video timebase alignment is the single most
  device-fragile, unverifiable part. It assumes the gyro `SensorEvent.timestamp` and
  `elapsedRealtimeNanos()` share a timebase (device-dependent), and that the recording-start anchor
  matches video-PTS 0 (there's real capture-start latency). The pure compensation math is tested
  and correct; whether the *alignment* is accurate enough to actually clean up real footage is
  entirely unverified on a device. Also: `imageWidthPx` for the focal→pixel conversion uses the
  extracted frame width, and rotation-axis handling for portrait video is unverified. The live-path
  gyro wiring (task 4/6 of the request) was NOT added — this is offline-only, per the chosen scope.
  versionCode 55, versionName 0.41.0 (through parallel releases v0.38–v0.41).
- [x] Sprint 42 — adaptive Kalman noise + velocity deadband (v0.42.0): the live VBT readout
  (`KalmanTracker2D`, consumed by `BarPathLiveAnalyzer`) previously ran one fixed process/measurement
  noise pair, so it chased marker jitter during the pre-lift stationary phase and showed a phantom
  ~0.02 m/s. Two fixes, both on the pure/testable filter:
  (1) `KalmanTracker2D.setPhase(LiftPhase)` retunes both noise levels to the current phase —
  process σ dropped hard while stationary (IDLE/SETTLING 0.1, READY/COMPLETE 0.5) and opened to
  `VbtConstants.KALMAN_PROCESS_NOISE` (50) in MOVING; measurement σ inverted (8.0 stationary, 2.0
  MOVING). `measurementNoiseSigma`/`processNoiseSigma` became mutable; R (2x2, dt-independent) is
  rebuilt once per phase change in `setPhase`, while Q stays assembled per-frame in `predict` since
  it scales with the variable frame dt and can't be precomputed. `setPhase` is idempotent (no-op if
  phase unchanged).
  (2) Velocity deadband on `smoothedVelocityMps`: readings under 3 cm/s (`VELOCITY_DEADBAND_MPS`)
  are clamped to exactly 0 UNLESS phase == MOVING (a genuine slow grind can sit below that), so the
  live number reads a clean 0.00 while racked.
  Wiring: the prompt asked for a `tracker.setPhase(phase)` call "from the ViewModel", but the Kalman
  lives inside `BarPathLiveAnalyzer` (alongside the phase detector, which is where the per-frame
  phase is known) — so the single call site is the analyzer, right after `phaseDetector.update`, not
  the ViewModel. Added 5 unit tests (deadband clamps outside MOVING / preserved during MOVING,
  MOVING more responsive than READY, setPhase idempotency).
  KNOWN GAP: `BarPathLiveAnalyzer` currently only runs the Kalman during MOVING (it resets at
  movement onset and gates velocity to that phase), so the READY/IDLE/COMPLETE process-noise settings
  are set-but-dormant for the live readout as wired today — the *active* effects are the deadband and
  the MOVING-phase tuning. Making the stationary-phase damping actually shape the on-screen number
  would mean running the filter continuously across phases (a `BarPathLiveAnalyzer` change, not done
  here). And, as with the whole live VBT stack, none of this is verified on a real device this session.
  versionCode 56, versionName 0.42.0.
- [x] v0.42.1 — hardened bar-path recording against on-device crash: user reported the app
  crashing "when recording" — the first real-device run of the live-camera capture path (never
  device-tested before). No stack trace available (USB debugging not set up), so this is a
  probable-cause hardening pass, not a confirmed fix, chosen by the user over connecting for the
  exact trace.
  (1) **High-speed capture defaulted OFF**: `effectiveHighSpeedEnabled` was
  `highSpeedPreference ?: deviceSupportsHighSpeed` (auto-on for any device advertising a high fps),
  now `?: false` (opt-in only). Forcing a fixed `CONTROL_AE_TARGET_FPS_RANGE(120,120)` via
  Camera2Interop is the most device-fragile part of the pipeline and the leading crash suspect —
  many devices only advertise a *variable* `[30,120]` range and reject a fixed one at bind.
  (2) **Hard guards so a camera failure surfaces instead of crashing**: `BarPathVideoRecorder`
  gained an `onError: (String) -> Unit` param; the entire `ProcessCameraProvider` provider-ready
  callback body in `bindCamera` is wrapped in `try/catch (Throwable)` (last-resort — nothing on
  the camera main-executor callback may crash the app), and `startRecording`'s whole body is
  likewise wrapped (record start can throw on device from codec/camera state), resetting the gyro
  listener + reporting `onFinalized(null,...)` so the UI unwinds `isRecording` instead of hanging.
  `stopRecording` wraps its `stop()`/`unregisterListener` in `runCatching`. `onError` is wired to
  the existing `RecordingStep` snackbar.
  (3) `BarPathLiveAnalyzer.analyze` per-frame catch broadened `Exception` → `Throwable` (covers an
  OOM on a large frame — a dropped frame beats a downed camera).
  KNOWN GAP: still no confirmed root cause — if the crash persists after this, the real fix needs
  the logcat stack trace via USB debugging. versionCode 57, versionName 0.42.1.
- [x] Sprint 43 — live tap-to-color-sample (v0.43.0): closes the gap flagged in Sprint 37/39 —
  live tracking used a fixed `MarkerColorProfile.default()` (magenta/pink) because the user's real
  marker color was only ever sampled AFTER recording (Sprint 29's calibration-frame tap). Now the
  user can tap the marker directly in the LIVE preview during `RecordingStep` and lock onto it.
  (1) `util/barpath/ColorPatchSampler.kt` (new, pure — no Bitmap/Android dependency, operates on
  the same flat ARGB IntArray `BarPathLiveAnalyzer` already decodes): `sampleColorPatch` averages
  HSV statistics over a small patch instead of one pixel — saturation-filtered first (drops
  near-grey specular highlights on a metal bar/plate), falling back to the unfiltered patch if
  fewer than 20 pixels clear the filter (the user may have tapped a genuinely low-saturation
  marker). Uses `MarkerColorMatcher.rgbToHsv`'s [0,360) hue convention — deliberately NOT
  `android.graphics.Color.colorToHSV`'s [0,180], which the prompt suggested but would silently
  desync from every other hue calculation in this pipeline (`MarkerColorProfile.hueDistance` etc.
  all assume 360°). `circularMeanDegrees`/`circularStdDegrees` implement the real Fisher
  circular-statistics formulas (mean via atan2(mean sin, mean cos); std = sqrt(-2 ln R)) — the
  prompt's pseudocode left "circular std" as an unfilled TODO comment, this fills it in properly
  rather than approximating. Tolerances: hue = 2.5σ with an 8° floor (prevents a perfectly uniform
  patch collapsing to a zero-width range), sat/val = 2σ + a small floor, mapped onto
  `MarkerColorProfile`'s REAL fields (hueCenter/hueTolerance/minSaturation/minValue/satCenter/
  satTolerance/valCenter/valTolerance) — not the differently-shaped `ColorProfile` the prompt
  described (hueRange/satMin/satMax/valMin/valMax/sampleSize/...), which doesn't exist in this
  codebase and would have forked the profile type the rest of the pipeline already depends on.
  10 unit tests (uniform-patch matching, tolerance floor holding, edge-clamped tap, saturation-
  filter relaxation, distinguishing two different patch colors, circular mean/std correctness).
  (2) `BarPathLiveAnalyzer` gains `pendingColorSample: PendingColorSample?` (`@Volatile`, set by
  the tap handler, consumed — and cleared — by the next `analyze()` call) and `LiveFrameResult`
  gains `sampledColorProfile: MarkerColorProfile?` (non-null only on the frame that consumed a
  pending request), reusing the single existing `onResult` callback conduit rather than adding a
  second one. `analysisStep` (the downsample factor) is now a named constant shared between the
  pixel-decode call and the tap-coordinate math, instead of the literal `2` appearing twice, which
  would have been exactly the kind of silent-desync bug this project's retros keep catching.
  **The genuinely unverified piece**: `pendingColorSample.normX/normY` come from CameraX's
  `PreviewView.meteringPointFactory.createPoint(x, y)` — the same documented mechanism CameraX
  uses for tap-to-focus, normalized to the sensor's active array, and used here (not hand-rolled
  crop/letterbox math) specifically because it's the one API actually designed for "map a screen
  tap to a sensor-relative point." The mapping assumes Preview and the live `ImageAnalysis` stream
  share the same crop region — a known CameraX gotcha when their target aspect ratios differ, and
  something this session cannot verify without a device.
  (3) `BarPathVideoRecorder.requestColorSample(normX, normY)` forwards to the bound analyzer
  (no-op if the live loop isn't bound), mirroring the existing `startRep()` precedent.
  (4) `BarPathCaptureViewModel`: `liveColorProfile`/`liveColorLockedOn` StateFlows, updated from
  `onLiveResult` exactly like the existing `liveTracking`/`liveVelocity`/`livePhase` fields;
  `onRetapColor()` re-arms tap capture.
  (5) `RecordingStep` (`BarPathCaptureScreen.kt`): a transparent tap-catcher `Box` layered over the
  live `PreviewView`, active only while not yet locked on (an accidental tap mid-recording can't
  silently re-sample); on tap, hoists the actual `PreviewView` reference (captured in the
  `AndroidView` factory) to compute the metering point, calls `recorder.requestColorSample(...)`
  directly (matching how `recorder.startRep()`/`startRecording()` are already called straight from
  this composable, not routed through the ViewModel), and shows a white dashed 30×30dp square at
  the tap point that fades out over 1.5s (`Animatable` + `tween(1500)`) — confirms to the user
  where the app actually sampled from. A RE-TAP button appears top-end once locked on.
  KNOWN GAP: the metering-point-to-analysis-buffer coordinate mapping is the standing camera-
  geometry risk (same category as every prior VBT sprint's device caveat) — unverified whether
  Preview/ImageAnalysis crop regions actually align on a real device. If a live tap consistently
  samples the wrong spot, that mismatch is the first thing to check.
  versionCode 58, versionName 0.43.0.
- [x] Sprint 44 — phone stability indicator for live tap-to-sample (v0.44.0): a tap during camera
  shake produces a blurred, spatially-averaged patch sample ([sampleColorPatch] averages a pixel
  neighborhood, so motion blur across it corrupts the color) — this warns the user before they
  tap, and gates what actually happens when they do.
  (1) No `GyroscopeIntegrator` class existed (the prompt assumed one) — the real gyro code is
  `GyroTimeline`, an unrelated concern (cumulative angle over a recording, for OFFLINE shake
  compensation, alive only during `startRecording`). Rather than bolt an "instantaneous magnitude"
  reading onto that class, built a separate, always-on piece: `domain/util/CameraStability.kt`
  (pure — `StabilityLevel` enum + `angularVelocityMagnitude(x,y,z)` = sqrt(ωx²+ωy²+ωz²) + the
  0.05/0.15 rad/s threshold classifier, all unit-tested) and `util/barpath/StabilityMonitor.kt`
  (Android-touching — wraps a `SensorEventListener` on `TYPE_GYROSCOPE`, falling back to
  `TYPE_GYROSCOPE_UNCALIBRATED`, `SENSOR_DELAY_UI` since this only drives a UI hint and doesn't
  need the recording-time listener's `SENSOR_DELAY_FASTEST` precision). Runs for the whole time
  the camera preview is visible (`DisposableEffect` in `RecordingStep`, scoped to the
  `hasPermission` block so it starts "immediately when the camera opens," per spec), fully
  independent of `BarPathVideoRecorder`'s own recording-time gyro listener.
  (2) Stability is classified in the TAP HANDLER itself (`RecordingStep`'s `detectTapGestures`),
  not inside `BarPathLiveAnalyzer`'s frame loop — the analyzer runs on a background camera thread
  with no gyro access today, while the tap handler already has the current angular-velocity value
  synchronously on the main thread. MOVING: no `requestColorSample` call at all, a gentle (not
  harsh) snackbar — "Hold the phone still, then tap" — exactly the wording asked for. SETTLING:
  proceeds, with a `widenTolerance=true` flag riding along in `PendingColorSample`. STABLE:
  proceeds normally.
  (3) `MarkerColorProfile.widened(factor)` (new extension in `MarkerColorProfile.kt`): scales
  `hueTolerance`/`satTolerance`/`valTolerance` by the factor — the real fields, not the prompt's
  invented `hueRange`/`satRange`/`valRange`, which don't exist on this profile shape. Deliberately
  leaves `minSaturation`/`minValue` (the floor-based accept/reject gate) untouched — only the
  distance-scale tolerance fields widen. Applied in `BarPathLiveAnalyzer.analyze()` right after
  `sampleColorPatch` computes the raw profile, before it's stored as `colorProfile`.
  (4) `angularVelocityMagnitudeAtTap` rides through `PendingColorSample` → `BarPathLiveAnalyzer`
  (logged via `Log.i("BarPathColorSample", ...)` alongside the resulting profile, genuinely
  correlated in one line rather than two disconnected log calls from different threads/times) →
  `LiveFrameResult.sampledAngularVelocityMagnitude` → a new `liveColorSampleAngularVelocity`
  StateFlow in the ViewModel, cleared on RE-TAP. **Scope call, flagged rather than silently
  under-built**: this is in-memory for the capture session only, not written to Room — the color
  profile itself isn't persisted either (it only configures the live tracker at runtime), so
  persisting just the stability reading without the profile it was measured against wouldn't
  support real cross-session correlation anyway. True "correlate with tracking quality later"
  would need a new persisted calibration-diagnostics table; out of scope unless asked for.
  (5) UI: `StabilityIndicator` composable (top-left, stacked above the existing
  `LiveTrackingReadout` in a shared Column so they don't overlap) — colored dot (DangerRed/
  PowerAmber/NeonGreen, all existing theme tokens, no hardcoded colors) + label, pulsing alpha via
  `rememberInfiniteTransition` only in SETTLING. Hidden once `liveColorLockedOn` — "only needed
  pre-tap," per spec.
  14 new unit tests (4 CameraStability threshold/magnitude tests, 4 MarkerColorProfile.widened
  tests, plus reuse of existing ColorPatchSampler/analyzer test infra — no changes needed there).
  KNOWN GAP: unverified on a real device this session, same standing caveat as the whole live VBT
  stack — whether the 0.05/0.15 rad/s thresholds actually feel right in the hand (too twitchy, too
  lenient) is a real tuning question that needs a phone, not just math.
  versionCode 59, versionName 0.44.0.
- [x] Sprint 45 — lock-on targeting reticle (v0.45.0): the "magnet" state between a successful
  tap and the lift starting — confirms the tracker actually found (and is holding) the right
  object before the user trusts it enough to lift.
  Two real mismatches flagged before building, not silently worked around: (1) the prompt asked
  for a custom `android.view.View` + `ValueAnimator`/`ObjectAnimator` — this project's CLAUDE.md
  lists "Compose only. No XML layouts, ever" as a NON-NEGOTIABLE rule. Built as a Compose
  composable on a Compose `Canvas` instead, using Compose's own first-party animation APIs
  (`Animatable`, `animateFloatAsState`, `spring()`, `rememberInfiniteTransition`) — genuinely
  first-party to this UI toolkit, so "no third-party animation libraries" is honored in spirit,
  just through Compose's own system rather than the View-system one. (2) `BarTrailOverlayView`
  does not exist (grep-confirmed) — no live trail overlay was ever built (explicitly deferred in
  Sprint 37/40 as a materially different architecture, CameraX `ImageAnalysis` + live rendering).
  Implemented the fade-out-on-MOVING behavior the reticle itself needs; skipped "BarTrailOverlayView
  becomes visible" since there's nothing to make visible — that remains its own separate, larger,
  not-yet-built feature.
  (1) `domain/util/LockOnTracker.kt` (pure, no Android — mirrors `LiftPhaseDetector`'s pattern of
  a small stateful class driven by per-frame updates): `ReticleState{SEARCHING,ACQUIRING,LOCKED}`,
  literal threshold rules from spec (5 consecutive detections -> LOCKED; any pre-lock miss resets
  the streak; once LOCKED, misses are tolerated up to 10 consecutive frames before reverting to
  SEARCHING with a one-shot `justLostLock` flag). Confidence = 1 - coefficient-of-variation of a
  10-frame blob-diameter window (a real marker holds roughly constant apparent size; a false
  positive — a shirt, a reflection — tends to fluctuate). This is explicitly a DIFFERENT axis from
  `LiftPhaseDetector` (detection-quality vs. rep-timing), not a replacement or a merge. 10 unit
  tests (every transition, the pre-lock-vs-post-lock miss-tolerance asymmetry, confidence on
  stable vs. wildly-varying diameter, reset).
  (2) `BarPathLiveAnalyzer`/`LiveFrameResult` gained `blobDiameterPx`/`frameWidthPx`/
  `frameHeightPx` (all additive, existing detection data that was being computed and discarded —
  no new detection logic). `BarPathCaptureViewModel` owns the `LockOnTracker` instance, feeds it
  from `onLiveResult` only once `liveColorLockedOn` is true (pre-tap, there's no profile to detect
  against, so the reticle has nothing to show) — new `reticleState`/`reticleConfidence`/
  `liveMarkerFrame`/`lockLost` StateFlows, all reset together on a fresh sample or RE-TAP.
  (3) `presentation/screens/barpath/LockOnReticle.kt`: SEARCHING (rotating dashed white circle at
  the last tap point, 360°/2s), ACQUIRING (amber, pulsing 80%<->40% alpha over 600ms, radius
  animating toward the detected blob size), LOCKED (green camera-autofocus-style corner brackets
  — 4 hand-drawn L-shapes, not a full square — snapped to the blob bbox + 8dp padding via a
  `spring()` "snap" animation, "Locked ✓" label fading after 1.5s, a confidence bar colored
  green/amber/red by the 0.7/0.4 thresholds, and a "LIFT WHEN READY" prompt after 1s of sustained
  lock — all via fresh `LaunchedEffect(Unit)` scopes that correctly restart every time LOCKED is
  freshly (re)entered, since this branch is only composed while state==LOCKED). Position exponential
  smoothing (spec's literal `pos = pos*0.7 + new*0.3`) via a `LaunchedEffect` keyed on the raw
  target. Whole reticle fades over 300ms when `livePhase == MOVING`. A separate `LockLostBanner`
  ("Lost marker — retap to reselect" + a RETAP button reusing the existing `onRetapColor()` from
  Sprint 39/40) — per spec, does NOT reset the session, just re-arms the tap-catcher with the
  existing profile still configuring the analyzer as a starting point.
  KNOWN GAP, and the important one: [xPx]/[yPx] -> screen-position mapping reuses the SAME
  approximation already flagged for tap-to-sample (Sprint 39/44) — assumes the downsampled
  analysis buffer and the displayed preview box share aspect ratio/crop, no correction for
  CameraX's FILL_CENTER possibly cropping Preview and ImageAnalysis differently. This is the first
  time that assumption becomes visually consequential (a positioned overlay snapping to a point on
  screen, not just a numeric debug readout) — unverified on a device, same standing caveat as the
  whole live VBT stack.
  versionCode 60, versionName 0.45.0.
- [x] Sprint 46 — continuous live VBT session, wired end-to-end (v0.46.0): the "full coherent
  journey" request — camera opens, tap once, then every subsequent rep auto-detects with no
  further taps, until the user ends the session.
  **Real scope fork, asked before building** (AskUserQuestion): the rep-summary card's "Mean
  Propulsive Velocity: X.XX m/s" implies calibrated physics, but the live pipeline has never had a
  real pixels-per-meter scale (that only ever comes from post-hoc calibration on a *completed*
  recording — the whole existing offline pipeline: SG smoothing, gyro compensation, dual-marker
  correction, all operate on ONE finished video file, not a continuous multi-rep live stream).
  Three options laid out: (a) live uncalibrated numbers, honestly labelled, buildable now; (b) a
  new one-time inline scale-calibration step before the first rep, for real m/s thereafter; (c)
  segment the continuous recording per rep and run the full offline pipeline + save real video per
  rep — by far the largest build. User picked (a).
  Also flagged: `BarTrailOverlayView` doesn't exist (checked again) — built new this sprint, since
  STEP 4 explicitly needs it and it's squarely in scope now, unlike prior sprints where it was
  correctly out of scope.
  **A real latent bug/rough-edge found while wiring this, not part of the original ask**: read
  `LiftPhaseDetector.kt` before wiring the "no tap between reps" requirement, and confirmed
  `COMPLETE -> READY` already transitions fully automatically (500ms, self-rebaselining) and READY
  already actively watches for the next onset with zero external calls — meaning the old manual
  "START REP" button was only ever load-bearing for the very FIRST rep of a session, not the
  ones after. Replaced it with a single `LaunchedEffect(liveColorLockedOn) { recorder.startRep() }`
  firing once per lock-on — genuinely satisfies "auto-detect every rep, no tap between reps"
  including rep 1, and removes a UI element that was redundant for every rep after the first
  (a real UX improvement discovered via code-reading, not assumed).
  (1) `BarPathCaptureViewModel` — "Continuous live rep session" section: accumulates
  `TrackedFrame`s (reusing the existing domain model, timestamped via `System.currentTimeMillis()`
  since there's no calibrated frame timestamp live) while `phase == MOVING`; on
  `LiveFrameResult.repJustCompleted` (fires with `phase==COMPLETE` — verified before assuming, so
  the accumulate-then-check call order in `onLiveResult` is correct without a special case),
  computes `LiveRepSummary` (mean velocity via the SAME total-displacement/total-time formula
  shape the offline pipeline uses, just unscaled pixels; peak; range-of-motion in px).
  **Deliberately never written to `BarPathAnalysis`/`bar_path_metrics`** — that table's fields are
  real physical units, consumed as such by `ExerciseDetailScreen`'s velocity chart and
  `RepCardGenerator`'s share card; writing fake numbers into real-labelled columns would silently
  corrupt both. Kept in an in-memory `liveSessionReps` list instead (session-lifetime only, matches
  the chosen scope's "no video/no persisted record" limits) — `onSaveRep`/`onDiscardRep` just
  manage that list + clear per-rep accumulation; `onShareLiveRep` explains why sharing isn't wired
  (a real share card built around real m/s would misrepresent a relative number) rather than
  silently no-op'ing. `onEndLiveSession` stops the loop and clears session counters — does not
  navigate away (no such callback exists on this screen) and doesn't touch the separate manual
  RECORD/STOP + offline-analysis flow, which remains fully independent and unaffected.
  (2) `presentation/screens/barpath/LiveTrailOverlay.kt` (new): velocity-colored polyline through
  accumulated MOVING-phase points, reusing `velocityColorArgb` (built for the calibrated offline
  replay screen, 0.2-0.8 m/s anchors) purely as a color-gradient shape — documented as a visual
  approximation, not a claim of matching real velocity zones, since this trail's numbers are the
  same uncalibrated relative readings.
  (3) `presentation/screens/barpath/LiveSessionUi.kt` (new): `LiveSessionTopBar` ("● LIVE" +
  elapsed session timer — deliberately NOT labelled "REC", since no video is saved per rep in this
  mode and that framing would be misleading; rep count; ⊕ RETAP; ✕ END) and `RepSummaryCard`
  (labels every number "rel. speed" / "px", never bare "m/s" or "cm" — the whole point of the
  scope decision above).
  (4) `BarPathCaptureScreen.kt` (`RecordingStep`): `LockOnReticle` now renders unconditionally
  (not gated on `liveColorLockedOn`) — its `reticleState` already defaults to SEARCHING pre-tap
  and its `tapAnchor` fallback already centers on the box, so this doubles as STEP 1's "subtle,
  not intrusive" ambient reticle hint for free, continuing seamlessly into real tracking once a
  tap lands. Removed the old standalone RE-TAP button (superseded by the top bar's). Tap-flash
  timing changed to the literal spec (200ms fade-in / 500ms hold / 500ms fade-out, was a single
  1500ms fade) — a real, deliberate replacement, not additive, since keeping two different flash
  timings for the same visual interaction made no sense.
  KNOWN GAP: this is Option (a) — every velocity/ROM number in this mode is relative, not real
  physics, by deliberate choice. Getting real m/s per rep without re-tapping (option b) or full
  per-rep video + offline pipeline (option c) are real, larger follow-ups if wanted later, not
  silently done here. Unverified on a real device this session, same standing caveat as the whole
  live VBT stack — now covering more surface area (continuous multi-rep cycling, the new trail
  overlay, the auto-startRep timing) than any single prior sprint.
  versionCode 61, versionName 0.46.0.
- [x] Bug fix (v0.46.1): "Recording failed — try again" on the manual RECORD/STOP flow (the
  offline record→calibrate→analyze path, not the continuous live session). Root cause: real race,
  not a device flake. `BarPathVideoRecorder.bindCamera` runs async — `ProcessCameraProvider
  .getInstance` resolves on a later main-executor tick, only then setting `videoCapture` — but the
  RECORD button in `BarPathCaptureScreen` was enabled on `hasPermission` alone. A tap before bind
  completed hit `videoCapture ?: run { onFinalized(null, ...) }` in `startRecording`, which
  `BarPathCaptureViewModel.onRecordingFinished` surfaces as exactly this message.
  Fix: `bindCamera` gained an `onBound: () -> Unit` callback, fired once `videoCapture` is
  genuinely set (both the with-live-analysis and without-analysis bind paths, including the
  high-speed-unavailable retry branch). `BarPathCaptureScreen` tracks `isCameraBound` from it and
  gates the RECORD button on `hasPermission && (isRecording || isCameraBound)`, showing "STARTING
  CAMERA…" in the brief window before bind completes instead of a tappable-but-doomed button.
  versionCode 62, versionName 0.46.1.
- [x] Sprint — Biomechanics Visualizer Phase 1 (v0.47.0), per `docs/biomechanics-spec.md`: a
  proportion-aware stickman animator showing how 4 fixed body archetypes (LONG_FEMUR/
  SHORT_FEMUR/PROPORTIONAL/WIDE_HIP) move differently through a squat. Two real deviations from
  the spec's literal prompts, flagged before building: (1) Compose-only, not Fragments/custom
  `View` — `StickmanCanvasView` became a Compose `Canvas` composable ([StickmanCanvas]), with
  the pure/testable topology (segment groups, draw order, floor-line logic) split into
  [StickmanRenderer], a genuinely Android-free object, same "pure core + thin Compose wrapper"
  shape as the VBT work. (2) domain/model, domain/repository, domain/usecase are FLAT in this
  project (confirmed via directory listing, not the spec's suggested nested
  `domain/biomechanics/`) — followed the established convention instead.
  (1) **Placeholder geometry**: rather than the spec's literal "all nodes at (0.5,0.5)" (would
  render nothing recognizable), wrote a one-time forward-kinematics generator
  (scratchpad `gen_biomechanics.py`, not shipped) converting spec section 7's hand-authored
  hip/knee/torso angle table into real normalized (x,y) node positions per archetype/phase — a
  single sagittal spine centerline (ankle→knee→hip→neck→head) with L/R nodes offset
  symmetrically at each joint height (the standard simplification stylized exercise-form
  diagrams use for depicting forward lean as a centerline shift). WIDE_HIP has no separate
  angle table in the spec (defined by hip width, not femur ratio) — reuses PROPORTIONAL's
  sagittal angles, widened hip half-width only. All 288 node coordinates bounds-checked by the
  generator before being written to the JSON assets. Explicitly a first pass — user chose
  "placeholder now, tune after seeing it render" over hand-authoring angles/ratios upfront.
  (2) **Domain layer**: `Archetype`/`LiftType`/`NodeId`/`NodePosition`/`StickmanKeyframe`/
  `ArchetypeAnimation`/`ArchetypeInfo` — all `@Serializable` directly (no separate DTO/mapper
  layer; these are pure value objects loaded once and cached, matching kotlinx.serialization's
  existing use in `BackupPayload`). Renamed the spec's "LiftPhase" enum to `BiomechanicsPhase`
  — [com.saiyanstrong.domain.util.LiftPhase] already exists (the VBT rep-timing state machine,
  IDLE/SETTLING/READY/MOVING/COMPLETE) — a same-simple-name collision that would force an
  import alias the moment a screen needs both, which Phase 2B (VBT bar-path overlay) explicitly
  will. `BiomechanicsRepository`/`Impl` mirror `ExerciseMediaRepositoryImpl`'s load-once-
  Mutex-cache shape, reading from bundled assets (always present, no network/cache-file
  fallback chain needed) via `kotlinx.serialization.json.Json { ignoreUnknownKeys = true }`
  (matching `BackupSerializer`'s existing convention). `getAnimation` throws
  `IllegalStateException` for the (currently unreachable) DEADLIFT case — Phase 1 ships SQUAT
  only, per the spec's own acceptance criteria; the Lift Selector shows DEADLIFT disabled
  ("SOON") rather than omitting it.
  (3) **Persistence**: `UserPreferencesDataStore` gains `selectedArchetypeName` (String, default
  "PROPORTIONAL") and `biomechanicsDisclaimerShown` (Boolean) — same key/method precedent as
  every other DataStore-backed preference in this file; `UserRepository`/`Impl` convert
  String↔`Archetype` at that boundary (invalid/corrupt names fall back to PROPORTIONAL rather
  than crash).
  (4) **UI**: `ArchetypeSelectionScreen` (2×2 grid, live standing-pose stickman per card,
  first-run disclaimer `AlertDialog`, selection persists, "Compare all four →") →
  `LiftSelectorScreen` → `BiomechanicsVisualizerScreen` (stickman + scrub slider +
  mechanical-facts/irrelevant-cue/stance-cue cards, "Compare with another build") →
  `BiomechanicsCompareScreen` (one screen backs both the 2-up and 4-up entry points, grid
  column count adapts to entry count, one synced slider). `StickmanInterpolator` (new,
  `domain/util/`) is the pure linear keyframe blend from spec section 12's literal formula —
  unit-tested including exact segment-boundary landings and out-of-range clamping. Content
  copy (mechanical facts/stance cue/irrelevant cue) follows spec section 3's mechanical-not-
  prescriptive language policy throughout; LONG_FEMUR's copy is verbatim from the spec's own
  Screen 3 mockup, the other 3 archetypes composed analogously.
  (5) **Nav**: 4 new routes (`biomechanics`, `biomechanics_lift/{archetype}`,
  `biomechanics_visualizer/{archetype}/{lift}`, `biomechanics_compare/{archetypes}/{lift}` —
  comma-joined archetype names in one path segment); new 6th bottom-nav tab "Body"
  (`Icons.Default.Accessibility`) between Exercises and Settings; the 3 non-selection routes
  hide the bottom bar like `bar_path_capture` already does.
  (6) **Tests**: `StickmanRendererTest` (segment-pair coverage matches the spec's literal list
  exactly, draw-order grouping, floor-line placement including the no-foot-node fallback) +
  `StickmanInterpolatorTest` (7 tests: boundary landings, clamping, single/empty-keyframe
  edge cases) — both fully pure, no Robolectric needed, following this project's established
  "pure core, untested Compose shell" split.
  KNOWN GAPS, explicitly deferred: (a) the placeholder geometry has never been seen rendered on
  a device or emulator this session — angles/ratios are a defensible first pass per the forward-
  kinematics model, not a validated one; tune after a real look, per the user's own chosen plan.
  (b) Deadlift keyframes, the Phase 2A femur-ratio continuous slider, and the Phase 2B VBT
  bar-path overlay are all out of scope, per spec sections 10-11 — not started. (c) Coach-tier
  per-athlete archetype assignment (Phase 2C) not started.
  versionCode 63, versionName 0.47.0.
- [x] Bug fix + simplification (v0.47.1): first real-device look at v0.47.0 surfaced a genuine
  bug plus a clunky-visuals complaint. Fixed both at the root rather than patching symptoms.
  **Root cause of "movement isn't correct"**: `StickmanInterpolator` was lerping the 18 baked
  (x,y) `NodePosition`s between keyframes directly. Linearly interpolating the two ENDPOINTS of a
  rotating rigid segment does not trace the segment rotating — it traces a straight line between
  those two endpoints, which means the segment visibly SHRINKS through the middle of any rotation
  and only regains its true length at the keyframes themselves. Every limb was doing this on every
  scrub frame, which is exactly what "movement isn't correct" looks like.
  Real fix, not a patch: geometry is now driven by 3 angles (`PoseAngles`: hip/knee/torso, straight
  from spec section 7's table) run through a proper forward-kinematics engine
  (`domain/util/StickmanKinematics.kt`, ported from the old one-time Python generator into real
  runtime Kotlin) instead of 18 baked coordinates per keyframe. `StickmanInterpolator` now lerps
  the 3 angle scalars (safe — no geometry to distort) and calls kinematics fresh at every progress
  value, so a limb's on-screen length is always exactly `ratio × bodyScale` at every point in the
  animation — it can't warp. Locked in with a real regression test
  (`StickmanKinematicsTest`/`StickmanInterpolatorTest`: hip-to-knee distance asserted constant
  across 11 sampled progress steps, not just the 4 keyframes).
  **"make each limb adjustable"**: new `LimbRatios` data class (thighRatio, shankRatio,
  torsoRatio, headNeckRatio, footLenRatio, shoulderHalfRatio, hipHalfRatio, kneeHalfRatio,
  ankleHalfRatio, barRiseRatio, gripHalfRatio), one per archetype, each a plain named number in
  the JSON asset — this IS what makes "long femur" mean something concrete (bigger thighRatio,
  smaller shankRatio) and what makes every limb independently tunable without touching code.
  `ArchetypeAnimation` gained a `limbRatios` field; `keyframes_squat.json` rewritten to the new
  angles+ratios shape (much smaller file — ~4 numbers/phase instead of 18 coordinate pairs).
  **"simplify... too clunky"**: joint dots shrunk 8dp/12dp → 3dp/5dp; limb stroke 4dp → 3dp; floor
  line changed from dashed to plain solid; removed the redundant wrist-to-BAR limb stub segments
  (the dedicated bar line already terminates exactly at the wrist by construction, so the stub was
  double-drawing a few px under it) — a deliberate simplification away from the spec's literal
  segment list, called out in `StickmanRenderer`'s topology comment and the updated test. Arms
  simplified to a straight shoulder→wrist line with the elbow placed at the exact midpoint (no
  independent upper-arm/forearm ratio, no kink) — the bar itself is now modeled as rigidly
  attached to the upper back via `barRiseRatio`, rotating with torso lean the way a racked bar
  actually does, with the two wrists positioned symmetrically around it via `gripHalfRatio`.
  Removed the now-dead `armRatio` field from `LimbRatios` (the straight-line/midpoint elbow design
  made it unused) rather than ship an unread parameter.
  KNOWN GAP unchanged: still not re-verified on a real device this session — the fix is
  algebraically guaranteed to eliminate the warping (proven by the regression test, not just
  assumed) and the visual simplifications are straightforward, but "looks right on screen" is the
  user's call on the next real look, per the same "tune after seeing it render" plan as before.
  versionCode 64, versionName 0.47.1.
- [x] Sprint — real squat mechanics + Custom Proportions (v0.48.0), per SPEC.md: user tried
  v0.47.1 and asked for two more things via a `/spec` round (clarifying questions asked and
  answered first): (1) the animation still didn't move like a real squat — the bar should stay
  over mid-foot regardless of torso lean, and the hip should actually drop below the knee at
  depth; (2) live, permanent, per-user sliders for each limb, not just JSON tuning.
  (1) **Real depth bug found and fixed** (not just tuned): `StickmanKinematics`'s thigh-angle
  formula damped the knee-driven deviation by ×0.5, which meant even a fully-flexed knee could
  never rotate the thigh past horizontal — the hip could geometrically never drop below the knee
  no matter what angles the JSON specified. This is why "movement isn't perfected" persisted
  after v0.47.1's separate (correct) interpolation fix. Removed the damping (thigh now deviates
  from the shank's angle by the *full* `180° - kneeAngleDeg`, the textbook 2-link hinge-chain
  relationship) and deepened every archetype's PARALLEL/BOTTOM knee angles so real depth is
  actually reached (verified numerically per archetype, not assumed — e.g. LONG_FEMUR BOTTOM
  knee 80°→58°). `PoseAngles.hipAngleDeg` stays in the model (matches spec's authored table,
  available for future use) but is deliberately not fed into this geometry — documented as a
  stated simplification, not silently dropped.
  (2) **Bar-over-mid-foot**: after the angle-driven chain builds the rig, every node from the hip
  up (hip/torso/head/arms/bar) is shifted horizontally so the bar lands exactly on mid-foot — a
  simple translation per the user's own explicit choice over a full IK solve. The foot itself
  (ankle/knee/toe) is never shifted (planted the whole rep). Tradeoff, documented in code: the
  rendered thigh segment can be a few percent off its ratio-defined length after this
  correction — the *only* segment affected, since shank (neither endpoint shifts) and torso/
  head-neck/arms (both endpoints shift by the identical amount, cancelling in the difference)
  all stay provably exactly rigid, locked in by regression tests.
  (3) **Custom Proportions**: new `Archetype.CUSTOM` (5th, permanent option, not a replacement).
  `GetArchetypeAnimationUseCase` composes `BiomechanicsRepository` (PROPORTIONAL's angle
  template + content) with `UserRepository` (the user's saved `LimbRatios`) for CUSTOM, rather
  than either repository depending on the other — cross-repository resolution lives at the
  use-case layer per Clean Architecture. New `customLimbRatiosJson` DataStore key (same
  get/set-through-UserRepository precedent as `selectedArchetypeName`), defaulting to
  PROPORTIONAL's own ratio values until saved. New `CustomProportionsScreen`/`ViewModel`: live
  stickman + scrub slider + 6 sliders (femur/thigh, shin/shank, torso, shoulder width, hip
  width, foot length ratios — `kneeHalfRatio`/`ankleHalfRatio`/`barRiseRatio`/`gripHalfRatio`
  stay fixed, not user-facing proportions). Dragging updates the preview immediately, no
  debounce (pure local computation). Tapping the "Custom" card (added to `archetypes.json`,
  which is why it automatically got a live standing-pose thumbnail on the selection grid for
  free via the existing generic `Archetype.entries` loop) navigates straight to this screen;
  SAVE persists the ratios and opens the full visualizer. "Compare all four" explicitly excludes
  CUSTOM (it's not one of the 4 fixed body types that feature was built to compare).
  (4) Two real test bugs caught and fixed while re-deriving expected values after the shift:
  comparing `L_ANKLE`-to-`L_KNEE` directly (or reading `L_ANKLE.x` alone as "mid-foot") is wrong
  whenever two joints carry *different* half-widths (`ankleHalfRatio` ≠ `kneeHalfRatio`) — the
  true centerline has to be recovered via the L/R midpoint, which is exact by symmetry. Both
  `StickmanKinematicsTest` and `StickmanInterpolatorTest` had this bug; fixed with a shared
  `centerline()` helper rather than papering over it with a looser tolerance.
  KNOWN GAP unchanged: still not re-verified on a real device this session. The depth and
  bar-over-midfoot fixes are proven by regression tests (exact equalities, not just "looks
  plausible"), and the slider-range defaults (§7 of SPEC.md) are a first pass flagged as
  adjustable — real device feedback is still the next step, per the same standing plan.
  versionCode 65, versionName 0.48.0.
- [x] Femur length + slider feel (v0.48.1): user tried v0.48.0 — femurs still read too long, and
  dragging a Custom slider didn't visibly move the torso/bar. Two separate, real causes.
  (1) **Femurs too long**: the thigh:shank split (leg total held constant at 0.50 across every
  archetype) had its center at thigh=0.250 — shifted the center to 0.230, keeping each
  archetype's relative differentiation (LONG_FEMUR still noticeably longer-femured than
  SHORT_FEMUR) but reading shorter overall: LONG_FEMUR 0.280→0.260, SHORT_FEMUR 0.220→0.200,
  PROPORTIONAL/WIDE_HIP 0.250→0.230 (shank correspondingly 0.220→0.240, 0.280→0.300, 0.250→0.270
  — leg total unchanged, so this doesn't disturb the already-verified depth guarantee, which is
  angle-only and independent of ratio values). `DEFAULT_CUSTOM_RATIOS`
  (`UserRepositoryImpl`)/`CustomProportionsViewModel.DEFAULT_RATIOS` updated to match. Widened
  the Custom screen's thigh (0.18–0.32→0.14–0.32) and shank (0.18–0.32→0.16–0.34) slider ranges
  so a full drag reads as a genuinely different build, not a nudge.
  (2) **"Slider moves but torso/bar don't"**: not a wiring bug — `buildNodes` is a pure function,
  every node always recomputed fresh from the current ratios, no caching. The real cause: the
  screen defaulted to the STANDING pose (progress 0), where torso lean is already near-vertical
  (angle-template-driven, so it doesn't depend on any ratio) and `thighLean ≈ 0°` regardless of
  thighRatio's value — at that exact angle, `rotateUp(length, 0°)` has zero horizontal
  component, so a thigh-ratio change at STANDING is *purely* vertical and easy to miss. Changed
  `CustomProportionsViewModel`'s initial `sliderProgress` from 0f to 0.65 (mid/deep descent) so
  every slider's effect on torso position and bar height is visible the moment the screen opens,
  no manual scrub required first.
  Flagged, not silently changed: the bar's *x*-position specifically is pinned to exactly
  mid-foot by the v0.48.0 correction (an explicit, deliberate invariant from the user's own
  earlier request) — no ratio change can move bar.x, by design. Bar *height* (y) and everything
  above the knee still responds fully; only the horizontal bar-path component is intentionally
  inert. Not resolved either way without asking, since undoing it would contradict the prior
  explicit request.
  versionCode 66, versionName 0.48.1.
- [x] Turntable view + perfectly rigid proportions (v0.49.0), per SPEC.md `/spec` round: user
  asked for two more things after trying v0.48.1 — rotate the stickman to view it from different
  angles, and stop letting the squat correction distort limb proportions at all. Two clarifying
  questions asked and answered first: fake-3D turntable (not a real 3D rig, not a plain canvas
  tilt) over the other rotation options; and, told explicitly that perfect proportions and the
  exact bar-over-mid-foot pixel pin now conflict (only the thigh was ever the tradeoff), user
  picked perfect proportions, dropping the pin.
  (1) **Removed the bar-over-mid-foot correction entirely**: `StickmanKinematics.buildNodes`'s
  v0.48.0 horizontal-shift block (`midFootX`/`correction`/`hipC`/`neckC`/`headC`/`barC`) is gone
  — `hip`/`neck`/`head`/`bar` are used directly from the angle-driven chain, uncorrected. Since a
  translation can't move a joint without changing the segment lengths on either side of it, this
  was the one thing keeping the thigh off its exact ratio; removing it means every limb (shank,
  thigh, torso, head-neck) now holds `ratio × bodyScale` exactly, at every interpolated frame, no
  exception. The bar still lands close to mid-foot as a side-effect of the chain (torso lean
  partially offsets hip travel), just no longer force-pinned to the literal pixel.
  (2) **Fake 3D turntable**: new pure `StickmanKinematics.applyYaw(nodes, yawDegrees)` — every
  node's x-deviation from the fixed mid-foot pivot (`ANKLE_X`) is scaled by `cos(yawDegrees)`.
  At yaw 0° output is identical to today; toward ±90° the whole silhouette foreshortens to a thin
  vertical sliver at the pivot, like spinning a flat paper cutout — not a real 3D projection (no
  per-node depth data exists), by explicit design choice. Applied at render time only, downstream
  of `StickmanInterpolator.interpolate(...)`, never inside `buildNodes` — every existing
  kinematics/interpolation test keeps asserting against the un-rotated rig, unchanged.
  (3) **Drag-to-rotate, no new persistence**: `StickmanCanvas` gained a `pointerInput { detect
  DragGestures { ... } }` modifier — dragging horizontally anywhere on the canvas adjusts a
  `remember`ed `yawDegrees` (0.35°/px, clamped ±80° to avoid the degenerate 90° sliver) and
  re-applies `applyYaw` before drawing. Because the state lives in `remember` at the `Stickman
  Canvas` call site itself, every screen that already hosts one — `BiomechanicsVisualizerScreen`,
  `BiomechanicsCompareScreen` (each grid panel rotates independently), `CustomProportionsScreen`
  — picked up the gesture for free, zero ViewModel/UiState plumbing needed. Yaw is session-only
  (resets to 0° next time the screen opens), consistent with "viewing convenience, not a body
  setting" — `ArchetypeSelectionScreen`'s small static preview cards were left out on purpose,
  not worth the gesture surface on a thumbnail.
  (4) Tests: `StickmanKinematicsTest`'s old exact bar-over-mid-foot test is gone (the invariant no
  longer holds by design); the rigidity test now asserts thigh length too, alongside shank/torso/
  head-neck (renamed to say so); `StickmanInterpolatorTest`'s equivalent bar-pin test removed,
  its shank-rigidity test's stale comment updated. Two new `applyYaw` tests: identity at 0° (exact
  equality with the un-rotated nodes) and a squash-toward-pivot sweep (every node's distance from
  the pivot strictly shrinks from 0°→45°→90°, landing exactly on the pivot at 90° where cos=0).
  Full existing suite re-run and confirmed green, not just the new/changed tests.
  KNOWN GAP unchanged: none of this has been tried on a real device this session — the drag
  sensitivity (0.35°/px) and the ±80° clamp are first-pass defaults, worth tuning once actually
  dragged on a phone. This is also a genuine step back on mechanical accuracy vs. v0.48.0 (the
  bar is no longer pinned to mid-foot) — flagged, not silently absorbed; the user chose perfect
  proportions over that pin when told the tradeoff explicitly.
  versionCode 67, versionName 0.49.0.
- [x] Femur ↔ torso angle coupling (v0.50.0), per SPEC.md `/spec` round: user tried v0.49.0 and
  said the sliders still felt disconnected — "when i move the femur length the torso angle should
  also move when i move the torso slider the femur angle should change." One clarifying question
  asked (one-way physical coupling vs. two-way with an explicitly-labeled comfort nudge); user
  picked two-way.
  This also **resolves** the tension the last two specs kept trading off rather than fixing:
  v0.48.0 pinned the bar over mid-foot via a post-hoc *translation*, which broke thigh rigidity;
  v0.49.0 dropped that correction, restoring rigidity but losing the bar-over-mid-foot guarantee.
  Solving for torso lean as a *rotation* instead of translating anything gets both at once — a
  rotation about the hip never changes segment length.
  (1) **Femur → torso (real balance equation)**: `StickmanKinematics.buildNodes` no longer reads
  `PoseAngles.torsoAngleDeg` at all — new private `solveTorsoLean(ratios, ankleX, hip)` picks the
  torso lean so `ankleX + shankDx + thighDx + (torsoRatio + barRiseRatio) × bodyScale ×
  sin(torsoLean) == midFootX`, i.e. the bar lands back over mid-foot given wherever the
  knee-driven ankle→knee→hip chain put the hip. `sin(...)` clamped to `[-1,1]` before `asin`,
  final angle clamped to `[0°,90°]` — both defensive, not expected to trigger for any
  slider-reachable ratio. Hand-verified before writing code: at LONG_FEMUR's own BOTTOM
  ratios/angles the solve yields a visibly larger torso lean than PROPORTIONAL's, matching this
  app's own archetype content copy ("Forward torso lean is greater than standard" for
  LONG_FEMUR) that the kinematics never actually enforced until now.
  (2) **Torso → femur (explicit comfort factor, not physics)**: `thighLean` gains a
  `comfortScale = 1 + THIGH_TORSO_COMFORT_GAIN × (torsoRatio - TORSO_REFERENCE_RATIO)` multiplier
  on the existing knee-driven deviation, clamped to `0.6..1.4` so it can never zero out or invert
  the knee-driven rotation direction. `TORSO_REFERENCE_RATIO` = PROPORTIONAL's own torso ratio
  (0.29) — at that exact value `comfortScale == 1.0` and behavior is unchanged, so the 4 fixed
  archetypes whose torso ratio sits near that reference barely move; CUSTOM's wider slider range
  (0.20–0.36) is where this is most visible. KDoc is explicit that this direction is a stylistic
  nudge with no real biomechanical justification, unlike (1).
  (3) `PoseAngles.hipAngleDeg` *and* now `torsoAngleDeg` both sit unused in the model (kept for
  content/reference, same precedent already established for `hipAngleDeg` since Sprint —
  Biomechanics Visualizer Phase 1) — every pose is now driven entirely by `kneeAngleDeg` (depth)
  plus the ratios themselves.
  (4) Tests: `StickmanKinematicsTest` gains a femur→torso coupling test (two different
  `thighRatio`s at the same knee angle produce measurably different solved torso lean, read back
  via a new `torsoLeanOf`/`thighAngleOf` helper pair using `atan2` on the built nodes rather than
  re-deriving the angle independently) and a torso→thigh coupling test (same shape, opposite
  direction). Also restored a bar-near-mid-foot regression test (now legitimately exact again,
  not dropped like in v0.49.0) since the balance equation guarantees it as a direct consequence,
  not an approximation. Full existing suite (rigidity, depth, yaw, interpolator, renderer) re-run
  and passed unchanged — no archetype angle table needed re-deepening.
  KNOWN GAP unchanged: none of this has been tried on a real device this session — the
  `THIGH_TORSO_COMFORT_GAIN` value (1.5) and its `0.6..1.4` clamp are first-pass defaults, worth
  tuning once actually dragged on a phone, same as the turntable's drag sensitivity from v0.49.0.
  versionCode 68, versionName 0.50.0.
- [x] VBT fix & simplify to one robust flow (v0.51.0), per SPEC.md `/spec` round: user reported the
  camera bar-path feature broken across the board (nonsense numbers, crashes, confusing
  calibration, tracking losing the bar) and chose "simplify to one robust flow + verify" over
  targeted patches, deferring the marker approach to "pick what's most reliable." The feature had
  accumulated ~17 files and four overlapping capture/calibration mechanisms across a dozen sprints,
  none verified end-to-end against real footage.
  (1) **The biggest wrong-numbers bug wasn't tracking — it was the analysis window.**
  `AnalyzeBarPathUseCase` was called with `concentricStartMs=first`/`concentricEndMs=last`, i.e.
  the WHOLE clip. For a full descend-then-ascend rep the bar starts and ends standing → net
  vertical displacement ≈ 0 → mean concentric velocity ≈ 0, while peak velocity gets grabbed from
  the eccentric (downward) phase. That exactly reproduces the "0.00 mean, implausible peak" nonsense
  from the first real-footage test (v0.25.1), which had been misattributed entirely to a tracking
  spike. Fix: new pure `domain/util/ConcentricDetector.kt` — finds the ascent (bottom = max yPx →
  highest subsequent point = min yPx), falls back to the whole clip when no clear ascent exists
  (pure descent, too-short window). `BarPathCaptureViewModel` feeds that window to
  `execute`/`trackFrames`. The analyzer's internal physics is untouched; only its input window
  changed. 7 unit tests (`ConcentricDetectorTest`): full squat returns the ascent, monotonic
  deadlift returns ~whole clip, pure descent/too-short fall back, unordered input sorted, net
  displacement genuinely upward, <2 samples null.
  (2) **Killed the dual-marker default** — the single most fragile thing in the feature. It was the
  default (`useDualMarkerMode=true`), needed two *distinct* colors a *precise* known distance apart,
  and if the reference marker was ever mis-detected the scale fell back to `firstNotNullOfOrNull{}
  ?: 0.0` → a zeroed analysis. Removed dual-marker mode entirely from the flow: the UiState fields
  (`useDualMarkerMode`/`markerBSamplePoint`/`colorProfileB`/`referenceDistanceCm`), the confirm
  branch, and the mode toggle are gone. Single-marker + tap-two-reference-points (a plate is ~45 cm
  across) is now the only calibration path — scale is measured once from a still frame instead of
  depending on a second marker tracked across every frame.
  (3) **Crash hardening** — the confirm path wraps every native/IO boundary (`trackMarker`,
  `execute`/`trackFrames`, `videoDimensions`) in `runCatching`, routing any failure to a clear
  ERROR step instead of crashing; the recorder-level guards (v0.42.1/v0.46.1) and the
  gallery-import/first-frame guards already existed and stay.
  (4) **Simplified the recording screen** — stripped the live reticle, live velocity readout,
  tap-to-color-during-recording, stability indicator, continuous live rep session
  (summary/trail/session-bar), high-speed toggle, and START REP overlays. The recording step is now
  just: camera preview + RECORD/STOP (gated on real bind completion) + IMPORT FROM GALLERY
  (standalone) + tips + a snackbar. `bindCamera` is called with `onLiveResult = null`, so the
  third (ImageAnalysis) camera stream — the most device-fragile bind and a suspected crash source —
  is never bound in the default flow. The live-session/reticle/high-speed engine code remains
  dormant (unreferenced) rather than deleted this pass, per the spec's "reliability first, code
  purge later" boundary.
  (5) **See-it-worked** — the RESULTS screen's tracked-path preview (full-clip `trackedSamples`
  over the calibration frame, green start / red end) is retitled "should follow the bar in a clean
  line" so a jagged/teleporting path is an obvious signal to distrust the numbers before saving.
  The dual-marker-only PpmChart was removed from results.
  (6) One linear calibration UX: numbered prompts (1. tap the marker → 2. tap each edge of a plate),
  reference-length field prefilled to 45 with an inline "a plate is ~45" hint, weight field
  (standalone), always-scrollable with ANALYZE reachable (the v0.28.0 scroll fix stays).
  KNOWN GAP — unchanged and central: real-footage validation still needs a physical device, which
  this session doesn't have. What changed is that the flow to validate is now ONE path instead of
  four, the single biggest numeric bug (whole-clip window) is fixed and unit-tested, and the
  on-results tracked-path preview makes the user's own device check a glance. The marker-tracking
  core (blob detection + nearest-neighbor, Sprint 28) is unchanged and still the thing a real
  recording must confirm. Not done: deleting the now-dormant dual-marker/live-session/high-speed
  files (`LiveSessionUi`/`LockOnReticle`/`LiveTrailOverlay`/`BarPathLiveAnalyzer`/
  `HighSpeedCapabilityChecker` and `trackMarkerPair`), a follow-up cleanup flagged in SPEC.md §3.
  versionCode 69, versionName 0.51.0.
- [x] VBT recording-failure diagnostics + quality fallback (v0.51.1): user reported recording
  still fails with "try again" after v0.51.0. That message comes only from
  `onRecordingFinished(path == null)`, and since the RECORD button is even tappable the camera
  bound fine (isCameraBound gates it) — so the failure is CameraX's actual record start/finalize
  on-device, and the app was discarding the real reason. No USB logcat available (user hasn't set
  up debugging), so this is a diagnostic + probable-fix pass, not a confirmed fix.
  (1) **Surface the real error**: `BarPathVideoRecorder.startRecording`'s `onFinalized` callback
  gained a 6th `errorDetail: String?` param; a new `describeRecordError(code, cause)` maps the
  `VideoRecordEvent.Finalize` error code (ENCODING_FAILED / RECORDER_ERROR / SOURCE_INACTIVE /
  NO_VALID_DATA / INSUFFICIENT_STORAGE / INVALID_OUTPUT_OPTIONS / etc.) plus the cause message to
  a short human string. The catch-branch and videoCapture-null branch pass their own details too.
  `BarPathCaptureViewModel.onRecordingFinished` appends the detail to the ERROR screen ("Recording
  failed — try again.\n(code 6: encoding failed — …)") so the user can read the exact reason back
  without logcat. Threaded through the screen's `onFinished` lambda (now 6-arg).
  (2) **Probable fix — quality fallback**: the recorder demanded a fixed `Quality.HD`; a bound
  camera that can't satisfy HD is a common cause of an immediate finalize-error on some devices.
  Changed to `QualitySelector.fromOrderedList([HD, SD], FallbackStrategy.lowerQualityOrHigherThan(SD))`
  so it resolves to whatever the device actually supports.
  KNOWN GAP: the actual failing error code on the user's device is still unknown until they run
  this build and read the message back — the quality fallback is the leading suspect but unconfirmed.
  If it still fails, the on-screen "code N: …" string is the next diagnostic; USB logcat would give
  the full stack if it comes to that.
  versionCode 70, versionName 0.51.1.
- [x] VBT recording crash FIXED — root cause confirmed (v0.51.2): the v0.51.1 diagnostic worked —
  user's error screen read "start failed: SecurityException To use the sampling rate of 0
  microseconds, app needs to declare the normal permission HIGH_SAMPLING_RATE_SENSORS." Not a video
  problem at all: `BarPathVideoRecorder.startRecording` registers the gyroscope (for offline shake
  compensation) at `SENSOR_DELAY_FASTEST` (0 µs), which on Android 12+ (API 31+) requires the
  `HIGH_SAMPLING_RATE_SENSORS` normal permission. `registerListener` threw `SecurityException`,
  which propagated to the outer catch and aborted the whole recording — an optional nice-to-have
  (gyro) was a hard dependency of recording. This had been failing every recording since gyro
  capture was added (Sprint 41, v0.39–0.41). Two-layer fix: (1) declared
  `HIGH_SAMPLING_RATE_SENSORS` in the main manifest (a normal permission — auto-granted, no runtime
  prompt, no privacy surface) so the intended fast gyro works; (2) wrapped the entire gyro
  setup/registration in its own try/catch so any future sensor failure (or a device that still
  rejects it, or has no gyro) disables shake compensation and continues recording rather than
  aborting — `trackMarker` already handles a null `gyroTimeline`. The v0.51.1 quality fallback
  (HD→SD) stays as complementary robustness. versionCode 71, versionName 0.51.2.
- [x] Sprint - mark-then-watch tracked playback (v0.52.0), per SPEC.md /spec round: user asked to
  upload a video, mark the bar's marker color, and "play the video while watching in real time the
  marker move with the bar and highlight its path." The *rendering* for this already existed
  (BarPathReplayContent, Sprint 38) but was buried at the very end of the flow (record - tap marker -
  tap 2 scale points - enter weight - analyze - THEN a replay button). This sprint makes that visual,
  tracked playback the immediate reward for marking the bar. Three clarifying questions answered
  first: watch-first (numbers optional), single-color trail + dot, applies to both recorded and
  uploaded videos.
  (1) Flow restructured (BarPathCaptureViewModel): CaptureStep is now RECORDING -> MARKING ->
  PROCESSING(track) -> PLAYBACK -> optional SCALE -> PROCESSING(analyze) -> RESULTS. After a video is
  obtained the user lands on MARKING (tap the marker to sample its color, no scale/weight); TRACK &
  PLAY runs trackMarker (color only, off-thread) ONCE and goes to PLAYBACK. The tracked samples are
  kept in state and reused verbatim by the optional analysis, so "get velocity numbers" never
  re-tracks. onCalibrationTap split into onMarkerTap/onScaleTap; onConfirmCalibration split into
  onTrackAndPlay (track->playback) + onConfirmScale (analyze reused samples->results);
  onGetVelocityNumbers (playback->scale), onReMark (playback BACK->re-mark).
  (2) New BarPathTrackPlaybackContent.kt: ExoPlayer/PlayerView (reused pattern) plays the video
  auto-playing/looping with a single-color (neon) growing trail + a white dot ringed neon sitting on
  the tracked marker at the current playback moment, synced via a new pure currentSampleIndex(samples,
  playbackMs) helper (4 unit tests). Reuses the existing pure computeFittedVideoRect for the letterbox
  mapping. Deliberately single-color (NOT velocity-colored) since there's no scale in this mode - a
  speed-colored trail would imply a real reading it doesn't have. GET VELOCITY NUMBERS button at the
  bottom; RE-MARK back button. Architecture is pre-track-then-synced-overlay (not literal per-frame
  analysis during playback) - smooth, and the dot never vanishes on a frame that failed to track;
  looks identical to live tracking.
  (3) Screen (BarPathCaptureScreen): CalibrationStep split into MarkingStep (frame + tap to sample
  color + TRACK & PLAY, no scale/weight) and ScaleStep (the old two-plate-edge taps + ref length +
  weight + ANALYZE, now optional/after). PLAYBACK renders BarPathTrackPlaybackContent full-screen
  (like the existing replay branch). The velocity-colored BarPathReplayContent, results, save, and
  share are unchanged, reached after GET VELOCITY NUMBERS -> ANALYZE.
  Bonus: this is now the tracking-verification tool the feature has needed since Sprint 26 - the user
  can see in two taps (mark -> TRACK & PLAY) whether the dot actually follows the bar, before trusting
  any number.
  KNOWN GAP: the marker->screen coordinate mapping and ExoPlayer sync are the same unverified-on-device
  pieces as the existing replay - but watching the dot track the bar is exactly the check that closes
  that gap, so this feature is self-verifying on a real device. versionCode 72, versionName 0.52.0.
- [x] VBT tracking performance + progress (v0.52.1): user tested v0.52.0 — recording worked and they
  reached TRACK & PLAY, but the app sat on "Tracking the marker…" (screenshot) looking frozen. Root
  cause: frame extraction is slow (each sample is a getFrameAtTime seek+decode) and there was no
  progress feedback, so a normal-but-slow track pass looked hung. Three fixes: (1) cap the sampled
  frame count — `BarPathFrameTracker.trackMarker` widens the interval so no clip yields more than
  `MAX_SAMPLES=150` samples (a long clip or a high-fps recording reporting a tiny interval could
  otherwise mean hundreds/thousands of seeks); ~150 over a rep is ample for velocity. (2) real
  progress — `trackMarker` gained an `onProgress: ((Float)->Unit)?` reporting timestampMs/durationMs
  per frame; `BarPathCaptureUiState.trackingProgress` threads it to a determinate ring + "Tracking
  the marker… N%" on the PROCESSING screen (indeterminate before the first frame / for the fast
  analyze pass). (3) bulk pixel read — `findMarkerCentroidInScaledBitmap` swapped per-pixel
  `getPixel()` (a JNI call each, ~50k+/frame) for one `getPixels()` array copy, a large real speedup
  of the pixel-scan portion. Blob/centroid logic unchanged (all findBlobs tests still green).
  versionCode 73, versionName 0.52.1.
- [x] Sprint - live tracked player, mark anywhere (v0.53.0), per SPEC.md /spec round: user wanted
  the tracking to feel live ("as soon as i press play the video should play and the marker moves")
  and to mark the bar partway through the clip ("i might put the marker later in the video since the
  lifting doesn't start at the beginning"). Three clarifying questions answered first: play-now +
  background-track (not literal per-frame real-time, which stutters), one player where you scrub and
  tap the bar anytime, and track from the mark point onward.
  Replaces the v0.52.0 two-step mark->watch. New flow (BarPathCaptureViewModel): CaptureStep is now
  RECORDING -> PLAYER -> optional SCALE -> PROCESSING(analyze) -> RESULTS (MARKING + track-PROCESSING
  + PLAYBACK gone). loadVideo reads only videoDimensions (fast metadata) and goes straight to PLAYER
  - no blocking frame extraction, so playback starts at once.
  (1) Live streaming track: BarPathFrameTracker.trackMarker gained startMs (track from the mark time
  to the end; the MAX_SAMPLES cap now applies over that span) and onSample (emit each position as
  found); driveRetrieverFrames starts at startMs. New extractFrameAt(videoPath, ms) samples the
  colour at the tapped frame. onMarkTap(videoX, videoY, atMs) samples the marker colour from that
  frame/point (one getFrameAtTime), then runs trackMarker(startMs=atMs, onSample=stream into a
  _liveSamples StateFlow) on a cancellable Job; the player overlay reads _liveSamples so the dot
  follows as tracking arrives (fully live once caught up on the loop). onReMark cancels + clears;
  re-tapping re-marks. Numbers reuse _liveSamples (no re-track).
  (2) Tap-to-mark coordinate mapping: new pure screenToVideoPx (inverse of computeFittedVideoRect;
  null for letterbox-margin taps) maps a tap on the PlayerView to full-res video pixels - 4 unit
  tests (centre, letterbox-margin-null, fitted-rect corners, degenerate dims). currentSampleIndex
  reused.
  (3) BarPathTrackPlaybackContent is now the live PLAYER: ExoPlayer auto-plays/loops; tapping the
  video pauses + maps the tap + calls onMarkTap; single-colour trail + dot from the streaming samples
  (draws nothing until playback reaches the mark, so no phantom dot before the lift); header toggles
  "Scrub to the lift, then tap the bar" -> "TRACKING" + RE-MARK; GET VELOCITY NUMBERS appears once
  tracked; errors shown inline (stay on the player to re-mark, not a dead-end error screen). Screen
  collects viewModel.liveSamples; MarkingStep removed; ScaleStep + ResultsStep + velocity replay
  unchanged.
  KNOWN GAP: same unverified-on-device coordinate mapping / ExoPlayer sync as the prior replay - but
  this is the self-verifying live check. Genuine frame-locked real-time was declined (decode slower
  than 33ms/frame -> stutter); "play now + background track = live on loop" is the chosen approach.
  versionCode 74, versionName 0.53.0.
- [x] Sprint - markerless template tracking (v0.54.0), per SPEC.md /spec round: user tried the live
  player and the tracking was "all over the place and not accurate" - dot offset from the tap, jumps
  to wrong spots, jittery, drifts. Root cause confirmed via answers: the user taps the bar/plate
  ITSELF (no coloured marker), and the tracker followed COLOUR, which can't lock onto a bare grey
  bar - it grabbed whatever grey blob was biggest and wandered. Fix: track a small image PATCH around
  the tapped point by appearance, not colour. User chose markerless + trace smoothing.
  (1) New pure util/barpath/TemplateMatcher.kt: normalized cross-correlation (NCC) over a grayscale
  search window - bestMatch(frame, template, centre, searchRadius) -> best-match centre + NCC score
  in [-1,1]. NCC (not SSD) so a linear brightness change between frames still matches. 6 unit tests
  (exact/shifted match, brightness invariance, featureless-template null, oversize null, mismatched-
  structure scores below the 0.4 accept gate). Two initial test failures were a TEST bug (used a
  linear gradient, which NCC treats as translation-invariant -> ambiguous position); fixed by using a
  distinct 2D feature.
  (2) BarPathFrameTracker.trackTemplate: extracts a grayscale patch (TEMPLATE_PATCH=24 @
  TEMPLATE_DOWNSCALE=0.5) around the tapped point at the mark frame, then per frame NCC-searches a
  window (TEMPLATE_SEARCH=32) around the previous position; a match below TEMPLATE_NCC_THRESHOLD=0.4
  is REJECTED and the point HOLDS its previous position - this is the "can't teleport all over the
  place" fix. Reuses the same frame-extraction, startMs, MAX_SAMPLES cap, and onSample streaming as
  trackMarker; emits BarPathSamples in video-px, so overlay/ConcentricDetector/AnalyzeBarPathUseCase
  are all unchanged. New toGray (bulk getPixels, BT.601) + extractPatch helpers. Colour tracking
  (trackMarker/MarkerColorProfile) left dormant, not called.
  (3) BarPathCaptureViewModel.onMarkTap now calls trackTemplate with the tap's video coords (no colour
  sample). (4) Tap offset fix: PlayerView resizeMode set explicitly to RESIZE_MODE_FIT so the video's
  on-screen letterbox matches computeFittedVideoRect/screenToVideoPx - the tap maps to the right
  pixel and the dot lands where tapped (the template is centred exactly on the tapped point, so the
  first tracked point IS the tap point). (5) Trace smoothing: new pure smoothedPathPoints (moving
  average, window 5) draws a clean trail/dot instead of raw jittery points; display only, the analysis
  still smooths raw samples via SG. 2 smoothing unit tests.
  KNOWN GAP: template tracking can still lose lock on a featureless patch, heavy motion blur, or big
  appearance change (the hold-on-low-confidence gate mitigates jumps but a lost lock just holds) - so
  tapping a DISTINCTIVE point (plate edge/marking, collar) matters, surfaced in the retry message. All
  constants are first-pass, tunable after a real-footage look. Not re-verified on device this session -
  but the live player makes tracking quality immediately visible, which is the whole point.
  versionCode 75, versionName 0.54.0.
- [x] VBT template-tracking follow-through fix (v0.54.1): first real-footage test of v0.54.0
  (screenshots) showed the dot correctly ON the plate while standing but STUCK near the top - it did
  not follow the plate down through the squat, and there was no vertical trail. Diagnosis: the
  tracker lost lock during the movement and held. Most likely motion blur - the sharp template stops
  matching a blurred moving plate, NCC drops below the 0.4 accept gate, so it holds; by the time the
  plate is sharp again at the bottom it's far outside the (symmetric, small) search window and can't
  re-acquire. Three targeted fixes: (1) accept threshold lowered 0.4 -> 0.25 so blurred frames are
  FOLLOWED (accepted) rather than held - the bounded search window keeps a weak match from running
  off to background, so "follow through blur" is safe. (2) Asymmetric search window - a barbell moves
  mostly vertically, so TEMPLATE_SEARCH split into X=28 / Y=60 (@downscale; ~56 / ~120px full-res):
  far more vertical travel allowed per frame, cheaply, which also re-acquires after a blurred stretch.
  bestMatch(...) now takes searchRadiusX/searchRadiusY. (3) Template update on strong matches
  (TEMPLATE_UPDATE_THRESHOLD=0.6) - refresh the patch from the current frame when NCC is high, so it
  follows gradual lighting/angle change through the rep without drifting on the weak blur-driven
  matches. All existing TemplateMatcher tests updated to the two-radius signature and still green.
  KNOWN GAP: unverified on device this session; the low accept threshold + template update trade some
  drift risk for follow-through - if it now drifts onto background, tighten the threshold or gate the
  template update harder. versionCode 76, versionName 0.54.1.
- [x] VBT: colored-marker tracking as the foundation (v0.55.0), per SPEC.md /spec round: after the
  hand-rolled markerless CV (colour blobs, then NCC template matching) kept failing on a bare bar,
  the user asked what the most common/reliable approach actually is. Honest answer: a bright colour
  marker + colour tracking is the standard, most-reliable VIDEO-ONLY method (hardware IMU/encoder is
  the gold standard but not app-only; markerless needs a heavy real library like OpenCV CSRT and is
  still imperfect). And we already BUILT colour tracking - the failures were because the user tapped
  the bare bar with no marker. User committed to using a bright marker, so this validates the cheap
  reliable path before anything heavier. Small, high-confidence change:
  (1) BarPathCaptureViewModel.onMarkTap swapped back from trackTemplate to COLOUR: samples the marker
  colour at the tapped frame/point (existing sampleMarkerColor/MarkerColorProfile) and runs
  trackMarker - which already had startMs + onSample streaming (v0.53.0) - so the whole live-player
  UX (play now, dot follows, RE-MARK, GET VELOCITY NUMBERS, smoothed trace, tap-offset fix) is
  unchanged; only the tracker swapped. trackTemplate/TemplateMatcher left dormant, not removed.
  (2) trackMarker gained optional initialVideoX/initialVideoY - seeds the first frame's blob choice
  with the TAP position so it locks onto the marker the user tapped (nearest blob) rather than the
  largest same-colour blob (robust to a reflection / second marker). Reuses the existing
  nearest-neighbor chooseTrackedBlob (already tested: "nearest blob wins even if smaller").
  (3) Guidance updated to the marker method: player prompt "tap the bright marker on the bar", retry
  message points at marker brightness/contrast. The v0.54 tap-offset fix + trace smoothing stay.
  KNOWN GAP: unverified on device this session, but this is the method that SHOULD work with a real
  bright marker (the whole reason to choose it). If a real marker tracks cleanly, the tracking
  problem is solved with no OpenCV. If the user later insists on markerless, OpenCV becomes its own
  dependency-heavy sprint. versionCode 77, versionName 0.55.0.
- [x] Sprint — Stickman animation, Slice 1: real ascent + rep-timeline scrub + rotate feel
  (v0.56.0), per SPEC.md /spec round. User asked to improve the biomechanics stickman; clarifying
  questions scoped it to motion (not visuals — stays a line-figure), more lifts, and controls, with
  "better scrub only" and "real ascent" (hips lead, torso lags). Four slices planned; this is
  Slice 1 (squat), the self-contained highest-value piece. Deadlift/OHP/bench are Slices 2–4.
  **Root cause of "no real ascent," found by reading the kinematics before touching it**: a squat
  pose was a pure function of `kneeAngleDeg` — thigh derived from the knee, torso *solved* from the
  bar-over-mid-foot balance equation, `hipAngleDeg`/`torsoAngleDeg` unused by the geometry. So at a
  given knee angle, descending and ascending were *geometrically identical* — the ascent literally
  could not differ from the descent reversed. Fixing it needed a new degree of freedom, not tuning.
  (1) **`torsoLeanBiasDeg`** (new optional `PoseAngles` field, defaulted 0 so all existing keyframe
  JSON still decodes): an authored torso-lean bias applied in `StickmanKinematics.buildNodes` as a
  *rotation about the hip* on top of the solved lean — a rotation never changes segment length, so
  every prior sprint's rigidity guarantee holds (unit-tested: thigh/torso/head lengths identical
  with bias 0 vs +15). Positive = torso pitches further forward than balance (bar drifts forward of
  mid-foot — what a real grind looks like). The sum is `coerceIn(0f, 90f)`; at bias 0 that's exactly
  the pre-existing clamped solved lean, so squat's motion is byte-identical (locked by a
  `zero bias leaves the pose identical` test + the untouched bar-over-mid-foot test). This one knob
  is the grind mechanism for every future lift too. `StickmanInterpolator` lerps the new field.
  (2) **Full-rep scrub**: `keyframes_squat.json` extended from 4 keyframes (descent only) to 7 (full
  rep: STANDING→DESCENT_MID→PARALLEL→BOTTOM→ASCENT_STICK→ASCENT_MID→STANDING). The ascent keyframes
  carry a positive `torsoLeanBiasDeg` (long-femur worst at +16, short-femur mildest at +9, decaying
  to 0 by lockout) so on the way up the torso stays pitched forward through the sticking point while
  the knee opens — the hips-lead grind. Bottom sits at slider 0.5. New `BiomechanicsPhase` values
  `ASCENT_STICK`/`ASCENT_MID`. Angle/bias values are a hand-authored first pass, flagged tunable
  after a device look.
  (3) **Scrub UX**: the old two-label STANDING/BOTTOM row (meaningless once the slider is a whole
  rep) replaced with a `PhaseTickBar` — a single Canvas drawing tick marks + centered labels
  (STAND · PARALLEL · BOTTOM · GRIND · STAND) at each milestone's fraction, edge labels nudged
  inward by half their measured width so they don't clip. Tick data (`UiState.PhaseTick`) computed
  in the ViewModel from the keyframe list's phases, so it stays correct automatically when the new
  lifts add their own phases.
  (4) **Rotate feel**: `StickmanCanvas`'s turntable yaw moved from a plain float to an `Animatable` —
  on drag release it animates a snap to the nearest of front 0° / three-quarter ±45° / side ±80°
  (`StickmanKinematics.nearestYawDetent`, a pure unit-tested helper), and double-tap animates back
  to the front. Drag sensitivity/clamp unchanged (still named constants).
  Tests: 3 new in `StickmanKinematicsTest` (bias pitches torso ~15° forward with all segments rigid;
  zero-bias identity; `nearestYawDetent` picks the closest detent) + 1 in `StickmanInterpolatorTest`
  (bias lerps and lands exactly on keyframe values). Full Stickman suite + `assembleGithubDebug`
  green, no `" lb"`.
  KNOWN GAP (standing for this feature since it was first built): not visually validated on a device
  this session — the grind bias magnitudes and the tick layout are a first pass, tuned after the
  user's real look. Slices 2–4 (deadlift hanging-arm/bar, OHP press-up, bench supine) not started;
  bench's supine orientation to be confirmed on a device before finishing, per SPEC.md §10.
  versionCode 78, versionName 0.56.0.
- [x] Sprint — Stickman animation, Slice 2: deadlift (v0.57.0), per SPEC.md §4/§6. Adds the
  deadlift as the second of four lifts, reusing Slice 1's `torsoLeanBiasDeg` grind mechanism.
  (1) **Per-lift kinematics branch**: `StickmanKinematics.buildNodes` gained a
  `lift: LiftType = LiftType.SQUAT` param (defaulted, so every existing squat call and test is
  untouched). The leg chain (ankle→knee→hip, knee-driven) is shared. What branches: **torso mode**
  — squat still SOLVES lean from the bar-over-mid-foot balance equation; deadlift USES the authored
  `torsoAngleDeg` directly (torso pitch is the defining feature of a hinge — solving it would erase
  the archetype differences the feature exists to show). **Arm/bar mode** — squat keeps the bar
  racked on the upper back (wrists grip it either side); deadlift hangs the arms straight down from
  the shoulders by a fixed `armRatio` length, with the bar spanning the wrists, so the bar tracks
  under the shoulders (the correct DL bar path) and its height falls out of shoulder height + arm
  reach — no bar-height field needed. The femur↔torso comfort nudge is now squat-only (deadlift's
  thigh is pure knee-driven, since its torso is authored not solved). `StickmanInterpolator
  .interpolate` threads `lift` through; the ViewModel passes it.
  (2) **`armRatio`** added to `LimbRatios` (defaulted 0.34, so pre-existing squat JSON and saved
  custom-ratio blobs still decode). Unused by the squat; the deadlift (and later presses) use it.
  (3) **`keyframes_deadlift.json`** — 4 archetypes, full-rep timeline (SETUP → FIRST_PULL →
  KNEE_PASS → LOCKOUT → KNEE_PASS → FIRST_PULL → SETUP, so the slider runs floor→lockout→floor with
  the bottom/floor at 0 and 1). The concentric sticking point (FIRST_PULL) carries a positive
  `torsoLeanBiasDeg` (hips-lead grind: hips rise while the torso stays pitched) — worst for
  LONG_FEMUR (+14), mildest for SHORT_FEMUR (+8). Authored torso angles differ per archetype
  (LONG_FEMUR sets up ~66° pitched, SHORT_FEMUR ~48° more upright) — the leverage difference the
  visualizer is meant to teach, which the kinematics never enforced for deadlift before because
  deadlift had no content at all.
  (4) **UI**: Lift Selector enables DEADLIFT (was a disabled "SOON"); OHP + bench added as the new
  disabled "SOON" rows. Phase-tick labels extended (SETUP→FLOOR, KNEE_PASS→KNEES, LOCKOUT→LOCK).
  The CUSTOM-archetype copy in `GetArchetypeAnimationUseCase` was squat-specific ("descent",
  "squat", "mid-foot") — neutralized to lift-agnostic wording now that CUSTOM serves deadlift too.
  (5) **Tests**: 5 new in `StickmanKinematicsTest` (arms hang vertical from the shoulders at a
  fixed arm length; bar spans the wrists and hangs below the shoulders; torso reads the authored
  hinge angle directly, not the solved squat lean; bar rises from setup to lockout; all segments —
  legs/torso/arms — stay rigid across the deadlift range). Full Stickman suite + `assembleGithubDebug`
  green, no `" lb"`.
  KNOWN GAP: not visually validated on a device this session. In particular the deadlift setup bar
  height (a loaded bar sits at plate-radius/mid-shin height, not on the floor — the current chain
  puts it around knee height, a touch high) and the archetype torso/knee angles are a first-pass,
  tunable after a real look. Slices 3 (OHP press-up) and 4 (bench supine) not started.
  versionCode 79, versionName 0.57.0.
- [x] Sprint — Stickman animation, Slice 3: overhead press (v0.58.0), per SPEC.md §4/§6. Third of
  four lifts.
  (1) **`pressFraction`** added to `PoseAngles` (defaulted 0, so squat/deadlift JSON still decodes),
  lerped by `StickmanInterpolator`. New `LiftType.OVERHEAD_PRESS`; new `BiomechanicsPhase`
  PRESS_RACK/PRESS_MID/PRESS_STICK/PRESS_LOCKOUT.
  (2) **Kinematics**: the torso branch was flipped from "DEADLIFT authored, else solve" to
  "SQUAT solves, else authored" — cleaner and correct, since only the squat's bar is over the foot
  (deadlift and press both author their near-vertical/hinge lean; solving would be meaningless).
  New **press-up arm/bar mode**: the arm is a single rigid segment rotating from `OHP_RACK_ARM_LEAN`
  (78° from vertical — bar forward at shoulder height, the front rack) at `pressFraction`=0 to 0°
  (straight overhead) at `pressFraction`=1; the bar spans the wrists. A straight-line stick arm
  can't fold, so the rack is modelled as the arm pointing forward-up rather than a bent elbow —
  reads as a press, stays rigid (unit-tested: arm length constant across the whole press). Legs are
  straight and static (knee 180 every keyframe).
  (3) **`keyframes_ohp.json`** — 4 archetypes, full-rep timeline (RACK → STICK(forehead) → LOCKOUT →
  STICK → RACK), `pressFraction` driving the bar up and back down. Content is honest that the press
  is the lift where the femur archetype matters *least* — torso and arm length drive the bar path,
  not the leverages that shape a squat/deadlift setup (a valid observation, not a gap). Repository
  loads the new asset defensively like the others.
  (4) **UI**: Lift Selector enables OVERHEAD PRESS (bench remains the only "SOON"); `displayName`
  + phase-tick labels (RACK/STICK/LOCK) extended.
  (5) **Tests**: 3 new in `StickmanKinematicsTest` (bar forward at the rack, stacked over the
  shoulders at lockout; bar rises overhead as pressFraction→1; arms rigid + legs straight). One
  test-only bug caught and fixed while writing them — compared the lockout bar.x against the *rack*
  pose's neck.x, but a slightly different torso angle shifts the neck between poses, so each is now
  compared against its own pose's neck. Full Stickman suite + `assembleGithubDebug` green, no `" lb"`.
  KNOWN GAP: not visually validated on a device this session. At full lockout the bar sits very near
  the top of the canvas (a tall figure pressing overhead adds an arm length above the head) — within
  bounds, but framing/headroom is a first-pass tunable. Slice 4 (bench, supine orientation — the
  heaviest, to be confirmed on a device before finishing per SPEC.md §10) not started.
  versionCode 80, versionName 0.58.0.
- [x] Sprint — Stickman animation, Slice 4: bench press, supine (v0.59.0) — the last of four lifts
  and the "ask-first" slice per SPEC.md §10 (biggest change: the body flips horizontal). Shipped as
  a first render for the user to confirm the look before any tuning.
  (1) **Bench is a whole separate layout**, not a branch inside the shared standing chain — it
  doesn't use the ankle→knee→hip→torso stack at all. `buildNodes` early-returns to a new private
  `buildBenchNodes(ratios, angles)`: the torso lies flat along a bench line (`BENCH_Y`), head to the
  left, hips to the right; the legs drop to the floor with the shins vertical and feet planted
  (the thigh's horizontal reach is solved from its fixed length so the foot lands on `FLOOR_Y` for
  every archetype while the leg links stay rigid); the bar travels straight up over the chest as
  `pressFraction` goes 0→1, and the elbows flare toward the feet at the bottom (a single
  straight-line arm can't show a bending elbow, so the flare stands in for it). Torso/head/leg
  segments are exactly rigid; the arm intentionally is not (the elbow bends), so it isn't asserted
  rigid. Verified the exact geometry by rendering it to SVG offline (scratchpad, not shipped) and
  sending the user the chest+lockout poses before finalizing — the confirm-the-look step, since no
  emulator is available this session.
  (2) **`keyframes_bench.json`** — 4 archetypes, 5-keyframe timeline (TOP → MID → CHEST → MID → TOP,
  chest at slider 0.5), `pressFraction` the only driver (hip/knee/torso angles are unused by the
  supine layout, set to 0). Content is honest that arm length — not the femur — sets the bench ROM.
  (3) **UI**: Lift Selector enables BENCH PRESS (no more "SOON" rows — all four lifts live);
  `displayName` + phase-tick labels (LOCK/CHEST) extended; repository loads the asset defensively.
  (4) **Tests**: 3 new in `StickmanKinematicsTest` (torso lies flat + feet on the floor + all node
  ids present; bar over the chest travelling up from chest to lockout; torso/leg segments rigid).
  Full Stickman suite + `assembleGithubDebug` green, no `" lb"`.
  This completes the 4-slice stickman-animation spec (squat ascent + scrub/rotate, deadlift, OHP,
  bench). KNOWN GAP: none of the four is visually validated on a real device this session — the SVG
  preview confirms the bench geometry is correct, but on-screen feel (framing, the elbow-flare
  amount, bench-line height) is a first pass, tunable after the user's real look. The OHP
  high-lockout framing and deadlift setup-bar-height flags from the prior slices also still stand.
  versionCode 81, versionName 0.59.0.
- [x] VBT tracking fix — small-marker robustness (v0.59.1): user's first colored-marker footage
  (screenshot) showed the tracked dot sitting off the marker, on the floor/rack. Root cause: the
  marker was a small yellow-green sticker on a plate hub, and `BarPathFrameTracker.trackMarker`
  downscaled every frame to 25% (`downscaleFactor = 0.25`) before the color scan — a ~30px marker
  collapses to ~7px, which falls below `MIN_MARKER_PIXELS` or gets dropped by the nearest-neighbor
  downscale, so a larger background blob wins. Fix: raised the default to 0.5 (half-res) — 4× the
  marker pixels survive; frame count is still capped by `MAX_SAMPLES` so scan time stays bounded.
  Also rewrote the "couldn't track" message to give real guidance (bigger marker — fist-sized patch
  or a tape band on the sleeve — in pink/magenta/orange, avoid green/yellow which competes with the
  gym windows, chrome, and the app's own green overlay). Told the user the marker change (size +
  colour) matters more than the code lever. Tests + `assembleGithubDebug` green. NOT re-tested on
  real footage this session — awaiting the user's retry with a bigger, higher-contrast marker.
  versionCode 82, versionName 0.59.1.
- [x] VBT adaptive color tolerance for pale markers (v0.59.2): user tried a pale pink sticky-note
  marker — "kinda worked on a controlled video, but most of the time after recording when i tap
  the colour it doesn't mark it." Root cause: a pastel marker has LOW saturation, so its HSV hue is
  noisy and it drops below a fixed saturation floor in bright spots — most frames fail
  `MarkerColorProfile.matches` and the tracked dot never lands. `MarkerColorProfile.sample()` now
  adapts to paleness: as sampled saturation falls, the hue window widens (18°→~50°) and the
  saturation floor drops; a vivid marker keeps tight, precise bands. Safe against warm skin/wood
  (~25° hue, ~55-70° from a pink marker). Told the user a saturated marker (neon hot-pink/orange)
  beats any code tweak. versionCode 83, versionName 0.59.2.
- [x] Sprint — VBT marker calibration ("train the marker before recording"), v0.60.0, per SPEC.md
  /spec round: the marker colour was only ever sampled AFTER recording, off a possibly-blurred
  playback frame under whatever lighting the lift happened in — the root of the "tap doesn't mark
  it" failures. Added a pre-record LIVE calibration step so the app learns the marker's colour under
  the user's real lighting, with visible confirmation. Four locked decisions (clarifying questions):
  per-recording calibration (matches current lighting, not persisted), live preview + tap with a
  detection overlay, multi-sample colour RANGE, and a background-clash warning. NOT machine
  learning — live colour enrollment.
  (1) Pure cores (unit-tested, Android-free): `MarkerColorRangeBuilder` (list of HSV samples → one
  `MarkerColorProfile` via circular-mean hue + spread-based tolerances/floors — the samples→profile
  math extracted out of `ColorPatchSampler`, which now delegates to it; `collectPatchSamples`
  exposed so calibration can ACCUMULATE samples across frames). `BackgroundClashDetector` (blob list
  + marker centroid → CLEAN/CLASH: a clash is a blob both large AND far from the marker, so the
  marker's own halo isn't flagged). 10 new tests (`MarkerColorRangeBuilderTest`,
  `BackgroundClashDetectorTest`).
  (2) `Blob` (in `BarPathFrameTracker`) gained a bounding box (minX/minY/maxX/maxY, defaulted so
  existing positional test fixtures compile) — feeds the region overlay + clash check.
  (3) `MarkerCalibrationAnalyzer` (new CameraX `ImageAnalysis.Analyzer`): per frame detects the
  calibrated colour (reusing the exact offline `findBlobs`/`chooseTrackedBlob`), reports the marker
  region + any clash regions as normalized bboxes, runs the multi-sample accumulation for ~20 frames
  after a tap, and reports a stable-lock signal (8 consecutive detections). The YUV→ARGB downsample
  was extracted from `BarPathLiveAnalyzer` into shared `ImageProxyPixels.kt` (one implementation,
  both analyzers use it).
  (4) `BarPathVideoRecorder.bindCalibration` — a TWO-stream bind (Preview + ImageAnalysis only, no
  VideoCapture), deliberately NOT the fragile 3-stream combo v0.51.0 removed; the recording camera
  (Preview + Video) rebinds on the same `PreviewView` at transition, releasing the analysis thread.
  `requestCalibrationSample`/`resetCalibration` added.
  (5) UI: calibration is folded into `RecordingStep`'s camera view (not a separate CaptureStep, so
  the gallery-import path is untouched and keeps its tap-to-sample-colour fallback). Live preview +
  `CalibrationOverlay` (marker region glows green, background clashes glow red, white tap flash) +
  `CalibrationControls` (status, advisory clash warning, RE-TAP, START RECORDING gated on lock).
  Tapping uses `PreviewView.meteringPointFactory` (same mechanism as the offline tap-to-sample).
  (6) `BarPathCaptureViewModel`: the calibrated profile is stored in a field that survives the
  record→player transition (not the ephemeral per-video `colorProfile` which `loadVideo` resets);
  `onMarkTap` uses it — the post-record tap becomes POSITION/TIME SEED ONLY, no colour sampling off
  a blurred frame. Gallery import (no calibration) still samples on tap.
  KNOWN GAP: unverified on a real device this session (no emulator). The Preview-vs-ImageAnalysis
  crop-region alignment (tap mapping + overlay placement) is the standing CameraX caveat — but the
  live green mask is itself the on-device self-check: if it isolates the marker cleanly, calibration
  worked. Pure cores are fully unit-tested. versionCode 84, versionName 0.60.0.
- [x] Sprint — VBT marker colour advisor ("tell me which marker to use"), v0.61.0, per SPEC.md
  /spec round: first real-device test of the v0.60.0 calibration step WORKED (locked on, overlay
  mapped correctly) but exposed that the user's marker CHOICE kept clashing — a yellow-green note
  matched the green drawer behind it (the lock box swallowed both), a translucent pale-pink paper
  matched the background. The fix is to stop the user guessing: the calibrate screen already has
  live frames, so the app reads the scene and RECOMMENDS the marker colour most absent from the
  room, and GRADES the marker they hold up. Four locked decisions (clarifying questions): automatic
  + live on the calibrate screen (no separate scan/upload), recommend AND grade, from a fixed
  nameable palette. NOT machine learning — a saturated-hue histogram.
  (1) Pure core (unit-tested, Android-free): `MarkerColourAdvisor` — `buildHueHistogram` counts only
  sufficiently saturated+bright pixels into 24 hue bins (so grey walls / black plates / beige floor
  don't drown the signal), `recommend(histogram)` ranks a fixed palette (Blue/Purple/Magenta/Cyan/
  Orange/Red/Yellow/Green) by how ABSENT each hue neighbourhood is (least-crowded first, ties broken
  by a preferred order so a blank scene recommends blue/purple), returning `recommended` + `avoid`
  lists; `grade(histogram, hueDeg)` → GOOD/OK/BAD by how crowded the marker's own hue band is.
  Reuses `MarkerColorMatcher.rgbToHsv` (the one shared hue convention) and
  `MarkerColorProfile.hueDistance` (circular). 6 new tests (`MarkerColourAdvisorTest`) incl. the
  green+orange→recommend-blue/avoid-green/orange case, hue-wrap for red near 0/360, and the empty-
  scene safe default.
  (2) `MarkerCalibrationAnalyzer`: builds an EMA-smoothed scene histogram every frame (anti-flicker;
  crowdedness is normalized so the smoothed magnitude is irrelevant), emits `MarkerAdvice` in
  `CalibrationFrameResult` even before any tap, and on a tap stores the marker's hue and emits a live
  `MarkerGrade` recomputed each frame against the current scene. Both fields defaulted so nothing
  else breaks.
  (3) UI (`BarPathCaptureScreen`): a `CalibrationAdviceBanner` above the preview — "BEST MARKER
  COLOUR HERE" + coloured swatches (drawn Canvas circles, `swatchColor(name)` — data swatches, not
  theme chrome) + names for the top 2, and an "avoid:" row for colours already in the scene. After a
  tap, `CalibrationControls` shows the grade line ("Marker: GOOD ✓ / OK / BAD — clashes, try
  <topPick>"). Advisory only — START RECORDING still gates solely on the stable lock.
  No new deps / permissions / Room change; the advisor runs on the frame the calibration analyzer
  already decodes.
  KNOWN GAP: unverified on a real device this session — the live banner + grade are themselves the
  on-device check. For the user's actual room this recommends blue/purple and flags green/pink/
  orange, matching the manual call made from their screenshots. versionCode 85, versionName 0.61.0.
- [x] Sprint — VBT tracking rebuilt on OpenCV TrackerVit, tap the plate (v0.62.0), per SPEC.md
  /spec round ("research video tracking, find the best feature, implement it — the one we have isn't
  working"). After ~15 sprints of hand-rolled pixel CV (HSV colour blobs → NCC template matching →
  back to colour + calibration + advisor) that never worked on real footage, web research
  (Metric, Qwik VBT, open-source barbellcv / VBT-Barbell-Tracker) confirmed the working phone-VBT
  apps are all built on **OpenCV** and have the user **tap the plate** — no colored marker. Three
  clarifying questions, all approved: add OpenCV, tap the plate (no marker), keep record-then-analyze.
  (1) **Dependency, verified against the docs before committing to it:** OpenCV's classical CSRT/KCF
  trackers are NOT in the official Maven Central AAR — they live in `opencv_contrib` (a painful NDK
  source build). But the official `org.opencv:opencv` main `video` module DOES ship modern **DNN**
  trackers (`TrackerVit`, `TrackerNano`, `TrackerMIL`, `TrackerGOTURN`, `TrackerDaSiamRPN`) —
  confirmed from the 4.x `org.opencv.video` javadoc. Chose **`TrackerVit`** (Vision-Transformer DNN
  single-object tracker): newer and more blur/appearance-robust than CSRT, in the clean Maven AAR
  (no source build), tiny model (`object_tracking_vittrack_2023sep.onnx` = 715 KB, **Apache-2.0**,
  from OpenCV's model zoo / HuggingFace mirror — bundled in `assets/vittrack/`). Added
  `org.opencv:opencv:4.11.0` via the version catalog; `ndk.abiFilters` = arm64-v8a + armeabi-v7a
  only (drops x86/x86_64) to contain the native-lib weight (~22 MB arm64 + ~16 MB armv7 packaged;
  release ABI-split delivers ~22 MB/device). Third-party AAR is fine under "Kotlin only, no Java" —
  that rule governs our source, not a library.
  (2) **The tracker plumbing:** `OpenCvInitializer` (object) — one-time guarded `OpenCVLoader
  .initLocal()` (self-contained native libs since 4.9.0, no OpenCV Manager) + copies the ONNX out
  of assets into filesDir once (TrackerVit_Params.set_net needs a path). `VitBarTracker` — a thin,
  stateful wrapper around `TrackerVit`: `create(modelPath)`, `init(frame, box)`, `update(frame) →
  TrackedBox?` (RGBA→BGR via `Utils.bitmapToMat`/`Imgproc.cvtColor`; returns null when
  `trackingScore < 0.3` so the caller HOLDS the last position instead of teleporting — the DNN's own
  confidence replacing the hand-rolled nearest-neighbour guard). Every native call guarded; OpenCV
  failing to init degrades to "couldn't track", never crashes.
  (3) **`BarPathFrameTracker.trackWithVit`** (new) — injects `@ApplicationContext Context`, reuses
  the exact frame-extraction infrastructure (`readTiming` + `driveRetrieverFrames` over the
  `[startMs, duration]` grid, capped at `MAX_SAMPLES=150`), but per frame: frame 1 inits the tracker
  with the tap's init box and emits its centre; each later frame runs `update` → box centre →
  `BarPathSample` in video px; a lost frame re-emits the last position. Streams via `onSample` so the
  live-player dot follows as tracking arrives — everything downstream (`ConcentricDetector`,
  `SavitzkyGolayFilter`, `AnalyzeBarPathUseCase`, the replay overlay, rep card) is **unchanged**.
  `BarPathCaptureViewModel.onMarkTap` seeds a `VitBarTrackerSupport.initBoxFromTap` box and calls
  `trackWithVit` — no colour sample, no calibration; `trackMarker`/`trackTemplate`/`trackMarkerPair`
  + the whole colour/marker/calibration/advisor stack left **dormant, not deleted** (reliability
  first; purge later, per spec §6). Player prompt now "tap a weight plate on the bar".
  (4) **Pure helpers + tests:** `VitBarTrackerSupport` (Android/OpenCV-free so it's unit-testable —
  `BarInitBox`, `initBoxFromTap` centred+clamped-inside-frame, `boxCenter`, and the optional
  `plateScalePpm` = boxWidth/0.45 m auto-scale, wired for a later device look but not yet replacing
  the two-tap scale). 8 unit tests (`VitBarTrackerSupportTest`) — all green; full existing suite +
  `assembleGithubDebug` green, zero `" lb"`, APK badged versionCode 86 before the release build.
  BONUS this unlocks: the live player watching the dot follow the plate is finally the
  tracking-verification tool the feature has needed since Sprint 26 — mark once, watch it track.
  KNOWN GAP: `TrackerVit`/`Utils`/CameraX are the untestable shell — only the pure geometry is
  unit-tested. Not run against real footage this session (no device) — but this is the method the
  working apps use, and the on-device dot-follows-plate check is the acceptance gate. First-pass
  constants (`initBox` = 0.18×shorter-side, `MIN_SCORE` = 0.3) tunable after a real look. Deferred:
  deleting the dormant colour/marker files; auto-plate-scale as default; a live on-preview overlay.
  versionCode 86, versionName 0.62.0.
- [x] Sprint — VBT polish: movable/resizable start box, track-then-watch, smoother trail (v0.63.0),
  per SPEC.md /spec round. First real-footage test of v0.62.0 WORKED (the dot follows the plate,
  peak 0.66 m/s / ROM 0.57 m on an OHP looked right) — user asked for three fixes, all approved:
  (1) **Movable + resizable start box.** A tap used to immediately start tracking from that exact
  point, so an inaccurate tap seeded TrackerVit off the plate. Now the player's PLAYER step is
  place-then-confirm: a tap on the paused frame drops an adjustable box (`PendingBox`, centre+side
  in VIDEO-pixel space); `detectTapGestures` repositions it, `detectTransformGestures` pans (drag →
  move) and zooms (pinch → resize, clamped), a `StartBoxOverlay` Canvas draws the neon rounded-rect
  + crosshair through the same `computeFittedVideoRect` letterbox mapping the tap already used, and a
  TRACK THIS PLATE button confirms. A tight, well-placed box is also the biggest accuracy lever for
  TrackerVit (it tracks the region it's init'd on). New pure `VitBarTrackerSupport.initBox(centerX,
  centerY, sidePx, frameW, frameH)` (explicit user side, clamped inside the frame, min-side floor) —
  4 new unit tests.
  (2) **Track fully first, then watch.** Tracking used to stream in the background while the video
  looped, so the path only filled in after 2–3 replays (the user's "after playing 2 more times it
  tracks back"). New `BarPathCaptureViewModel.onConfirmTrack(centerX, centerY, sidePx, atMs)` runs
  the whole `trackWithVit` pass once with `onProgress` → a new `BarPathCaptureUiState.isTracking` +
  the existing `trackingProgress`; the player pauses on a determinate `CircularProgressIndicator`
  ("Tracking… NN%") and, on completion, seeks to the mark time and plays the COMPLETE path — accurate
  on the first watch. `onMarkTap` (immediate-stream) removed from the flow; `onReMark` clears the box
  + tracking state.
  (3) **Smoother displayed trail.** The live overlay's `smoothedPathPoints` window went 5 → 9. The
  velocity-coloured REPLAY overlay (`BarPathReplayContent`) was drawing RAW `TrackedFrame.xPx/yPx`
  with no smoothing at all (the jagged white path in the screenshot) — added a pure
  `smoothedFramePoints(frames, window = 9)` (position-only moving average, index-aligned) and drew
  the ghost, the velocity-coloured progress line, and the cursor from it. Peak/sticking/start/end
  indices stay velocity-based; the velocity NUMBERS keep their real Savitzky-Golay smoothing in
  analysis — this is display-only. 2 new unit tests.
  No new deps / permissions / Room change / analysis-math change — all Compose + the existing OpenCV
  path. `initBoxFromTap` (v0.62.0) is now unused by the flow but kept (still unit-tested) since the
  box default side reuses the same 0.18×shorter-side value. Build + full suite green, zero `" lb"`,
  APK badged versionCode 87.
  KNOWN GAP: not device-verified this session — the box UI, the pan/pinch coexistence with tap, the
  progress → finished-path handoff, and the smoothing all need a real look. The place-then-TRACK box
  + progress bar + finished path ARE the on-device self-check. First-pass constants (default box
  0.18×shorter-side, pinch clamp 24px..shorterSide, smoothing window 9) tunable after a real look.
  versionCode 87, versionName 0.63.0.
- [x] Sprint — VBT: track the bar-end/sleeve hub + magnifier placement (v0.64.0), per SPEC.md /spec
  round. User asked whether to track the plate or the bar centre (reasoning a smaller target
  distorts less under camera tilt). Honest CV answer given: the bar is rigid so any fixed point
  gives the same velocity — the choice affects LOCK reliability, not the number; the literal bar
  centre is occluded on squat/OHP, so the real small-target is the bright chrome **sleeve hub** in
  the plate centre (round → its centre is tilt-invariant, high-contrast, rigidly on the bar). Since
  the movable box (v0.63.0) already tracks whatever the user places, this sprint is **guidance +
  small-target tuning, not an algorithm change** (flagged as such — tracking the hub does NOT change
  the physics/velocity math). Three approved decisions: recommend the hub, add a magnifier loupe,
  start the box hub-sized.
  (1) **Guidance/copy** (`BarPathTrackPlaybackContent` prompt, `BarPathCaptureViewModel` failure
  copy): "tap the bar end / sleeve hub (the bright centre)" / "frame a distinct target — the sleeve
  hub, a collar, or a plate". Plate stays a fallback (big = best lock + blur resistance).
  (2) **Hub-sized default box**: default side fraction `0.18 → 0.07` of the shorter side; pinch
  range unchanged (`24px..shorterSide`) so it still grows to a plate.
  (3) **Magnifier loupe** (`PlacementLoupe`): while placing, a circular 110dp 3× zoom of the paused
  frame under the box centre with a crosshair on the exact tracked point — lands a small hub
  precisely (fixes "when I tap I'm not accurate"). Needs the paused pixels: new
  `BarPathCaptureUiState.placementFrame` + `onPlaceFrame(atMs)` (extracts the frame off-thread via
  `extractFrameAt`, guarded); the player calls it on each box drop/reposition; cleared on RE-MARK.
  The crosshair is mapped to the box centre's position WITHIN the edge-clamped magnified window, so
  it stays accurate near a frame edge. New pure `loupeSource(centerX, centerY, bitmapW, bitmapH,
  loupePx, zoom): LoupeSrc?` (window centred, shifted-not-shrunk at edges, degenerate → null) — 3
  new unit tests.
  Scale unchanged: the two-tap plate SCALE step is independent of the tracked target (track the hub,
  still tap a plate's edges for the metre scale); `apparentDiameterPx` depth correction still works
  from the box width (small but ~constant). No new deps / permissions / Room / analysis-math change.
  Build + full suite green, zero `" lb"`, APK badged versionCode 88.
  KNOWN GAP: not device-verified — the loupe render, the hub-track reliability (small target = more
  blur/lost-lock risk on fast reps, why the plate stays offered), and the placement feel need a real
  look. Constants (default 0.07, loupe 110dp/3×) tunable after. versionCode 88, versionName 0.64.0.
- [x] Sprint — VBT anti-drift guard (v0.65.0): real-footage test showed TrackerVit sliding off the
  plate onto the lifter's leg/sock and "not tracking all the way to the top" — the plate gets
  blown-out/backlit by a big window at lockout and its appearance changes, so the appearance tracker
  drifts onto a similar-looking neighbour (occlusion/lighting drift). Target-choice guidance
  (v0.64.0 hub) alone didn't fix this clip, so added a real robustness guard in
  `BarPathFrameTracker.trackWithVit`.
  How it works: at the mark frame it snapshots a grayscale NCC template of the marked box region;
  each frame it runs `TrackerVit.update`, then checks the tracked box still LOOKS like that template
  (single-position NCC via the dormant `TemplateMatcher`, reused). New pure `trackGuardDecision(ncc,
  displacementPx, boxSide)` → REJECT (ncc < 0.30 → drifted onto the leg/window: hold the last good
  position and re-init TrackerVit at the last good box so it snaps back instead of running away) /
  ACCEPT_AND_ADAPT (ncc ≥ 0.55 AND a small move → refresh the template so it follows gradual
  lighting/rotation change, but a big jump can't adapt so a lucky distractor match can't seed a bad
  template) / ACCEPT (in between → keep position, template fixed). Consequence for the reported clip:
  when the plate becomes untrackable at the top, the dot now HOLDS near the last good spot (where it
  lost the plate) rather than jumping to the leg — the velocity window covers the trackable portion
  honestly instead of being corrupted by a leg-drift. No regression risk on the working OHP clip
  (smooth track → high NCC → always ACCEPT/ADAPT, guard never fires). Guard runs at half-res
  grayscale; NCC is a single-position check (searchRadius 0), cheap next to the frame seeks.
  4 new unit tests (`BarPathFrameTrackerTest` — reject/adapt/accept-no-adapt-on-jump/middling).
  Build + full suite green, zero `" lb"`, APK badged versionCode 89.
  KNOWN GAP: not device-verified — the NCC thresholds (0.30 accept / 0.55 adapt) are first-pass
  guesses that need a real look (too high → dot freezes early; too low → drift not caught). If it
  now holds too early, lower `acceptNcc`; if it still drifts, raise it. Tracking genuinely fast/
  backlit lockouts remains hard — holding-at-last-good is the honest degradation, not a full fix.
  versionCode 89, versionName 0.65.0.
- [x] Hotfix — anti-drift guard was FREEZING the dot (v0.65.1): v0.65.0's guard regressed to "not
  tracking at all" — the dot froze in place with no trail. Root cause: it rejected a frame on low
  NCC ALONE, and since the on-device NCC can't be verified here (may read low even on-target due to
  scale/blur), it rejected ~every frame and held at the (near-floor for a deadlift start) mark
  position. Fail-safe redesign: `trackGuardDecision` now REJECTS only a clear TELEPORT — low NCC AND
  a big jump (`displacementPx > boxSide × 1.2`). Smooth per-frame tracking never makes a big jump, so
  even a mis-scaled/always-low NCC degrades to "trust the tracker" instead of freezing; only a sudden
  leap to a leg/background is held. Plus a hard cap (`MAX_CONSECUTIVE_REJECTS = 3`): after 3
  consecutive rejects the guard gives up and trusts the tracker, so it can NEVER hold a whole clip
  (covers a genuinely fast move that looks like a jump). acceptNcc 0.30 → 0.15. Net: restores
  v0.64.0's tracking + adds only teleport-to-distractor protection, can't freeze. Tests updated
  (teleport rejected; low-NCC-small-move NOT rejected — the anti-freeze case). Also fixed the stale
  "follow the plate" TRACKING header → "follow it". versionCode 90. NOTE: if the dot still freezes,
  suspect a mistap (tapping the floor/background, not the plate) — a static path over a whole rep
  means the tracked point never moved. versionCode 90, versionName 0.65.1.
- [x] Copy — plate-centric tracking guidance (v0.65.2): user confused that boxing the thin chrome
  bar-end "tracks it for a moment then tracks the middle of the plate." Explained it's not a bug —
  the chrome sleeve pokes through the plate centre, so hub and plate-centre are ~the same rigid
  point moving at the same velocity; TrackerVit just settles onto the stronger target (the whole
  plate), which is the BETTER thing to track and gives a correct reading. Reverted the v0.64.0
  hub-first guidance to plate-first to stop the confusion: player prompts now "tap a weight plate
  (not the thin bar)" / "Drag the box onto the plate, pinch to fit it" / marked header "the dot on
  the plate centre is correct (it moves with the bar)"; default box back to plate-sized (0.07 →
  0.16×shorter side); failure copy plate-first. No logic change — the magnifier loupe + anti-drift
  guard + fail-safe all unchanged. versionCode 91, versionName 0.65.2.
- [x] Sprint — colour-anchored anti-drift guard (v0.66.0): real deadlift footage showed the tracker
  following the pull but gradually CLIMBING off the plate onto the lifter's body (skin/shorts) by
  lockout — the plate and the rising torso both move up, so TrackerVit's box creeps onto the body. A
  slow drift (a pixel or two per frame), so the v0.65.1 teleport guard doesn't catch it, and the
  v0.65.0 grayscale-NCC guard that could catch gradual drift proved unreliable on-device (froze).
  User chose "keep tuning markerless" (film setup fixed). Replaced the grayscale-NCC guard with a
  COLOUR-anchored one: at the mark frame, `regionDominantColor` samples the dominant SATURATED colour
  in the box (e.g. a plate's blue ring); each frame `regionColorFraction` checks TrackerVit's box
  still contains enough of that colour. When the box climbs onto skin/shorts (a different colour) the
  colour fraction collapses → HOLD the last good position + re-init the tracker there (so it
  re-acquires when the plate returns). This is reliable for the observed failure because a plate's
  blue is genuinely far from skin/black-shorts/grey-floor in colour, unlike grayscale similarity.
  Fail-safes: a grey/white/chrome mark yields no saturated anchor → guard DISABLED, tracker simply
  trusted (no regression on a target it can't anchor); a hard cap (`MAX_CONSECUTIVE_REJECTS = 12`)
  means it can never freeze the clip; the teleport reject (`MAX_JUMP_FRACTION = 1.5` box widths)
  stays for sudden jumps. `MIN_PLATE_FRACTION = 0.12`. Reuses `MarkerColorProfile.sample/.matches` +
  `MarkerColorMatcher.rgbToHsv` (the dormant colour code, repurposed — no physical marker, it anchors
  to the plate's OWN colour). Removed the grayscale `trackGuardDecision`/`TrackGuard` + NCC template
  machinery from `trackWithVit` (the NCC `TemplateMatcher`/`toGray`/`extractPatch` stay for the
  dormant `trackTemplate`). 3 new pure unit tests (dominant-colour, grey→no-anchor, on/off-colour
  fraction). Build + suite green, zero `" lb"`, APK badged versionCode 92.
  KNOWN GAP: needs a real look — the anchor only engages when the box includes a SATURATED part of
  the plate (the coloured rim), so the box must cover the plate's colour, not just the grey/chrome
  middle. Thresholds (0.12 fraction, 12-frame cap, 0.30 saturation) are first-pass. If it now holds/
  freezes → the anchor is mis-firing (raise saturation floor or lower the cap); if it still climbs
  onto the body → lower MIN_PLATE_FRACTION or the anchor didn't catch the plate colour. Honest
  ceiling unchanged: markerless plate tracking in a tight, cluttered, backlit side-on shot is hard;
  this targets the specific colour-drift failure, not every failure mode. versionCode 92, versionName 0.66.0.
- [x] Sprint — tap-to-segment plate + drift-free re-detection tracking (v0.67.0), per SPEC.md /spec
  round ("make the selection like a magnetic lasso so I can select the whole plate"). Corrected the
  idea honestly (a lasso is fiddly on a phone AND TrackerVit only takes a rectangle, so an outline
  gives no benefit; selecting the bar too makes it worse) into the version that helps, chosen via
  clarifying questions: ONE-TAP magic-wand selection, a RE-DETECT-EACH-FRAME engine (drift-free),
  plate only. This is a paradigm change: TrackerVit *follows a region and accumulates drift* (climbs
  onto the body on a deadlift); the new engine *re-detects the real plate every frame independently*,
  so drift can't accumulate and it can't climb onto a different-coloured body.
  (1) New pure `PlateSegmenter.segment(pixels, w, h, tapX, tapY, ...)` — BFS flood-fill from the tap
  over the connected same-colour region (fixed-seed tolerance so it can't leak across a soft edge),
  returns the plate's centroid/bbox/diameter + a region-sampled `MarkerColorProfile` (via the
  existing `MarkerColorRangeBuilder` — robust, averaged over the real plate, not one pixel/a guessed
  marker). Null under `minPixels`. 4 unit tests (floods + stops at boundary, too-small→null,
  out-of-bounds tap clamped, colour model matches plate/rejects skin).
  (2) New pure `choosePlateBlob(blobs, prevCentre, expectedDiameter)` — among blobs in a size band of
  the plate's diameter (rejects a tiny same-colour speck or a merged giant), the one nearest the
  previous position. Reuses the existing `findBlobs`. 3 unit tests.
  (3) `BarPathFrameTracker.trackPlateByRedetection(videoPath, tapX, tapY, ...)` — segments the plate
  on the mark frame → colour model + expected size; each frame builds the colour mask, `findBlobs`,
  `choosePlateBlob`; emits the re-found plate centre; holds last position on occlusion then
  re-detects. `segmentPlate(frame, x, y): PlateHit` gives the selection preview (centre+diameter).
  Reuses `startMs`/`MAX_SAMPLES`/`onProgress`/`onSample`/`scaledArgb`. `trackWithVit` (TrackerVit +
  colour-anchored guard) left dormant.
  (4) UX: the placing step is now TAP-TO-SEGMENT (not the drag/pinch box). Tap the plate →
  `onSegmentTap` floods it → a neon CIRCLE overlay (`PlateSelectionOverlay`) shows what got selected
  (re-tap to redo); the magnifier loupe stays for precise tapping; TRACK (`onConfirmTrack`, no args)
  runs the re-detection with the track-then-watch progress bar (reused). New
  `BarPathCaptureUiState.plateSelection`/`PlateSelectionUi`. The box code (`PendingBox`,
  `StartBoxOverlay`, transform gestures, `VitBarTrackerSupport.initBox`) retired from the flow
  (dormant/git history). `onConfirmTrack` signature changed (4 args → 0); `onPlaceFrame` folded into
  `onSegmentTap`; `isMarked` now = `trackedSamples>=2 && !isTracking`.
  Build + full suite green, zero `" lb"`, APK badged versionCode 93.
  KNOWN GAP: needs a real look — re-detection DEPENDS on a distinct plate colour (the user's blue
  bumper is ideal; a gym full of that colour would struggle — TrackerVit stays dormant as a
  fallback). Segmentation can leak if the tap lands on a low-contrast grey/chrome part (guidance: tap
  the coloured rim). Thresholds (flood tol 22°/0.34/0.34, minPixels 60, size band 0.4–2.5×) are
  first-pass. If the outline grabs too much/little → adjust the flood tolerance; if it jumps to a
  same-colour object → tighten the size band or nearest gate. versionCode 93, versionName 0.67.0.
- [x] Sprint — two-mark plate tracking (bottom + top) with bidirectional fill (v0.68.0), per SPEC.md
  /spec round. v0.67.0's re-detection fixed the body-climb (dot rides the plate now) but still
  MISSED a few frames near lockout (plate backlit/blurred → colour match drops), while the bottom
  (where the user marks) tracked perfectly. User's idea: mark the plate at the top too and figure
  out the whole path. Also confirmed to the user that the app already pre-analyses the whole clip
  (the TRACK progress bar), so misses are detection misses, not live lag. Chosen (clarifying qs):
  ALWAYS mark two (bottom + top), COMBINED colour model + BIDIRECTIONAL fill.
  (1) New `BarPathFrameTracker.trackPlateTwoMark(tapA, atA, tapB, atB, ...)`: segments the plate at
  BOTH marks (`segmentAtTime`), builds ONE combined `MarkerColorProfile` from both regions' HSV
  samples (`MarkerColorRangeBuilder.build(selA.samples + selB.samples)`) so it matches the plate in
  BOTH lighting conditions (the top is backlit — the single-mark model was the cause of the top
  misses); then re-detects the plate FORWARD from the earlier mark and BACKWARD from the later mark
  over the between-marks range (`detectPlateAlong`, refactored to drive an ordered timestamp list and
  return per-frame centre-or-null), and merges (`mergeDetections`: prefer forward, else backward) +
  fills remaining gaps (`fillGaps`: linear interpolation, ends clamped). The top mark's backward pass
  is confident exactly where the bottom's forward pass is weakest → the top misses are covered. Falls
  back to single-mark `trackPlateByRedetection` if one segmentation fails. `PlateSelection` gained a
  `samples` field to enable the combined model.
  (2) UX: the placing step now takes TWO taps — "tap the plate at the BOTTOM" → "now scrub to the TOP
  and tap the plate" (guided prompts); both selection circles drawn; a third tap redoes the top;
  RE-MARK (now also shown mid-placing once the bottom is marked) clears both; TRACK shows only once
  both are set → `onConfirmTrack` runs `trackPlateTwoMark` with the track-then-watch progress bar
  (progress spans both passes). ViewModel: `PlateMark` + `markA`/`markB` replace the single
  `plateSelection`; `markMs` = bottom mark's time (for the scale-step still). Player takes
  `plateSelectionA`/`plateSelectionB`.
  (3) 5 new pure unit tests (`mergeDetections` prefer/fallback/both-null; `fillGaps` interpolate/
  clamp-ends/all-null-empty). Build + full suite green, zero `" lb"`, APK badged versionCode 94.
  KNOWN GAP: needs a real look — the backward pass DOUBLES frame extraction over the between-marks
  range (bounded by `MAX_SAMPLES`, under the same progress bar; a real time cost). Still
  colour-dependent; two lighting samples widen the model, slightly raising same-colour-distractor
  risk (mitigated by `choosePlateBlob`'s size+nearest gates + two anchors). Interpolated gaps are
  straight lines (fine for a few frames, would smear a long occlusion). versionCode 94, versionName 0.68.0.
- [x] Sprint — multi-rep support (track a whole set, per-rep velocities) (v0.69.0), per SPEC.md /spec
  round. Tracking was solved (v0.68.0, clean path + sensible numbers) but limited to ONE rep per
  recording (the two marks bracketed one rep). User wanted a whole set. Chosen (clarifying qs): mark
  the FIRST rep (bottom+top) to lock the colour, then auto-track the WHOLE video + auto-split into
  reps; results = per-rep list + velocity-drop chart; reps gated by a minimum-ROM threshold (auto).
  (1) `BarPathFrameTracker.trackPlateWholeClip(...)`: same combined-colour-model + bidirectional idea
  as `trackPlateTwoMark`, but the range is the ENTIRE clip `[0, end]` — forward from the bottom mark
  to the end, backward from it to the start, seeded at the bottom mark, merged (`mergeDetections`) +
  gap-filled (`fillGaps`). Higher sample cap (`MAX_SAMPLES_MULTIREP = 300`) so several reps keep
  temporal resolution. `onConfirmTrack` now calls this; `trackPlateTwoMark` dormant.
  (2) New pure `domain/util/RepSegmenter.kt`: splits the vertical (yPx) path into per-rep concentric
  windows via a hysteresis "zigzag" turning-point detector (deadband = fraction of the clip's height
  range, so noise doesn't create turns) + a ROM gate (a rep must cover ≥ `minRomFraction` = 0.5 of
  the biggest rep's range → small bounces/re-grips don't count). Falls back to `ConcentricDetector`'s
  single window for a one-rep/flat/short clip. 6 unit tests (3 clean reps→3 windows, sub-threshold
  bounce ignored, single rep→1, rising-only→1, flat→≤1, too-few→fallback). The initial-`trend==0`
  zigzag bug (lost the first peak) was caught by the tests and fixed with explicit running max/min.
  (3) Per-rep analysis: `onConfirmScale` runs `RepSegmenter.segment(samples)` → `AnalyzeBarPathUseCase`
  per window → `List<RepResult>` (index + analysis + frames); `analysis`/`trackedFrames` set to the
  BEST rep (highest mean velocity) so the existing velocity-replay + share card still work. New
  `BarPathCaptureUiState.repResults`.
  (4) Results UI: `SetResultsSection` (per-rep list: Rep N · mean · peak · ROM) + `VelocityDropChart`
  (Canvas bars + connecting line of mean velocity per rep — the set's velocity curve) shown when
  ≥2 reps, above a "BEST REP" detail block; a single-rep clip looks exactly as before. `onSave`
  saves every rep as a freestanding metric (standalone) / the best rep to the set (set-linked) —
  no Room schema change.
  Build + full suite green, zero `" lb"`, APK badged versionCode 95.
  KNOWN GAP: needs a real look — whole-clip tracking is a longer extraction (more frames + backward
  pass, bounded by MAX_SAMPLES_MULTIREP, under the progress bar). Rep segmentation is heuristic (a
  paused/odd-tempo rep could merge/split; ROM gate + hysteresis handle common cases, thresholds
  first-pass). Chosen scope = auto, no manual rep edit → a mis-count needs a re-track ("delete a
  wrong rep" is the flagged follow-up). Per-rep velocity uses one plate scale for the whole set
  (fine if the camera doesn't move). versionCode 95, versionName 0.69.0.
- [x] VBT — analysis survives leaving the screen (v0.69.1): user reported the multi-rep analysis is
  slow (expected — whole clip + backward pass) AND gets INTERRUPTED if they leave the capture screen
  (navigating away clears the ViewModel → cancels `viewModelScope`, killing the tracking coroutine).
  Fix: new `@Singleton BarPathTrackingRunner` runs `trackPlateWholeClip` on an APPLICATION-scoped
  coroutine (`CoroutineScope(SupervisorJob()+Dispatchers.Default)`), not the ViewModel's scope, so
  leaving/backgrounding no longer cancels it. It exposes a `TrackState` (Idle/Working/Complete/Failed
  with the `TrackRequest` — videoPath, dims, both marks — for restore). `BarPathCaptureViewModel`
  `onConfirmTrack` delegates to `runner.start(...)`; an init-time collector mirrors the runner into
  uiState and, when the ViewModel is fresh (navigated back in), RESTORES the player from the request
  (`restoredFrom`) so an in-progress OR just-finished analysis is picked back up. Runner is cleared on
  the actions that mean new/done: `loadVideo` (new recording/import), `onGetVelocityNumbers`
  (proceeding past the track), `onReMark`, `onRetry` — so a fresh session isn't hijacked by a stale
  result. Removed the old `viewModelScope` `trackJob`. Build + full suite green, APK badged versionCode
  96. KNOWN GAP: does NOT survive the OS killing the whole app process (that would need a foreground
  service); the analysis time itself is unchanged (still whole-clip + backward pass) — this makes the
  wait interruptible-safe, not shorter. Minor edge: abandoning a finished track (without GET VELOCITY)
  then re-opening the feature fresh shows the old result until RE-MARK / a new recording. versionCode
  96, versionName 0.69.1.
- [x] Sprint — per-rep marking for reliable multi-rep (v0.70.0), per SPEC.md /spec round. The v0.69.0
  whole-clip AUTO multi-rep was fragile (real footage: drifted onto a rack plate on an OHP, stalled
  overhead; a deadlift showed only ~1 rep) — no top anchor for reps 2+, same-colour distractors (a
  rack plate, a red wrist wrap) over a long range, coarse sampling. The bounded two-mark SINGLE rep
  (v0.68.0) is reliable. Chosen (clarifying qs): mark EACH rep (bottom+top), track each with the
  proven path, stitch into a set; no physical marker.
  (1) `BarPathFrameTracker.trackPlateReps(videoPath, reps: List<RepMarks>, ...)`: runs the existing
  `trackPlateTwoMark` over each rep's bounded `[bottom, top]` (both ends anchored — the reliable
  path) and concatenates per-rep samples; progress spans all reps. `trackPlateWholeClip` (v0.69.0)
  left dormant.
  (2) UX: taps now ALTERNATE bottom→top and APPEND (`marks: List<PlateMark>` replaces `markA`/`markB`).
  Prompt guides "Tap rep N BOTTOM / TOP"; all selection circles drawn (bottoms green / tops amber);
  UNDO removes the last mark, RE-MARK clears all; TRACK shows once an even count ≥2 exists, labelled
  "TRACK n REPS". `onConfirmTrack` starts the app-scoped runner (v0.69.1) with the marks;
  `TrackRequest`/`TrackState` + `restoredFrom` carry the marks list (leave-and-return restore intact).
  (3) Per-rep analysis: `onConfirmScale` derives windows straight from the marks (pure
  `repWindowsFromMarks` — pairs → ordered (min,max) ms, tap-order-within-pair normalised, incomplete
  trailing mark ignored) — no `RepSegmenter` guessing (kept only as the restored-single-window
  fallback). Per-rep `RepResult` + the `VelocityDropChart`/`SetResultsSection` from v0.69.0 unchanged;
  best rep drives replay/share; onSave saves each rep.
  3 new `repWindowsFromMarks` unit tests. Build + full suite green, zero `" lb"`, APK badged
  versionCode 97.
  KNOWN GAP: 2 taps/rep (the deliberate reliability trade the user chose over the fragile auto path);
  time scales with rep count (each rep its own bounded track, but interruptible-safe via the runner);
  a sloppy bottom/top tap shifts that rep's window (user-controlled, more predictable than
  auto-segmentation). Not device-verified this session — per-rep circle pairs + clean per-rep paths
  are the gate. versionCode 97, versionName 0.70.0.
- [x] Sprint — incremental per-rep marking (mark a rep, auto-track, repeat) (v0.71.0), per SPEC.md
  /spec round. v0.70.0's mark-all-reps-upfront was reliable but clunky (markers pile up). User's fix:
  one rep at a time. Chosen (clarifying qs): after tapping a rep's bottom+top it AUTO-TRACKS that rep
  and clears the markers; only the current rep + a "Reps: N" counter show; REDO REP fixes just the last.
  (1) `BarPathTrackingRunner` rewritten to accumulate a set REP-BY-REP: `startRep(...)` tracks one rep
  via the reliable `trackPlateTwoMark` and APPENDS a `CompletedRep(bottomMark, topMark, samples)` to
  `SetTrackState.completedReps`; `redoLast()` drops the last; app-scoped (set survives leaving the
  screen). Replaced the whole-set `TrackRequest`/`start`.
  (2) ViewModel: `currentMarks` (0–2, the rep being placed) + `repCount` (mirrored) replace the
  whole-set `marks`. `onSegmentTap` appends to `currentMarks`; on the 2nd tap it calls
  `runner.startRep(...)` and clears `currentMarks` (auto-track). `onRedoLastRep`→`runner.redoLast()`;
  `onDone`→`onGetVelocityNumbers`. `onConfirmScale` reads the runner's `completedReps` for the
  combined samples + per-rep windows (`repWindowsFromCompleted`, replaces `repWindowsFromMarks`);
  `onGetVelocityNumbers` no longer clears the runner (analysis needs the reps); `onSave` clears after
  saving. The collector mirrors `SetTrackState` and restores a set-in-progress on re-entry.
  (3) Player: prompt cycles "Reps: N · Tap rep N+1 BOTTOM/TOP"; only the current rep's 0–2 circles; a
  progress overlay while a rep tracks; on completion it seeks+plays that rep so the dot follows (the
  user's "play then 2 more taps"); buttons UNDO / REDO REP / RESET / DONE (≥1 rep → GET VELOCITY). The
  old TRACK/whole-set-marker UI removed.
  (4) 3 `repWindowsFromCompleted` unit tests. Per-rep results/velocity-drop chart unchanged.
  `trackPlateReps`/`trackPlateWholeClip`/`RepSegmenter` dormant. Build + full suite green, zero
  `" lb"`, APK badged versionCode 98.
  KNOWN GAP: auto-track on the 2nd tap means a mis-tapped top tracks a wrong window (mitigated by REDO
  REP + UNDO). Not device-verified — the tap-tap-track-repeat loop + per-rep results are the gate.
  versionCode 98, versionName 0.71.0.
- [x] Crash fix — v0.71.0 crashed on opening the bar-path screen (v0.71.1 = crash-reporter
  diagnostic, v0.71.2 = the fix). Global `CrashReporter` (uncaught-exception handler → save trace →
  MainActivity shows it on next launch, since no USB logcat) captured it:
  `NullPointerException … MutableStateFlow.setValue on a null object reference` at
  `BarPathCaptureViewModel.applyTrackState` (`_liveSamples.value = …`), from the `init { }` collector
  running during `<init>`. Root cause: the `init { viewModelScope.launch { trackingRunner.state
  .collect { applyTrackState } } }` block was declared at the TOP of the class, but `_liveSamples`/
  `_uiState` are declared lower — Kotlin initialises properties/init-blocks top-to-bottom, and
  `StateFlow.collect` emits its current value SYNCHRONOUSLY on first collect, so `applyTrackState` ran
  while `_liveSamples` was still null. Only v0.71.0 tripped it: v0.69.1/0.70.0's `applyTrackState` did
  nothing on the first (Idle/empty) emission, but v0.71.0's UNCONDITIONALLY writes `_liveSamples.value`
  every emission. Fix: moved the collector `init { }` to the END of the class (all StateFlow fields
  initialised first). `CrashReporter` kept (genuinely useful given the standing no-logcat constraint).
  versionCode 100, versionName 0.71.2.
- [x] Sprint — markerless offline tracking: hub template matching + camera-motion compensation
  (v0.72.0). Replaces the HSV plate-colour tracker in the recorded/uploaded flow (live camera flow
  untouched). Preceded by a read-only audit the user asked for; plan approved with defaults for the
  open questions (track plate-centre/hub, keep 2 taps per rep, similarity+RANSAC with a masked band,
  MediaCodec + retriever fallback, keep colour as last-resort fallback, keep the two-tap scale).
  (1) **Seam**: new `util/barpath/BarPathVideoTracker` interface (`trackRep(videoPath, bottom: RepMark,
  top: RepMark, onProgress, onSample)`); `ColorPlateTracker` wraps the old `trackPlateTwoMark`;
  `BarPathTrackingRunner` depends on the interface; bound to `MarkerlessPlateTracker` in
  `RepositoryModule`.
  (2) **Decode**: `BarPathVideoDecoder.decodeGrayFrames` — seeks to the rep window, sequential
  MediaCodec decode, copies only the Y plane (no YUV→RGB), REAL presentation timestamps. Codec output
  is unrotated, so the tracker rotates it to display orientation and checks it matches the metadata
  dims; any codec failure/mismatch reruns the pass via `MediaMetadataRetriever` (grid timestamps).
  (3) **Pure core** `util/barpath/CameraMotion.kt`: `SimilarityTransform` (apply/compose/inverse),
  closed-form `fitSimilarity`, seeded `estimateSimilarityRansac` (2-point minimal sample, LS refit),
  `searchRadii` (window widens 1.5×/miss, capped 3×). 8 unit tests incl. RANSAC rejecting
  lifter-tracks and a pan being undone.
  (4) **`MarkerlessPlateTracker`** (OpenCV, half-res gray): anchor templates at BOTH taps (lit bottom
  + backlit top) + a running template refreshed only when score ≥0.8 AND an anchor agrees (no drift
  onto the body); per frame Shi-Tomasi corners outside a vertical band around the bar → LK flow →
  RANSAC similarity = camera motion, used to predict the search window and accumulated into a
  frame→first-frame map; TM_CCOEFF_NORMED ≥0.5 accepts, else the frame is a gap (coasts on the
  prediction); gaps interpolated (`fillGaps`), last frame anchored to the top tap. Featureless tap /
  <40% confident frames / OpenCV unavailable → colour fallback.
  (5) **Stabilised physics, raw overlay**: `BarPathSample` gained `stableXPx/stableYPx` (defaulted);
  `AnalyzeBarPathUseCase` uses them for height/velocity/deviation when present, while `xPx/yPx` stay
  raw so the ExoPlayer overlay still sits on the moving video. +1 analyzer test.
  (6) Tap no longer gated on colour flood-fill (a grey/chrome hub tap used to be rejected): the mark
  always registers; circle = hub template size (`HUB_PATCH_FRACTION` 0.08 of the shorter side).
  Prompt now "tap the plate hub".
  Build note: the gradle daemon OOM-crashed (system commit memory exhausted by another app); built
  with `--no-daemon -Dorg.gradle.jvmargs=-Xmx1280m -Pkotlin.compiler.execution.strategy=in-process`.
  KNOWN GAP: no device this session — the OpenCV/MediaCodec shell is unverified on real footage;
  thresholds (accept 0.5, update 0.8, patch 0.08, band max(3×patch, 12% width)) are first-pass. Gray
  frames from MediaCodec vs anchor templates from getFrameAtTime are both BT.601 luma but via
  different paths — NCC absorbs brightness offsets; check on device. Depth correction
  (`apparentDiameterPx`) is not emitted by this tracker.
  versionCode 101, versionName 0.72.0.
- [x] OpenCV 4.14.0 + `VideoFrameSource` (data layer), no version bump (not wired into any flow yet).
  (1) OpenCV 4.11.0 → 4.14.0 (latest 4.x on Maven Central; 5.1.0 exists but is a major bump and
  the tracker uses `TrackerVit`/`calcOpticalFlowPyrLK`). Init stays the idempotent, lazy
  `OpenCvInitializer.ensureInitialized()` (`initLocal()`) — OpenCV is process-global native state
  with no instance to inject, and loading 24 MB of .so at app start would tax non-VBT users, so no
  Hilt provider. abiFilters arm64-v8a + armeabi-v7a confirmed in the built APK. Size: native libs
  24.66 MB (arm64) + 16.05 MB (armv7) = 40.7 MB, stored uncompressed (+2.5 MB vs 4.11.0's
  38.2 MB); Java classes.jar 0.44 MB; debug APK 100.0 → 102.3 MB. Per device (AAB/ABI split)
  ≈ 24.7 MB. The AAR's x86/x86_64 libs (105 MB) are what abiFilters keeps out.
  (2) `data/video/VideoFrameSource.frames(path): Flow<AnalysisFrame>` — MediaExtractor +
  MediaCodec sequential decode, Y plane only, real presentation timestamps (non-increasing PTS
  dropped, never re-derived), rotation from `KEY_ROTATION` (retriever fallback), downscale so the
  long side ≤ 1280 (never upscales; resize before rotate), `AnalysisFrame.scale` maps points back
  (`x / scale`). Decode runs on Dispatchers.Default in a producer coroutine 2 frames ahead of the
  collector (NOT `flowOn` — its channel would let the source release a Mat before the collector
  read it); each frame's Mat is released when the collector's block returns, queued frames via
  `onUndeliveredElement`, codec/extractor/scratch Mats in `finally`. Contract: `gray` valid only
  inside `collect`, `clone()` to keep, no `buffer()` downstream.
  (3) Tests: `FrameGeometryTest` (7 JVM tests — 4K portrait/rotated → 720x1280, no upscale, scale
  maps back, rotation normalisation). `androidTest/.../VideoFrameSourceTest` decodes
  `androidTest/assets/vfr_portrait.mp4` (ffmpeg-generated: 24 frames, H.264 High w/ B-frames, coded
  1920x1080 + rotation 90, uneven 33/67 ms gaps, white coded-left stripe) and asserts count, strictly
  increasing PTS matching the container's offsets, 720x1280 output, and that the stripe lands on
  top (upright). Plus an early-cancel test. Added androidx.test runner/ext-junit +
  `testInstrumentationRunner`. KNOWN GAP: the instrumented test compiles but has NOT been run — no
  device this session, and it needs an ARM device (no x86_64 OpenCV libs → x86 emulators can't
  load OpenCV). Run: `.\gradlew connectedGithubDebugAndroidTest`.
  Build note: same commit-memory exhaustion as last session; built with `--no-daemon
  --max-workers=1 -Xmx1024m -XX:+UseSerialGC -Pkotlin.compiler.execution.strategy=in-process`.
- [x] `PlateHubTracker` replaces `MarkerlessPlateTracker` behind `BarPathVideoTracker` (no version
  bump, not released). Decisions asked first: REPLACE the v0.72.0 tracker (it stays in the code,
  unbound — its camera-shake stabilisation and colour fallback are gone from the live path), and an
  ADAPTER so the UI keeps two taps per rep.
  (1) Core `trackHub(frames: Flow<AnalysisFrame>, ReferenceTap, plateRadiusPx?)` →
  `HubTrackResult.Success(points: List<TrackPoint>, scale)` | `Failure(reason, atTimestampUs)`.
  Reference frame = last frame at/before the tap time (what the paused player shows). GaussianBlur
  5x5; fixed template (never updated) of half-size r = 0.65·plateRadiusPx (default plateRadiusPx =
  0.09·frame width until the plate-radius step exists); search window half-size r + margin around
  the previous point, margin = 0.9·plateRadiusPx scaled by the real frame interval / 33.3 ms;
  TM_CCOEFF_NORMED + minMaxLoc + per-axis parabola sub-pixel peak; score < 0.55 = LOST (held at
  the last good position, margin doubles per consecutive loss), 5 consecutive lost = Failure.
  Forward and backward passes both start at the reference; the backward pass runs as soon as the
  reference is known so the buffered earlier frames can be freed (passes are independent, same
  result as forward-then-backward). The tap's sub-pixel offset from the template centre is
  re-applied to every match.
  (2) Adapter `trackRep`: reference = BOTTOM tap; only the rep window (between the taps) is decoded
  (`VideoFrameSource.frames` gained `startUs`/`endUs`, seeking to the previous sync frame). LOST
  points are linearly interpolated (`fillGaps`) and flagged `BarPathSample.interpolated`;
  `AnalyzeBarPathUseCase` excludes flagged frames from peak velocity / peak power (they still shape
  the path, ROM and mean). Failure → empty list (runner shows "couldn't track"), reason logged.
  `BarPathVideoTracker.trackRep` is now `suspend`, so cancelling a rep stops the decoder.
  Tap circle resized to the new template (2·0.65·0.09 = 0.117 × video width).
  (3) Tests: `PlateHubTrackerTest` (11) runs REAL OpenCV on the JVM via `org.openpnp:opencv:4.9.0-0`
  (testImplementation; the Android AAR is excluded from `*UnitTestRuntimeClasspath` because its
  4.14 Java bindings' native-method overload numbering doesn't match the 4.9 desktop natives).
  Synthetic textured plate on a static noisy background, anti-aliased at sub-pixel positions,
  uneven 33/50 ms frames: forward accuracy < 0.35 px, backward pass from a mid-clip reference, tap
  between frames, downscaled frames + source-px tap, lost frames held + re-found only via the
  doubled window (verified: disabling the doubling fails that test), 5 lost = failure / 4 not,
  edge tap, interpolation+flag, parabola, margin scaling. +1 analyzer test (peak skips interpolated).
  KNOWN GAP: not run on real footage or a device. The spec's 0.55 threshold and the default plate
  radius are first-pass until the plate-radius step lands. NOTE: a hook (suspect the ruflo
  `cmd /c` hook-handler on Write/Edit/Bash) creates empty junk files named after code fragments
  containing `<`/`>` (e.g. `blurredRef.cols()`) in the cwd — the ~30 at the repo root are the same.
- [x] `CameraMotionCompensator` — hand-held shake removed from the hub point (no version bump).
  Runs inside `trackHub`'s frame loop (frames are decoded once): template match first, then ORB
  (2000) on a BACKGROUND mask (full-height band 3 plate diameters wide centred on the matched plate
  x is masked out — lifter + bar), matched straight to the reference frame's features (computed
  once) with BFMatcher Hamming + cross-check, best 500, `findHomography` RANSAC 3 px. ≥ 30 inliers
  → homography current→reference; else reuse the pass's last good one and flag LOW_STABILITY.
  Every `TrackPoint` gets `xRef/yRef` (point mapped into the reference frame; pure 3×3 apply, same
  maths as `Core.perspectiveTransform`). Adapter: raw → `BarPathSample.xPx/yPx` (overlay stays on
  the moving video), compensated → `stableXPx/stableYPx` (the analyzer already prefers these for
  velocity/ROM/deviation), `lowStability` flag. Results screen shows "The camera moved too much —
  use a fixed phone next time." when > 20% of the set's frames are LOW_STABILITY
  (`cameraStabilityWarning`, computed in `onConfirmScale` → `uiState.cameraWarning`).
  Buffered pre-reference frames are now raw (not blurred) so ORB sees full detail.
  Performance: `PlateHubTracker.ORB_FRAME_STRIDE` (default 1). Set to 2 and ORB runs every 2nd
  frame per pass, the frames between get homographies interpolated in time
  (`interpolateHomographies`). FINDING from the tests: interpolation is accurate (< 1 px) for slow
  sway but misses by ~5 px on fast jitter that changes direction every few frames — only raise the
  stride if timing demands it, and expect worse compensation on shaky clips. Timing: `StageTimings`
  per stage (decode wait, blur, template, ORB, match, homography) logged per rep as
  `PlateHubTracker: rep timing: frames=… total=…ms …` (logcat tag `PlateHubTracker`).
  Tests: `CameraMotionCompensatorTest` (9, real OpenCV via openpnp) — synthetic gym (textured
  background + hard-edged shapes), plate rising, a textured "lifter" moving inside the masked band,
  every frame warped by a known rotation+translation shake: compensated hub < 1 px from truth while
  raw is > 8 px off; still camera → unchanged; stride 2 on slow sway < 1 px with 12 ORB frames of
  24; featureless frames → LOW_STABILITY + last good homography; samples raw vs stable; warning
  threshold (exactly 20% → none); mask band; homography helpers/interpolation. Verified the mask
  matters: with it disabled the still-camera and featureless tests fail (lifter features hijack
  the homography). KNOWN GAP: no device timing yet — run a 20 s clip and read the logcat line to
  decide on the stride; the 20%/30-inlier thresholds are first-pass.
- [x] Plate-based scale replaces the manual two-tap calibration (v0.73.0 — also the first release
  of the markerless tracker / camera compensation / MediaCodec decode work above).
  (1) `util/barpath/PlateCircleDetector`: on each rep's BOTTOM tap, `Imgproc.HoughCircles`
  (HOUGH_GRADIENT, dp 1, Canny 100, accumulator 30) on a square region around the tap (half-side
  1.15 × the max radius, scaled to ≤ 480 px), radius 0.08–0.30 × frame width; picks the circle
  whose centre is closest to the tap AND contains it. Then `horizontalRadius` measures the
  HORIZONTAL radius from the strongest |I(x+1)−I(x−1)| edge (5 rows through the centre) within
  ±30% of the Hough radius on each side — a camera above the bar sees the plate slightly oval, and
  only the horizontal diameter is true size. Nothing found → a default circle (0.09 × width) at the
  tap, flagged `detected = false`. TOP taps reuse the bottom's diameter.
  (2) The circle is what the player draws, and its radius now feeds the tracker:
  `RepMark.plateRadiusPx` (source px) → `trackHub(plateRadiusPx)` (now SOURCE px, × frame scale),
  replacing the 0.09 × width default for template size, search margin and ORB mask band.
  (3) SCALE step: shows rep 1's reference frame (bottom tap) with the detected circle; a drag that
  starts within 28 dp of the edge sets radius = finger's distance from the centre; RESET CIRCLE
  restores the detected one. Plate diameter field (DataStore `plate_diameter_cm`, default 45,
  clamped 10–60, saved on ANALYZE, `UserRepository.get/setPlateDiameterCm`). Live debug label
  "1 px = 1.2 mm" over the frame; the results screen repeats it as "Scale: …".
  metersPerPixel = plateDiameterMeters / circle diameter px. `calibrationPoint1/2`,
  `referenceLengthCm`, `onScaleTap`, `onResetScalePoints` removed.
  Tests: `PlateCircleDetectorTest` (7, real OpenCV): plate found + centre/radius within 2–3 px,
  oval plate → horizontal radius (verified: with the horizontal step disabled this test fails),
  two plates → the tapped one, none → fallback, closest-must-contain-tap, edge profile incl. a
  frame-cut side, scale maths + label. KNOWN GAP: Hough params are first-pass on synthetic plates;
  real gym footage (rack uprights, other plates, motion blur) is unverified — if the circle is
  often wrong, drag-to-fix is the escape hatch and the accumulator threshold is the first knob.
  versionCode 102, versionName 0.73.0.
- [x] Compensated track → metres → reps → per-rep metrics, one tap per video (no version bump, not
  released). Decisions asked first: ONE TAP tracks the WHOLE video (the per-rep bottom/top taps had
  no stationary start or lowering phase to measure); a NEW offline `VideoRepDetector` (the spec's
  `VideoRepDetector`/`RepMetrics` didn't exist; `LiftPhaseDetector` is live-only, px/frame-count
  thresholds — left untouched); detail metrics as NEW COLUMNS on `bar_path_metrics`.
  (1) `domain/util/BarSignal` (`BarSignalBuilder.build`): stableX/Y (raw if absent) → LOST
  (`interpolated`) samples dropped → linear resample on a uniform grid at the MEDIAN real frame
  interval → height = −(y − y₀)·m/px (UP positive), x = (x − x₀)·m/px → existing
  `SavitzkyGolayFilter` (quadratic) `smooth` for height/x and `differentiate` for velocity, window
  = odd(0.3 s / interval), min 5 (9 at 30 fps). Re-zeroing to a rep's floor happens per rep
  (h − floorH ≡ −(yRef − yRefFloor)·m/px).
  (2) `domain/util/VideoRepDetector`: noise calibration from the leading run with |v| < 0.05 m/s
  (≥ 300 ms → σ = 1.4826·MAD, lift-off threshold max(0.5 cm, 4σ); else 0.5 cm). Hysteresis zigzag
  (deadband max(3 cm, 3 × threshold)) → bottom→top ascents kept if ≥ 10 cm and ≥ 50% of the biggest.
  Per rep: floor = median of the still run around the bottom (≥ 100 ms) else the bottom itself;
  lift-off = first sample above floor + threshold. `concentricFirst` (first movement up = deadlift →
  lowering after; down = squat/bench → lowering before).
  (3) `domain/util/RepMetricsCalculator` → `domain/model/RepMetrics`: liftOff, concentricEnd (first
  v < 0.05 after peak v), rom = height at concentricEnd, fullLockout = max height before the next
  lowering, MCV = rom / (concentricEnd − liftOff), peak v + its height, sticking point = local min
  in the first 60% of (first v-peak → concentricEnd), must dip ≥ 0.02 m/s (null otherwise), second
  peak after it, drift min/max x vs lift-off, lowering duration + peak speed, and the series
  (t, height, v, x) from 0.5 s before to 0.3 s after the rep. `driftDirection(dx, facesRight)`:
  bar sits in front of the lifter, so moving the way they face = away from the body.
  (4) `AnalyzeVideoSetUseCase` builds `BarPathAnalysis` (now with `metrics: RepMetrics?`) per rep,
  power from the same signal (F = m·(g + a), P = F·v over liftOff → concentricEnd).
  (5) One tap: `BarPathVideoTracker.trackClip` (default empty; `PlateHubTracker` decodes the whole
  video, forward + backward from the tap; shared `track()` helper; log line is now
  `PlateHubTracker: clip timing: …`). Runner `SetTrackState` = one `mark` + whole-video `samples`
  (`CompletedRep`/`startRep`/`redoLast`/`repWindowsFromCompleted` + their 3 tests removed). Player:
  one tap → Hough circle → tracks → plays back; RESET; GET VELOCITY. Scale frame = the tap frame.
  (6) Room v10 (`MIGRATION_9_10`, 13 nullable ADD COLUMNs via `@Embedded RepDetailColumns`):
  series_json (column-wise compact JSON, 0.01 mm resolution, `data/mapper/RepMetricsMapper`),
  lift_off_ms, concentric_end_ms, full_lockout_cm, peak_velocity_height_cm, sticking_*, second_peak_*,
  drift_min/max_cm, eccentric_duration_ms, peak_eccentric_velocity_ms. Backup DTO carries
  `details` (defaulted → old backups decode).
  (7) Results: REP DETAILS panel (new `RepDetailsSection.kt`) for the best rep, or the rep row the
  user taps; LIFTER FACES LEFT/RIGHT toggle (DataStore `lifter_faces_right`, default right) turns
  drift into towards/away from the body.
  Tests: `VideoRepPipelineTest` (9: up-positive uniform signal with a LOST spike ignored, SG window
  sizes, deadlift 3 reps — lift-off ±60 ms, ROM ±1.5 cm, peak v, lowering duration/speed; squat 2
  reps with lowering before; jittery stationary start → no early lift-off; noise alone → 0 reps;
  two-hump concentric → sticking point + second peak at the right height; drift + body direction;
  use case power), `RepMetricsMapperTest` (2). KNOWN GAPS: whole-video tracking fails outright if
  the plate is lost for 5 frames anywhere (walk-out, occlusion) — trim the clip; it also costs a
  full-video decode + ORB per frame (check the clip timing log). Thresholds (0.05 m/s still,
  10 cm / 50% ROM gate, 3 cm deadband) are first-pass. `MIGRATION_9_10` not run on a device.
- [x] Upload flow finished + regression test (no version bump, not released). Asked first: merge the
  circle confirm with diameter/weight into ONE confirm screen; write the instrumented test now, run
  it later (22778.mp4 not in the repo, no device connected).
  (1) Flow: PLAYER = frame scrubber (`BarPathTrackPlaybackContent` stripped to play/scrub/tap; its
  tracking/loupe/trail branches + 3 private composables removed) → tap on a floor frame → CONFIRM
  (SCALE step: Hough circle drag-to-fix, plate diameter, weight, TAP AGAIN / RESET CIRCLE / ANALYZE)
  → PROCESSING (`AnalysisProgressStep`: linear bar, "n / total frames" from container
  METADATA_KEY_VIDEO_FRAME_COUNT, CANCEL → back to confirm) → automatic analysis → RESULTS.
  Nothing is tracked before ANALYZE; the (possibly dragged) circle sizes the template. ViewModel:
  `pendingAnalysis` waits for the runner; failure / no reps → back to confirm with the reason; a track
  for the same mark is reused; restored ViewModel → PROCESSING while tracking, else confirm.
  `onGetVelocityNumbers`/`onReMark`/`liveSamples`/`placementFrame`/`isTracked`/`isTracking`/
  `trackingProgress` and runner `partialSamples` removed. Runner bug fixed: `runCatching` swallowed
  `CancellationException`, so a cancel wrote "Lost the plate" onto the cleared state.
  (2) `BarPathVideoTracker.trackClip` gained `onFrames(processed, total)`.
  (3) Per-frame homography: `TrackPoint.homography` (working px) → `BarPathSample.homography` in
  SOURCE px via `toSourcePx` (H_src = S⁻¹·H·S, S = diag(scale, scale, 1)).
  (4) RESULTS top = `SetResultPlayer`: ExoPlayer (RESIZE_MODE_FIT) + Canvas overlay. `overlaySegments`
  maps every reference-frame point through the CURRENT frame's H⁻¹ (`invertHomography`), drawn up to
  playback time; concentric (liftOff → concentricEnd) in colorScheme.primary 6 px, eccentric
  (`RepMetrics.eccentricStartMs` + duration — new field, stored as `eccentric_start_ms` in v10) in
  colorScheme.secondary 4 px; other segments not drawn. Live readout box (`readoutAt`): Speed,
  Height while inside a rep's series; Average / Peak / ROM of the latest finished rep.
  (5) `HeightVelocityCharts`: two stacked Canvas charts, one shared time axis (`chartTimeRange`),
  0 always on the y range; peak (green) / sticking (red) / second peak (amber) on both; playback
  cursor. `VelocityAtHeight` gained `tMs` (calculator fills it; mapper recovers it from the series).
  (6) Rep card: `repCardCells` adds PEAK AT HEIGHT + STICKING POINT (3 rows) when metrics exist;
  TUT = concentric time from the metrics.
  (7) Tests: `SetResultOverlayTest` (8: inverse homography, current-frame projection under a pan,
  phase split + up-to-playback, raw fallback, readout, toSourcePx, progress label/chart axis, rep
  card cells); mapper test updated. Instrumented `VideoSetRegressionTest` (androidTest
  util/barpath): asset 22778.mp4, tap (1222, 3430) at 3.0 s, 45 cm → asserts 1 rep, ROM 57±3,
  MCV 0.28±0.03, peak 0.39±0.04 at 19±4 cm, sticking at 34±5 cm; logs analysis time under logcat
  tag `VideoSetRegression`; SKIPS when the asset is missing. KNOWN GAP: NOT RUN — needs the clip in
  app/src/androidTest/assets and an ARM phone (`.\gradlew connectedGithubDebugAndroidTest`). Assumes
  the 4K tap coords are display (rotation-applied) px.
- [x] VBT Coach summary (no version bump, not released, NOT DEPLOYED). Coach tier only: a 4–6 sentence
  coaching read-out per rep (speed vs logged RPE, sticking point, bar path, one accessory), in a card
  under the result player's charts; hidden on any failure, nothing else depends on it.
  (1) `supabase/functions/vbt-summary` (Verify JWT ON): reads the caller from the JWT, checks
  `is_coach`, rebuilds the input from whitelisted numeric fields only (body ≤ 4 KB, lift name
  sanitised, drift turned into towards/away from the body), takes one from the daily quota, calls the
  Messages API (`npm:@anthropic-ai/sdk@1`, `claude-opus-5-5`, effort low, `fallbacks: "default"` via
  `server-side-fallback-2026-07-01`), refunds the quota if the call fails. Key = Supabase secret
  `ANTHROPIC_API_KEY`, never in the app. Type-checked against SDK 1.23.0 with tsc (no Deno locally).
  (2) Migration `0005_vbt_summary_quota.sql`: `vbt_summary_usage(user_id, day, count)`, RLS on with no
  policies; `consume_vbt_summary_quota` (atomic upsert, 30/UTC day) + `refund_vbt_summary_quota`,
  service_role only.
  (3) App: `functions-kt` added (same supabase BOM), `install(Functions)`. Room v11 (`MIGRATION_10_11`):
  `coach_summaries(request_hash PK, summary, created_at_ms)` — key = SHA-256 of the exact payload, so
  the same rep is never sent twice, saved or not. `CoachSummaryRepository`/Impl (cache → invoke →
  cache), `GetCoachSummaryUseCase` (IsCoachUseCase gate, null on any failure). RPE = the linked set's
  logged RPE (`SessionRepository.getSetRpe`); standalone analyses take an optional RPE from a
  "+ RPE (optional)" button on the confirm screen (reuses `RpeBottomSheet`, `uiState.rpe`); none picked
  → null, and the prompt says what RPE the speed suggests. The payload has no time series, video times or user data. Flipping
  LIFTER FACES refetches (drift reads differently). Bug caught by the new test: `JsonObjectBuilder.put`
  returns the previous value, so `x?.let { put(..) } ?: put(key, JsonNull)` always wrote null.
  Tests: `CoachSummaryPayloadTest` (4). KNOWN GAP: nothing deployed — run the migration, set the
  secret, deploy the function (commands in the session summary); not run end-to-end or on a device.
- [x] Release v0.74.0: ships the markerless one-tap tracking + metrics (Room v10), the finished upload
  flow (result player, charts), and the Coach summary + confirm-screen RPE (Room v11). Coach summary
  stays hidden until the Supabase migration 0005, the ANTHROPIC_API_KEY secret and the vbt-summary
  function are deployed. versionCode 103, versionName 0.74.0.

- [x] VBT number fixes for 22778.mp4 (released as v0.74.1, versionCode 104). (1) Scale: HoughCircles now runs in
  overlapping radius bands (HOUGH_GRADIENT gives each centre only its strongest radius, so one pass
  over 0.08–0.30 × width only ever returned the inner white 10 kg plate) and `largestConcentricCircle`
  picks the LARGEST circle whose centre is within 15% of its radius from the tap → the outer 45 cm
  bumper. `PlateCircleDetector.detect` takes the video width and maps tap/circle between video px and
  the decoded frame's px, so the circle, the "1 px = x mm" label and metersPerPixel are all in video
  px — the tracker's space. Confirm screen (drag edge / RESET CIRCLE / ANALYZE) unchanged.
  (2) Lift-off (`VideoRepDetector.liftOffIndex`): rep's peak velocity first, then walk BACKWARDS to the
  last sample with v < 0.05 m/s and < 3 cm above the ascent's lowest point. Floor (`floorBefore`) =
  median height in the 0.5 s before lift-off, over the samples there that are at rest (still, < 3 cm
  up) — for a deadlift that is the whole window; restricting it keeps a squat/bench bounce (no rest)
  from raising the floor (the plain median cost a squat 4 cm of ROM in the tests). The old "first
  sample above max(0.5 cm, 4σ)" rule is gone; the noise calibration now only sizes the zigzag deadband.
  (3) Sticking point: slowest local minimum strictly between the first velocity peak (first local max
  ≥ 50% of the rep's peak, so lift-off ripples don't count) and concentricEnd; no 60% search window;
  a dip < 5% of the first peak → no sticking point and no second peak (detail panel shows "no
  sticking point"). Second peak searched only after the sticking point.
  (4) Chart markers drawn on their own series sample (`markerSample`); the DB reload mapper now
  recovers marker samples only inside the concentric and uses the sample's own values.
  (5) Lifter facing was already saved/loaded via DataStore — no change.
  Tests: stacked-plate Hough, largest-concentric selection, radius bands, long-setup lift-off, <5% dip,
  first-peak/second-peak order, marker-on-sample (2). 3 old pipeline tests updated for the new lift-off
  definition. Regression test now detects in video px and also asserts plate ≈ 34% of width, lift-off
  8.4 ± 0.4 s and concentric time 2.1 ± 0.3 s. KNOWN GAP: regression NOT RUN — no phone connected and
  22778.mp4 not on this PC.
- [x] VBT wrong-rep fix for 22778.mp4 (released as v0.74.2, versionCode 105). A tracking glitch in the first
  ~0.5 s (0.83 m/s spike, path off-screen) was taken as the rep and the real pull at ~7 s ignored.
  (1) Camera homography sanity check (`homographyAcceptable`, CameraMotionCompensator.kt): vs the last
  GOOD homography of the pass — frame centre moves > 5% of width, scale changes > 3%, rotation > 2°,
  or inliers < 25% of the matches → rejected, last good reused, frame flagged low stability.
  `MotionEstimate` gained `matches`. (2) Jump gate (`domain/util/TrackGate.rejectJumps`): before any
  smoothing, a point that moved > 3 m/s (compensated position, real scale) since the LAST GOOD point
  is marked LOST and interpolated over; walks out both ways from the most confident sample (the tap
  frame), so a glitch that stays off-screen for many frames is rejected until the track returns.
  Confidence < 0.55 was already LOST in the tracker. `AnalyzeVideoSetUseCase.cleanTrack` runs it; the
  ViewModel uses the cleaned samples for the analysis AND the overlay. (3) Rep choice by height:
  zigzag ascents must rise for ≥ 0.4 s (`riseDurationMs`: bottom → first time within 5% of the top);
  no rep → `largestRise` fallback (rise > 50% of the clip's height range, ≥ 3 cm, ≥ 0.4 s). The
  concentric end is now searched only up to the rep's top. Floor unchanged (median of the resting
  samples in the 0.5 s before lift-off → 0 cm on the chart). (4) Camera warning counts only frames
  from lift-off/start of lowering to end of lowering/concentric end. (5) Overlay breaks the line at
  LOST and off-frame points and clips to the video rect. (6) `formatSpeed`: |v| < 0.005 → "0.00"
  everywhere speeds are shown. (7) Debug builds: "EXPORT CSV (debug)" on results shares one row per
  frame (t, xImg, yImg, xRef, yRef, confidence, inliers, homographyAccepted, height_cm, v_mps, lost —
  the last column is extra); `BarPathSample` gained confidence/inliers/homographyAccepted,
  `SessionShareImageSaver.shareText`. Tests: HomographyCheckTest (7), TrackGateTest (4), pipeline
  glitch-then-pull / short rise / fallback / CSV, overlay breaks, formatSpeed. Regression test now
  cleans the track first and asserts the floor ≈ 0 cm. KNOWN GAP: not run on the real clip (no
  phone/clip here); the homography thresholds may reject real hand-held shake (then the camera warning
  shows) — check the CSV's homographyAccepted column if compensation looks off.
- [x] VBT lift-off/velocity follow-up (released as v0.74.3, versionCode 106). 22778.mp4 on v0.74.2 still found
  lift-off at the video start (concentric 7.23 s vs ~2.07 s): its setup plateau sits 3–4 cm above the
  clip's lowest point, so the "< 3 cm above the bottom" lift-off condition never matched. (1)
  `liftOffIndex` is now velocity only: walk back from the rep's peak velocity to the first v < 0.05 m/s.
  `floorBefore` = median of the still (|v| < 0.05) samples in the 0.5 s before lift-off — height
  condition removed there too (same bug); the still-filter stays so a squat/bench bounce's descent
  doesn't raise the floor. (2) Double smoothing checked: there was none — velocity was already the SG
  derivative of the RAW grid positions, a separate fit with the same window. Merged into one pass
  (`SavitzkyGolayFilter.smoothWithVelocity`: value and slope from the same quadratic fit, 9 samples at
  30 fps) so it's one fit by construction. This does NOT explain a low peak (test: a 2.07 s cosine pull
  recovers its true 0.43 m/s peak within 2%); if 22778's peak stays ~0.34, look at LOST frames near the
  peak (interpolated straight across) or rejected homographies in the debug CSV. (3) Camera warning
  window = lift-off → end of the lowering (lowering only counted when it comes after lift-off). Tests:
  3.5 cm setup plateau → lift-off 7 s / concentric 2.07 s / floor 0 / mean power ≈ m·g·v̄; SG window
  and peak; same-fit value+slope; warning ignores a pre-lift lowering. KNOWN GAP: neither 22778 nor
  the bench clip 22783.mp4 was run — no clips or phone here, and no bench regression test exists.
- [x] Prompt 1 — Trim before analysis (docs/saiyanstrong_spyke_features_prompts.md; no version
  bump). New TRIM step between picking/recording a video and the plate tap (`TrimStep.kt`): looping
  preview, thumbnail strip (one per 0.5 s, `VideoTimelineThumbnails`), Material3 RangeSlider, "4.2 s
  of 17.0 s" label, AUTO + NEXT. AUTO = `MotionEnergyScanner` (every 3rd frame at 320 px wide, mean
  abs frame difference in the lower half) → pure `AutoTrimDetector` (threshold = median + 30% of
  peak−median after 3-sample smoothing; 1.0 s pad; null when no clear movement). The plate-tap player
  loops/scrubs only inside the range and has ◀ TRIM; taps are clamped into it; `trackClip` gained
  startUs/endUs and decodes only the range (runner + reuse check carry it); the result player loops
  inside it. Room v12 (`MIGRATION_11_12`): new `video_analyses` table (one per analysed video:
  set_log_id unique/CASCADE, exercise_id, created_at_ms, video_path (null for now), trim_start_us,
  trim_end_us) + `bar_path_metrics.analysis_id` (indexed, no FK). `saveVideoAnalysis` replaces
  saveBarPathMetrics/saveFreestandingBarPathMetrics (same rep choice as before, one transaction).
  Backup carries `videoAnalyses` + `analysisId` (defaulted). Tests written, NOT run (per the user's
  rules): `AutoTrimDetectorTest` (5) + instrumented `AutoTrimRegressionTest` on 22778.mp4 (skips
  without the clip). Build only verified (`assembleDebug`).

- [x] Prompt 2 — Live analysis screen (no version bump, no Room change). PROCESSING is now a live
  view (`AnalysisProgressStep.kt`): the tap frame dimmed to 35%, the bar path drawn live on it in
  reference-frame (camera-compensated) px, a circular magnifier (40% of screen width, crop = 16% of
  frame width ≈ 2.5x) of the CURRENT frame on the tracked point, updated ≤15/s, GRAYSCALE (the
  decoder only reads luma — agreed with the user), big %, status line (Finding the plate… /
  Tracking the bar… / Finding reps… / Calculating…), ETA from a 3 s moving-average fps
  (`AnalysisEta`, unit-tested, not run), Stop, screen kept awake. Tracker: `trackClipLive` =
  channelFlow of `LiveTrackEvent` (Point raw+ref, Magnifier, Lost, Done) on Dispatchers.Default;
  `trackHub` gained `onFrame` + suspend `onLost`. MAX_LOST_FRAMES lost in a row no longer fails
  outright: the pass pauses, the UI turns the ring red ("Lost the plate — tap it again"), the user
  taps the plate on the paused frame, and that PASS gets a new template from there (the other pass
  and the camera reference stay); no reply / Stop = failure as before. Runner collects the flow
  (livePath sorted by time, magnifier, lostFrame, retap()). Build only verified.

- [x] Prompt 3 — Measurement confidence (no version bump). Pure `domain/util/MeasurementConfidence.kt`:
  over lift-off → end of lowering only, camShift = max frame-centre shift of the ACCEPTED
  homographies (% of width), rejectedFrac = frames with a rejected homography or LOST point,
  medianInliers. GREEN < 1% & 0 rejected; AMBER < 8%, < 10% rejected, ≥ 60 inliers; else RED.
  `metricDisplay(kind, level, hasWeight)`: path always; height/velocity/power normal / "est." /
  hidden ("The phone moved too much to measure this", power: "This needs velocity"; no weight:
  "Add the weight to see this"). Results: ● Measured / Estimated / Path only chip → sheet (the 3
  numbers + filming tips); rule applied to the result rows, rep details, per-rep table + velocity
  chart, player readout, height/velocity charts, rep card ("—" on RED, "est." on AMBER); no Coach
  summary on RED. Old `cameraStabilityWarning` + its tests removed (replaced). Room v13
  (`MIGRATION_12_13`): video_analyses + confidence_level, cam_shift_pct, rejected_frac,
  median_inliers (nullable); backup carries them. Tests written, NOT run: MeasurementConfidenceTest
  (9); regression asserts 22778 → AMBER and adds 22783 (GREEN/AMBER) with a PLACEHOLDER tap —
  needs the real tap coordinates. Force not added (the app computes no force). Build only verified.

- [x] Release v0.75.0: ships Prompts 1–3 (trim before analysis, live analysis screen, measurement
  confidence; Room v12→v13). versionCode 107, versionName 0.75.0.

- [x] Prompt 6 — Link analyses to logged sets (no version bump). Room v14 (`MIGRATION_13_14`):
  `set_logs.set_type` (WARMUP/WORK/TOP_SET/BACKOFF, default WORK); `video_analyses` + thumbnail_path,
  track_path, video_start_us, meters_per_pixel, mass_kg, is_pr, is_gallery (existing unlinked rows →
  gallery). Capture modes: WORKOUT set (sets aren't in the DB until FINISH — they were silently
  treated as standalone before; now identified by setIndex, weight/reps/RPE/type in the route, the
  analysis saves unlinked and the id goes back via the workout entry's savedStateHandle
  (`BAR_PATH_LINK_KEY`/`BAR_PATH_REPS_KEY`); `SetLog.analysisId` (in memory) is linked to the real
  set in `SessionRepositoryImpl.saveSession`), LOGGED set (setLogId > 0, read via `getLoggedSet`),
  GALLERY (save creates a "Video analysis" session + set via `CreateVideoAnalysisSetUseCase`), REOPEN
  (`analysisId` — loads the kept clip + track, recomputes every rep). `AnalysisMediaStore` keeps the
  trimmed clip (MediaMuxer copy from the keyframe at/before trim start, timestamps rebased; the
  player gets `timeOffsetMs`), a 320 px thumbnail and the track JSON in filesDir/analyses;
  `BarPathResultStore.cleanUp` deletes unreferenced files and unlinked workout analyses > 24 h old.
  Set type: chips on the confirm screen, a tag + sheet on completed workout set rows. Rep count
  mismatch dialog updates the set (workout: in memory; logged: `updateSetReps`). PR badge
  (`PersonalRecord`: weight PR for that rep count or e1RM PR; first set never) on results + thumbs.
  Thumbnails on workout set rows and History (session) set rows open the saved result. Gallery quota
  now counts gallery analyses (`countGallerySince`). One rep stored per set (the best). Tests written,
  NOT run: PersonalRecordTest (5). Build only verified.

- [x] Release v0.76.0: ships Prompt 6 (analyses linked to sets, set types, saved clips/thumbnails,
  PR badge; Room v13→v14). versionCode 108, versionName 0.76.0.

- [x] Confirm-screen + "Path only" fix (no version bump). (1) "Path only" on real footage: the ORB
  background mask was 3 plate diameters wide; once the scale picks the 45 cm plate (~34% of the
  frame) that masked the WHOLE frame → no background features → every homography rejected → RED.
  `maskBand` now caps the band at 60% of the width (`MAX_BAND_WIDTH_FRACTION`). (2) Confirm screen:
  the frame overflowed onto the fields (fillMaxWidth + heightIn + aspectRatio) — now sized
  height-first inside 460 dp and clipped; ◀ OTHER FRAME / RESET OUTLINE sit right under it.
  `PlateCircleDetector.detectAll` finds every plate-sized circle on the frame (merged, ≤ 8) and shows
  them dashed; tapping a rim picks that plate (`candidateRimAt` — the rim decides between concentric
  plates), tapping elsewhere re-detects there (`onScaleRetap`). The outline is an ellipse
  (`PlateSelectionUi.heightVideo`): side dots = width (the scale), top/bottom dots = height, drag
  inside = move (`PlateEllipseGeometry.kt`). Tests written, NOT run: PlateEllipseGeometryTest (3),
  MaskBandCapTest (1). Build only verified.

- [x] Release v0.76.1: confirm-screen fixes (detected plates, ellipse outline, no overlap) + the
  "Path only" mask-band fix. versionCode 109, versionName 0.76.1.

- [x] Prompt 4 — Video-first result screen (no version bump, no Room change). With a video, RESULTS is
  now full-screen (`VideoResultScreen.kt`): the video + bar path (concentric 3 dp primary, eccentric
  2 dp secondary — dp not px, 3 px is invisible on a phone) + a dot on the bar; bottom-left
  "Deadlift · Set 2/4 · Work · 250 kg × 1" (`resultLabel`; workout = setIndex+1 of setIndex+1,
  logged/reopened = setNumber of `LoggedSet.setCount` (`SetLogDao.countSiblings`), gallery 1/1) + PR
  badge; right rail: speed ¼×/½×/1×, frame back/forward (tap = 1 frame, hold = repeat), play/pause,
  trim (`onReTrim` → TRIM, re-tap + re-analyse; off when reopened), Duo (greyed, "coming soon"),
  share, save (hidden when reopened), delete (confirm; unsaved → onRetry, saved → resultStore.delete
  + close), measurements toggle. DETAILS = ModalBottomSheet (half → full) holding the existing
  `ResultsStep` content in sheet mode (`playback` given: charts follow the shared playback, no
  player/share/save); a rep row tap closes the sheet and plays lift-off → end of lowering
  (`repPlayRange`). `SetResultPlayer` split into `ResultPlayback` (player owner: loop, speed, step,
  playRange) + `ResultVideoSurface` + `ResultCharts`. Old scrolling layout kept only for no-video
  results. Tests written, NOT run: ResultVideoSupportTest (3). Build only verified.

- [x] Release v0.77.0: Prompt 4 (video-first result screen). versionCode 110, versionName 0.77.0.

- [x] Prompt 5 — Speed-coloured bar path (no Room change). `SpeedRamp.kt`: single-hue ramp
  `speedColorArgb(|v|, repPeak)` pale gold (`SpeedRampSlow`) → PowerAmber → deep orange
  (`SpeedRampFast`), clamped; `segmentSpeed(t, reps)` from the rep series. `PathSegment` carries
  speed + rep peak. Video overlay: lift coloured by speed (3 dp), lowering 1.5 dp grey; single-colour
  mode = previous look; RED always single colour (speed unknown). "slow → fast" legend chip (ramp +
  0.00 / peak m/s) above DETAILS. "Path colour: SPEED / SINGLE COLOUR" row in the DETAILS sheet,
  DataStore `path_color_by_speed` (default speed). Rep card + the velocity replay use the same ramp
  (rep card: single colour = PowerAmber). Also: playback speed now cycles ¼× ½× 1× 1.5× 2×; the
  readout box moved top-left below the status bar (it was clipped under it / overlapped the rail).
  Tests written, NOT run: SpeedRampTest (2), ResultVideoSupportTest updated. Build only verified.
- [x] Release v0.78.0: Prompt 5. versionCode 111, versionName 0.78.0.

- [x] Prompt 7 — Duo mode (no Room change). Result screen's Duo icon → `DuoPickerSheet`: rep A /
  rep B chips (same set, works unsaved) or other saved analyses of the lift (new DAO query
  `getDuoCandidates`: newest first, weight · date · mean velocity; needs this analysis saved). Long-press
  on a set's video thumbnail in History opens the saved result with the picker (`createOpenRoute(id,
  openDuo = true)`, route arg `duo`). Clip A is handed over in memory (`DuoSource` singleton, built by
  `prepareDuo`); clip B = same clip or `DuoClipLoader` (kept clip + track, reps recomputed). New
  `DuoCompareScreen` (route `duo/{analysisB}/{repA}/{repB}`, -1 = same clip / best rep): two ExoPlayers
  on one lift-off-aligned clock (A drives, B re-seeks when > 40 ms off; bench lift-off = chest touch),
  stacked in portrait / side by side in landscape, shared scrubber + speed; ghost path of B on A (anchored
  on lift-off, scaled by both metersPerPixel, through A's current homography); velocity-vs-height chart
  (2 series, legend + end labels); B − A table (mean/peak velocity, ROM, sticking height, drift,
  concentric time; "+0.04 m/s" / "−3 cm", bold text only; speed rows "—" if a clip is RED). The capture
  ViewModel's loading code was NOT extracted (its runAnalysis drives UI state); the loader repeats the
  same steps. Tests written, NOT run: DuoSupportTest (5). Build only verified.
- [x] Release v0.79.0: Prompt 7. versionCode 112, versionName 0.79.0.

- [x] Prompt 8 — Velocity loss per set + alert after the analysis (no live mode — agreed with the
  user: alert when the result opens). Pure `domain/util/VelocityLoss.kt` (loss = (best − last)/best,
  2+ reps; passedTarget = loss > target; sameWeight ±2.5 kg). Result screen: "Speed loss 18%" chip
  (hidden on RED, "· est." on AMBER) + per-rep table header; per-lift target (DataStore
  `velocity_loss_targets` "id:pct,…", default 20%, 5–50% in DETAILS); a fresh result over target →
  vibration + tick tone (`util/SetAlertFeedback`, VIBRATE permission added) + "Speed loss 21% — end the
  set?" banner (never on reopen, never stops anything). "+0.03 m/s vs 14 Dec": rep 1 MCV vs the newest
  earlier analysis of the lift at ±2.5 kg with a stored rep-1 speed (only sets saved from v0.80.0 on have
  one). Room v15 (`MIGRATION_14_15`): video_analyses + velocity_loss, rep1_mean_velocity_ms; saved with
  the analysis, in backups. Tests written, NOT run: VelocityLossTest (4). Build only verified.
- [x] Release v0.80.0: Prompt 8. versionCode 113, versionName 0.80.0.

- [x] Prompt 9 — Estimated 1RM from bar speed (no Room change). Pure `domain/util/LoadVelocityProfile.kt`:
  `MvtLift` (deadlift 0.15 / squat 0.30 / flat barbell bench 0.17 / overhead press 0.19 m/s, matched by
  exercise name like the Home Big Three, incline/decline bench excluded), least-squares line + R²,
  unlock = 3 loads each ≥ 10% heavier than the last counted, e1RM where the line hits the MVT, ±1 SE by
  inverse prediction, "rough estimate" when R² < 0.8, no estimate if heavier wasn't slower, learned MVT
  = median of analysed RPE-10 singles. Data: new DAO queries (weight + stored fastest-rep MCV of
  GREEN/AMBER analyses, last 90 days; RPE-10 singles via set_logs). `GetSpeedBasedE1rmUseCase`.
  Exercise detail CHARTS tab: "SPEED-BASED e1RM" card (profile chart points + line + dashed MVT, R², range,
  "Speed-based e1RM: 262 kg (singles log: 267 kg)" — heaviest logged single; nothing overwritten).
  Settings → TRAINING: MVT −/+ 0.01 per lift + "Learn my MVT" (DataStore `mvt_overrides`, `mvt_learn`).
  Tests written, NOT run: LoadVelocityProfileTest (6). Build only verified.
- [x] Release v0.81.0: Prompt 9. versionCode 114, versionName 0.81.0.

- [x] Prompt 10 — Weekly / monthly recaps with Power Level (no Room change). Pure
  `domain/util/RecapCalculator.kt`: finished periods (weeks from Monday, months from the 1st, last 12
  with sessions), sessions/sets/volume, PRs (non-warm-up set beating every earlier e1RM of that exercise;
  never the first), top-5 best e1RM + change vs before the period, average speed loss over analysed
  non-warm-up sets, fastest rep per weight per lift, Power Level progress ("Super Saiyan → Super Saiyan
  2: 64% of the way", evolution called out). Milestones from `assets/recaps/milestones.json`
  (`MilestoneDef`; types FIRST_ANALYSIS, LIFT_WEIGHT, E1RM_HIGH, SESSIONS_IN_MONTH, POWER_STAGE,
  TOTAL_SESSIONS — new entries of these types need no code). `GetRecapsUseCase`, `MilestoneRepository`,
  new DAO `getRecapRows`. Screens: `RecapsScreen` (WEEKLY / MONTHLY / MILESTONES tabs; asks for
  notification permission once on Android 13+) and `RecapScreen` (+ SHARE: 1080×1350 DBZ card, own
  numbers only, metric). Entry: Home "RECAPS" card, History "RECAPS" button, the notification.
  `RecapWorker` (daily periodic, KEEP, scheduled in SaiyanStrongApp) announces the newest finished week /
  month once (DataStore `recap_notified_*`, ≤ 3 days old) via `RecapNotifier`; tap →
  `PendingRecapNavigation` → recap route. Settings → TRAINING "Recap notifications" (default ON).
  POST_NOTIFICATIONS permission added. Tests written, NOT run: RecapCalculatorTest (4). Build only verified.
- [x] Release v0.82.0: Prompt 10. versionCode 115, versionName 0.82.0.

- [x] Prompt 11 — Report a tracking problem + privacy audit (no Room change). Result screen gains a
  🚩 rail button → dialog ("Include the trimmed video clip", off by default) → `TrackingReportBuilder`
  zips frames.csv (existing debug CSV), analysis.json (trim, tap, plate outline, m/px, plate diameter,
  weight, facing, confidence numbers, per-rep metrics, speed loss), device.txt (app version, model,
  Android) and optionally clip.mp4 (unsaved: `AnalysisMediaStore.saveClip(outFile)` cut to the trim;
  reopened: the kept clip) into cache/shares, then `SessionShareImageSaver.shareFile` opens the share
  sheet. No account data in it. Privacy: the Coach summary is now TAP-TO-REQUEST ("GET COACH SUMMARY"
  button in DETAILS, Coach tier only, never on RED) — it used to send rep numbers automatically when
  DETAILS opened. `docs/privacy_audit.md`: every network call + SDK, what leaves the phone, gaps (no
  self-service account/backup deletion yet — needed before a Play release with sign-in) and a Play
  "Data safety" draft. Note "Analysis runs on your phone. Your videos stay on your phone." on the
  confirm and analysis screens. Regression tests (Prompt 11.3) not run — per the user's rules. Build only verified.
- [x] Release v0.83.0: Prompt 11. versionCode 116, versionName 0.83.0.

- [x] UI restyle step 1 — foundation (v0.84.0), "Saiyan armor + ki aura". New palette in `Color.kt`
  (Void crimson-black, Armor cards, KiGold accent, GiOrange main action, ScouterGreen measured numbers,
  Danger, TextHigh/TextMuted); old token names are aliases so the whole app shifts at once. Stage accent:
  `ThemeViewModel` (GetEvolutionStageUseCase) → `SaiyanTheme(stage)` in MainActivity → `LocalSaiyanAccent`
  + `colorScheme.primary` (Base white-blue, SSJ1–3 gold, God crimson, Ultra silver; snaps on first load,
  animates 1.2 s when the user evolves). Fonts bundled in `res/font` (OFL, licence in
  `docs/fonts-OFL.txt`): Bangers (titles) + Chakra Petch (everything else, now the default text font);
  `SaiyanType` 34/22/17/15/13 sp + tabular `Number`. `Shapes.kt`: cut-corner `ArmorShape` cards,
  `ButtonShape`, `ChipShape`, wired as M3 shapes. `SaiyanButton` = filled gi-orange main action.
  `components/SaiyanKit.kt`: ScreenHeader, SectionTitle, ArmorCard, SecondaryButton, StatTile/StatRow,
  SaiyanChip, SaiyanSpacing. Screens not yet rebuilt (steps 2–6: Home + 5-tab bar, Workout, History/
  Exercises/Body/Recaps, video analysis, Settings/Coach/Onboarding). Build only verified.
- [x] Release v0.84.0: UI step 1. versionCode 117, versionName 0.84.0.

- [x] UI restyle step 2 — Home + bottom bar (v0.85.0). `ScouterGauge` redrawn in the stage accent with a
  slowly breathing ki-aura glow (the one ambient motion on Home; `aura = false` on the share card),
  Chakra Petch number + Bangers stage name. Home rebuilt from the kit: ScreenHeader (help icon opens the
  Power Level sheet; tapping the gauge does too), "64% of the way to Super Saiyan 2 (50,000)" line,
  Streak / This week / DOTS `StatTile`s, orange "Start workout" button inline, Tools row (Bar speed with
  quota, Bodyweight → new `BodyWeightSheet` with delta, sparkline and log input, Recaps), Best estimated
  1RM tiles, Last 12 weeks heat strip (+ History link), version line at the bottom (tap = re-check
  updates on github). Old pinned CTA, black telemetry bar, "SCOUTER ONLINE", body-weight and bar-path
  cards removed. Sheets + update banner moved to `home/HomeSheets.kt` (500-line rule). Custom
  `navigation/SaiyanBottomBar.kt`: Home · History · raised gi-orange Workout circle · Exercises · Settings
  (5 tabs; a tab stays selected on screens opened from it via route prefixes). Body (biomechanics) moved
  into Exercises: "Body mechanics" card on the Exercises screen; its screen got a back header. Build only verified.
- [x] Release v0.85.0: UI step 2. versionCode 118, versionName 0.85.0.

- [x] UI restyle step 3 — Workout screens (v0.86.0). Workout landing rebuilt from the kit (ScreenHeader,
  orange "Start an empty workout", Repeat last workout card, From your coach cards with Add, My templates
  as armor cards, an empty state that says what to do). Active workout: Armor top bar (minimise · tabular
  timer · orange Finish button; the dead refresh button removed), Bangers workout title + "n sets, X t
  lifted" line (replaces the duplicate timer and the black telemetry bar), cut-corner exercise cards
  (accent edge while sets are pending), sentence-case menu and column headers, completed rows tinted in
  the stage accent with a filled check, pending rows on ArmorRaised with an outlined check, load hints
  "Try 102.5 kg", rest bar in gi orange ("Rest 1:24", −30 s / +30 s / Skip), "Add exercise" secondary
  button. Shared pieces restyled: `SetCell`/`StepperRow` (accent focus, tabular numbers), set-type chips/
  sheet, gold `PrBadge` ("PR!"), analysis thumbnail, `RpeBottomSheet` (plain-language explanation),
  `ConfirmDialog` (Bangers title, sentence-case labels, red only for delete/remove/discard). Session
  complete: Bangers "SESSION COMPLETE!", one hero card (volume, power earned, stage progress), Duration/
  Sets/Exercises tiles, armor result cards (bar-speed numbers in scouter green), Save as template + Share
  card side by side, pinned Delete + Done bar. Exercise picker: back header, search with icon, chips.
  `ScreenHeader` gained `horizontalPadding`. Build only verified.
- [x] Home fix (in v0.86.0): the user couldn't find video upload/analysis — on v0.85.0 it was the small
  "Bar speed" tool tile. Now a highlighted "Analyse a lift video" ArmorCard right under Start workout
  (record or upload, with the monthly free count); Tools keeps Bodyweight + Recaps.
- [x] Release v0.86.0: UI step 3. versionCode 119, versionName 0.86.0.

- [x] UI restyle step 4 — History, Exercises (+ Body mechanics), Recaps (v0.87.0). A reusable mechanical
  pass (scratchpad `restyle.py`: monospace/letter-spacing dropped, 8–12 sp → 13 sp, white → TextHigh/
  TextMuted keeping faint chart lines faint, TelemetryGreen → TextMuted, all-caps literals → sentence case
  with acronyms kept) + `cards.py` (grey rounded cards → `ArmorShapeSmall` with a hairline) +
  `fiximports.py`, then hand-built headers: History (ScreenHeader + Recaps action; no back arrow on a
  tab; empty state; armor session cards; month headers "December 2026 · 3 workouts" as Heading/Small; PR
  count in gold), Exercises (ScreenHeader, Body mechanics card with icon, search with icon, SaiyanChip
  filters, "Squat, quadriceps" rows), exercise detail (back ScreenHeader, sentence-case tabs with accent
  indicator), body-mechanics screens (ScreenHeaders, "Pick a lift"), Recaps (ScreenHeader, accent tabs,
  armor summary cards) and Recap. Scanline texture removed from these screens. Build only verified.
- [x] Release v0.87.0: UI step 4. versionCode 120, versionName 0.87.0.

- [x] UI restyle step 5 — video analysis screens (v0.88.0). Same mechanical pass (restyle.py / cards.py /
  fiximports.py) over capture, trim, analysis, result player, replay, Duo, confidence and rep-details UI
  (dormant LiveSessionUi/LockOnReticle and the Canvas RepCardGenerator left alone). By hand: capture screen
  gets a back ScreenHeader "Analyse a lift" (was the amber "BAR PATH — SET ANALYSIS" line); Duo and Replay
  get ScreenHeaders; Trim title in SaiyanType.Title. The stale marker-era tips card is replaced by a
  "Before you film" ArmorCard (side-on, phone still, a whole plate in view, good light; "Got it" dismisses).
  Confirm screen: "Plate size" section with preset chips 45 / 40 / 32.5 / 23 cm (bumpers + 20/25 kg, steel
  15 / 10 / 5 kg) above an "Other size (cm)" field; fields share `saiyanFieldColors()` (accent focus,
  ArmorRaised, ChipShape); "Set type" heading. Build only verified.
- [x] Release v0.88.0: UI step 5. versionCode 121, versionName 0.88.0.

- [x] UI restyle step 6 — Settings, Coach, Onboarding (v0.89.0); the 6-step restyle is complete. Same
  mechanical pass over Settings (+ MVT section), Coach mode, My athletes, Athlete history and Onboarding.
  By hand: Settings gets ScreenHeader (tab, no back), section titles as Heading/TextHigh, armor rows,
  ButtonShape action buttons ≥ 48 dp, sentence-case labels ("Sign in with Google", "Back up now", On/Off);
  the three Coach screens get back ScreenHeaders + Heading section titles + sentence-case buttons;
  Onboarding titles in Bangers Display in the stage accent, "Step n of 4" in place of "01 // TRACK".
  Build only verified.
- [x] Release v0.89.0: UI step 6. versionCode 122, versionName 0.89.0.

- [x] Updater no longer piles up APKs (v0.89.1). Every update was saved as cache/updates/SaiyanStrong-<tag>.apk
  (~100 MB each) and never deleted. `UpdateInstaller.clearDownloadedUpdates(context)` now empties that folder
  before each new download and at app start (`SaiyanStrongApp.onCreate`, IO) — by then the update is installed
  or abandoned. Existing piles are freed on the first start of v0.89.1. Build only verified.
- [x] Release v0.89.1. versionCode 123, versionName 0.89.1.

- [x] Smarter exercise list + search (v0.90.0), release 1 of 3 after a web/GitHub look at Strong, Hevy and
  open-source Compose loggers. New pure `domain/util/ExerciseRanker`: empty search → Recently used (last
  30 days) → Done before (by count, then last used) → Popular lifts (fixed `POPULAR` name list, must match
  ExerciseSeeder) → A–Z, with section headings. Search: word-based, any order, brackets/dashes ignored,
  plural finds singular, joined words ("pullup"), shorthand (ohp, rdl, sldl, bp, dl, db, bb, kb, ghr);
  match quality (name starts with query → every word starts a name word → found anywhere) first, then the
  same usage order. "A–Z" chip switches to plain alphabetical. Shared `components/ExerciseList.kt`
  (`rankedExerciseItems`, rows "12× · 3 days ago") used by the Exercises tab, the workout picker and the
  Home video-analysis picker (now also gets usage). DAO `getUsage()` (count + MAX(sessions.date_ms))
  replaces `getUsageCounts`; `ExerciseUsage` model; repo `getExerciseUsage()`. No Room change. Tests
  written, NOT run: ExerciseRankerTest (8). Build only verified.
- [x] Release v0.90.0. versionCode 124, versionName 0.90.0.

- [x] Set logger tweaks (v0.91.0), release 2 of 3. Set rows moved to new `workout/WorkoutSetRows.kt`
  (ActiveWorkoutScreen.kt 829 → ~620 lines). (1) Swipe a set left to delete (M3 SwipeToDismissBox, rows
  keyed by `timestampMs`); logged sets get a "Set 3 deleted · Undo" snackbar — VM keeps `deletedSet`
  (`onUndoDelete` re-inserts + renumbers, `onDeleteCommitted` makes it final and only then deletes the
  set's video analysis); swiping an empty row removes it (`onRemovePendingSet`). Long-press + confirm gone.
  (2) Tap the set number → menu: set type (Warm-up / Work / Top set / Back-off / new Drop set), "To
  failure" on/off, Delete/Remove set; the number shows W / D / F. New sets carry their type
  (`onLogSet(..., setType)`). `SetType.DROP` added (stored by name, no migration). (3) Tap the grey
  previous value to copy its kg × reps into the row. (4) New empty rows start from last time's numbers
  for that set number, else the set above. (5) "Last time · 12 Dec: 100×5, 100×5, 105×3" under each
  exercise name (`lastTimeLine`). Build only verified.
- [x] Release v0.91.0. versionCode 125, versionName 0.91.0.

- [x] History + exercise detail layout (v0.92.0), release 3 of 3. History: month headers "3 workouts · 4.20 t";
  session cards lead with title (+ video icon when a set has an analysis — VM flatMapLatest over
  `getAnalysisSummariesForSets`), "Today / Yesterday / Mon 15 Dec · 18:30" (`relativeSessionDate`),
  duration · volume · PRs (gold, only when > 0), then at most 4 exercise lines and "+N more". Exercise
  detail: summary header above the tabs (best est. 1RM in scouter green, "Last done 3 days ago", session
  count); charts moved to new `exercises/ExerciseCharts.kt` with 3 months / 1 year / All chips
  (`filterRange`), sentence-case titles, "Peak x" and tap a point to read its date + value
  (`nearestPointIndex`, highlighted point + guide line); History tab cards show sets · volume and mark the
  best set (Epley). Tests written, NOT run: ExerciseChartsTest (3). Build only verified.
- [x] Release v0.92.0. versionCode 126, versionName 0.92.0.

- [x] W1 — Work (kJ) foundation (docs/work_metric_spec.md; no UI, no Room change). W0 decisions: Power Level
  stays on tonnage (Q1 = A); dumbbells logged per hand (PER_HAND = ×2); unilateral work logs both sides in
  the reps (PER_SIDE = weight as is, no side factor); bodyweight lifts logged as bodyweight + added
  (BODYWEIGHT_PLUS: added = logged − logged bodyweight, 0 = just bodyweight); a finer `Muscle` list (19).
  New `assets/exercise_mechanics.json` (all 150 exercises by id: type DYNAMIC/ISOMETRIC/CARRY, loadMode,
  defaultRomRatio, romFormula KNUCKLE_MINUS_PLATE / FOOT_LEVER_042 / ARM_LENGTH (+ romFormulaExtraCm:
  deficit 5, snatch grip 8), bodyFraction, estimated for machines/cables/levers, muscle weights 1.0/0.5).
  Generated from a value table (scratchpad gen_mechanics.py), editable by hand. `domain/model/
  ExerciseMechanics.kt` (+ BodyProfile model, RomSource/RomResult, WorkResult/WorkMissing),
  `MechanicsRepository` + `MechanicsRepositoryImpl` (asset parsed once, cached). Pure `domain/util/
  WorkCalculator`: `resolveRom` (Video median of last 5 → Tape → Body → Default ratio × height),
  `workForSet` ((load + bodyFraction × bw) × 9.81 × ROM × reps; holds/carries/missing → null + reason),
  `isHardSet` (RPE ≥ 7, else any non-warm-up), `hardSetsByMuscle`. Tests written, NOT run:
  WorkCalculatorTest (6, incl. the spec's 8.2 / 5.2 / 2.2 kJ example). Build only verified.
- [x] Release v0.93.0 (W1, nothing visible yet). versionCode 127, versionName 0.93.0.

- [x] W2 — Body measurements (v0.94.0). Room v16 (`MIGRATION_15_16`, CREATE TABLE only — existing data
  untouched): `body_profiles` (measured_at_ms, height_cm required, knuckle/shoulder height, upper arm,
  forearm, foot lever — all cm, nullable). A new row per "Measure again"; the newest is used.
  `BodyProfileEntity`/`BodyProfileDao`, `BodyProfileRepository` + Impl (returns W1's `BodyProfile`).
  Backup carries `bodyProfiles` (defaulted → old backups decode). Pure `domain/util/BodyMeasurementValidator`
  (`BodyField` ranges: height 120–230, bodyweight 30–250 kg, knuckle 50–110, shoulder 100–200, upper arm
  20–50, forearm 18–40, foot lever 10–25; "," or "."; knuckle < shoulder < height). New
  `screens/body/BodyMeasurementsScreen` + VM (route `body_measurements`, under the Settings tab): step by
  step, one field per page with the spec's measuring instruction, a "Video guide coming soon" box, Next/Back,
  Skip for optional fields; bodyweight step only when the bodyweight log is empty (saved into that log);
  summary page + Measure again (pre-filled). Settings → Training → "Body measurements" row ("Not set" /
  "180 cm · 12 Dec"). Migration SQL checked against the exported 16.json. Tests written, NOT run:
  BodyMeasurementValidatorTest (4). Build only verified. versionCode 128, versionName 0.94.0.
- [x] W3 — ROM per exercise (v0.95.0). Room v17 (`MIGRATION_16_17`, CREATE TABLE only): `exercise_roms`
  (exercise_id PK, rom_cm, source TAPE, measured_at_ms), one tape value per exercise; in backups
  (`exerciseRoms`, defaulted). `ExerciseRomRepository` + Impl (tape values + `VideoAnalysisDao.getRecentRomsCm`:
  last 5 GREEN/AMBER analyses, pre-v13 ones without a confidence level skipped). `GetExerciseRomUseCase` =
  live `ExerciseRom` (mechanics, resolved ROM, tape, video count) through `WorkCalculator.resolveRom`; never
  stored, so a new ROM applies to all history (visible in W4). Exercise detail → About tab:
  `ExerciseRomCard.kt` (cm + Video/Tape/Body/Default badge, tap = where it comes from, remove tape value,
  "Add your height" when nothing resolves; no card for holds/carries). Measure ROM: "Film a set" (standalone
  capture route, counts towards the monthly quota) only where `ExerciseMechanics.canFilm` (TOTAL load, not
  estimated, new JSON flag `hasPlate` false for goblet squat, overhead tricep extension, dumbbell pullover,
  donkey calf raise); "Tape method" = steps per category + start/end height, pure `TapeRomCalculator`
  (2–150 cm). Migration SQL checked against the exported 17.json. Tests written, NOT run:
  TapeRomCalculatorTest (2). Build only verified. versionCode 129, versionName 0.95.0.

- [x] W4 — Work (kJ) and hard sets shown (v0.96.0; no Room change). All live: `GetWorkContextUseCase` →
  `WorkContext` (mechanics + ROM per exercise + bodyweight log; each set uses the bodyweight logged closest
  to its date), so a new ROM or an edited set updates old workouts too. Pure `domain/util/WorkSummary` (kJ,
  kJ per lift, hard sets, hard sets per muscle, sets not counted; holds/carries aren't "missing") +
  `TrainingWeek` (Monday to Monday). All-exercise ROM queries (`VideoAnalysisDao.getAllRomRows`).
  `util/WorkFormatter` is the only place that formats kJ ("≈" = estimated). `components/WorkUi.kt`:
  `SetWorkLabel` ("— kJ" says why when tapped), `WhyKjSheet`. Shown on set rows (active workout, session
  summary), active workout header ("12 sets, 48 kJ", tonnage below), session summary hero (Work, hard sets,
  small tonnage, Why kJ?), Home "This week" tile (kJ, tonnage below) → new `screens/week/WeekScreen` (route
  `week`): total, bars per lift, hard sets per muscle, earlier weeks. Warm-ups count in kJ. Power Level,
  History cards, recaps, share cards and Coach screens stay on tonnage. Tests written, NOT run:
  WorkSummaryTest (5). Build only verified. versionCode 130, versionName 0.96.0.

- [x] More body measurements + movement ranges (v0.97.0), from the user's phone check of W4. Room v18
  (`MIGRATION_17_18`: 4 nullable ADD COLUMNs on body_profiles: knee_height_cm, hip_height_cm, calf_range_cm,
  curl_range_cm; in backups). `RomFormula` now KNUCKLE_MINUS_PLATE, ARM_LENGTH, SQUAT (thigh + 0.12 × knee
  height + 0.18 × torso), LUNGE (thigh), HINGE (0.72 × torso), CALF (measured range, else 0.42 × foot lever),
  CURL (measured range); thigh = hip − knee, torso = shoulder − hip. Formulas with assumed joint angles
  return estimated = true ("≈"). The foot lever step only appears when calf range is skipped. Standing
  free-weight curls default 0.20 → 0.30 × height (preacher, incline, spider, concentration, cable and machine
  curls still 0.20, probably low). Validator: shoulder 76–88% of height, hip ≥ knee + 20, shoulder ≥ hip + 25.
  Mechanics JSON flag `stack` (36 cable/machine lifts): tape steps say to measure the weight stack; all tape
  steps say only the height difference counts. Layout: the NavGraph Scaffold already pads the system bars, so
  tab screens must NOT add `statusBarsPadding()` (removed from Body, Weekly work, Recaps, Recap); the Workout
  tab label is no longer cut off. Tests written, NOT run. Build only verified. versionCode 131, versionName 0.97.0.

- [x] Squat depth (v0.98.0). Optional body measurement "hip height in the squat" (floor to the bony hip point
  at the bottom), asked only when hip height is filled in. Room v19 (`MIGRATION_18_19`: body_profiles
  squat_hip_cm, nullable; in backups). SQUAT formula = hip − squat hip + 0.18 × torso when measured, else the
  thighs-level formula; sumo and box squat use the new `SQUAT_LEVEL` (never the measured depth). Shoulder and
  hip steps say "bone, not muscle/glute". Tests written, NOT run. Build only verified. versionCode 132,
  versionName 0.98.0.

- [x] Lift styles B1a (v0.99.0; SPEC.md). A style = a modifier of barbell squat (id 1), deadlift (2) or bench (3):
  Competition and Gym by default, the user adds their own ("High bar"). Room v20 (`MIGRATION_19_20`):
  `lift_styles` + `set_logs.style_id` (nullable, no FK; old sets stay untagged); both in backups. Defaults have
  fixed ids (exercise × 10 + 1/2), inserted with IGNORE on every start and after a restore; removing = archived.
  `LiftStyle.forReps`: 1 rep → Competition, 2+ → Gym; a style picked by hand in a workout sticks for that
  lift's next sets (`pickedStyles`). `components/LiftStyleUi.kt` (`SetStyleChip` on set rows, `StyleFilterRow`),
  `exercises/LiftStyleCard.kt` (About tab). The style filter on exercise detail covers header, charts, records and
  history; the speed-based 1RM card is hidden while filtered. Style settings don't change kJ yet: that's B1b
  (ROM per style, bar speed per style, ROM list). Tests written, NOT run: LiftStyleTest (2). Build only
  verified. versionCode 133, versionName 0.99.0.

- [x] Lift styles B1b (v0.100.0; SPEC.md): ROM and bar speed per style. Pure `domain/util/RomBook` is the one place
  that picks a ROM: `romFor(exerciseId, styleId)` = the style's video → its tape → its own squat depth
  (`WorkCalculator.depthRom`) → the lift's normal ROM ("≈", `fromNormal`). Normal ROM = measurements without a
  style only. `LiftStyle.sameSetupIds`: styles with identical settings share ROM and speed data; an own style
  without settings shares with nothing. `GetRomBookUseCase` feeds `GetExerciseRomUseCase`, `GetWorkContextUseCase`
  (`WorkContext.styleRoms`) and the new `RomListScreen` (Settings → Range of motion, route `rom_list`). An
  analysis has the style of its linked set (join, no column). Speed-based 1RM and "vs last time" compare only the
  same setup (under All: sets without a style; unfinished-workout analyses are left out for these lifts). Gallery
  videos: style chips on the confirm screen (By reps / style / No style), route arg `styleId` (-1 / id / 0).
  Room v21 (`MIGRATION_20_21`): `exercise_roms` rebuilt with PK (exercise_id, style_id), 0 = no style, rows
  copied. Tests written, NOT run: RomBookTest (4). Build only verified. versionCode 134, versionName 0.100.0.

- [x] W5 — Polish (v0.101.0; no Room change); the W0–W5 work spec is complete. Session summary: one-time card
  "Measure your body once to see real work instead of tonnage" when no body profile exists (DataStore
  `measure_body_card_done`, set by either button, not in backups). Exercise detail: a line under the header on
  every tab when the ROM source is Default ("Range of motion is a rough guess. Measure it") opens the Measure ROM
  sheet; the sheets moved out of `ExerciseRomCard` into `ExerciseRomSheets` at screen level. Power Level stays on
  tonnage. Build only verified. versionCode 135, versionName 0.101.0.

- [x] B2 — Your body in the stickman (v0.102.0; SPEC.md; no Room change). New `Archetype.ME` (first card in Body
  mechanics; opens Body measurements without a profile; not in the JSON assets, `Archetype.FIXED` = the four types).
  Pure `domain/util/BodyLengths` (profile → lengths; missing or impossible ones from average shares of height,
  listed) and `BodyStickmanBuilder` (cm geometry → the same nodes as `StickmanKinematics`): squat to the user's or
  style's depth, bar on the back by bar position, torso solved so the bar stays over mid-foot, shin angle (15–42°)
  picked so the bar travels the app's ROM; deadlift from plate height to knuckle height; bench = the app's ROM;
  press without a distance claim. `GetMyStickmanUseCase` (live), `MyStickmanFacts.kt` (text; shows both numbers when
  they differ > 3 cm), style chips on the visualizer. Compare: "Me" vs one fixed type (chips); fixed a bug that drew
  every lift in Compare as a squat. kJ unchanged. Checked by running the compiled geometry for 8 bodies (rigid
  limbs, bar drift 0, no jumps) and looking at rendered poses. Tests written, NOT run: BodyStickmanBuilderTest (4).
  versionCode 136, versionName 0.102.0.

- [x] B3 — Joint demand (v0.103.0; SPEC.md). New optional measurement **knee travel** (knee joint in front of the ankle
  bone at the bottom of the squat), in the body profile and per squat style: the shin angle decides the hip/knee split
  (5 degrees is about 7 points) and bar distance can't show it. Room v22 (`MIGRATION_21_22`): `knee_travel_cm` on
  body_profiles and lift_styles, both in backups; it doesn't change ROM, kJ or `sameSetupIds`. `BodyStickmanBuilder` uses
  it for the squat (else the angle that fits the ROM) and gives `BodyMotion.sideAt` (joint x positions). Pure
  `domain/util/JointDemand.kt`: Nm at hip, knee, lower back = weight above the joint x horizontal distance; share at the
  hardest point. Without knee travel the split is a range (`MyStickman.alternatives`, shin ±5° with a measured ROM, else
  ±10°) and styles are never ranked. `JointDemandPanel.kt` on the "Me" visualizer (squat, conventional deadlift): live Nm,
  share bar, weight steps (starts at the last logged set, `GetLiftLoadUseCase`), "Compare with" another squat style next
  to it. Numbers checked against a separate Python calculation (72 cases, worst 0.011 Nm). Tests written, NOT run:
  JointDemandTest (3). versionCode 137, versionName 0.103.0.

- [x] B4 — Weak points + kWh (v0.104.0; SPEC.md; no Room change); the "Your leverages" spec is complete. "Where it slows"
  card on the Charts tab of squat, deadlift and bench, following the style filter (same setup only; All = sets without a
  style). `GetWeakPointUseCase`: the newest 5 GREEN/AMBER analyses of the last 90 days at 80%+ of the best Epley 1RM (sets of
  1–10 reps, same setup, 90 days). The database keeps only the fastest rep, which slows the least, so all reps are worked out
  again from the saved track and the slowest one with a sticking point counts (stored rep when there is no track). Pure
  `domain/util/WeakPointFinder`: 3+ sets and more than half within 15% of the distance, else "film N more" / no clear point /
  scattered. Joint = hips or knees on the "Me" motion at that height, only when every possible shin angle agrees at 55%+;
  bench and sumo get none. Accessories: `assets/weak_point_rules.json` (lift, zones, optional joint). Checked on the
  compiled classes: past the bottom of a squat the hips nearly always win, so the KNEES rule rarely applies. kWh:
  `WorkFormatter.formatKwh`, on totals only (Home tile, week, session summary, active workout header). Tests written, NOT
  run: WeakPointFinderTest (6). versionCode 138, versionName 0.104.0.

- [x] Housekeeping H1 — recording without the marker step (v0.104.1; docs/housekeeping_spec.md; no Room change). Record
  opens the camera straight away (Preview + Video), then trim → tap the plate as before. Removed the colour-marker
  calibration, the live rep session, the lock-on reticle, the high-speed toggle and their tests (about 3,200 lines).
  Gyro recording kept. `Point2D` moved to `ShakeCompensator.kt` (goes in H2). Not tried on a phone, tests not run.
  versionCode 139, versionName 0.104.1.

- [x] Housekeeping H2 — old trackers deleted (v0.104.2; docs/housekeeping_spec.md; no Room change). Gone with their tests:
  the colour, template, TrackerVit and first markerless trackers, `CameraMotion`, `BarPathVideoDecoder`, `RepSegmenter`,
  `ConcentricDetector`, `ShakeCompensator`, `trackRep` and the `vittrack` asset. `BarPathFrameTracker` is now `VideoFrames`
  (size + still frame); `fillGaps` is in `TrackGaps.kt`. Kept: `AnalyzeBarPathUseCase` (replay, share card),
  `ScaleCorrection` (old saved tracks), `GyroTimeline`. Tests not run, same-clip numbers not compared yet.
  versionCode 140, versionName 0.104.2.

- [x] Housekeeping H3 — dead screens and assets (v0.104.3; docs/housekeeping_spec.md; no Room change). Deleted the old
  `screens/visualizer/`, `assets/anatomy` (33 MB), `TelemetryLog`, unused helpers in the playback and replay files (+ tests),
  unused UI pieces (`saiyanGlowBorder`, `scanlineTexture`, `WeightKnobButton`, `SetTypeSheet`) and the Lottie library (the
  `lottie_asset` column stays). Debug APK 107.8 → 73.6 MB. After H2 Orest saw matching numbers but a slightly different
  path; the tracking code is unchanged since v0.104.0, so the tap spot is the likely cause (not confirmed). Tests not run.
  versionCode 141, versionName 0.104.3.

- [x] Housekeeping H4 — split the files over 500 lines + new path colours (v0.104.4; no Room change). Code moved word for word:
  `BarPathCaptureViewModel` → + `BarPathCaptureState`, `BarPathSession` (shared data), `BarPathVideoLoader`, `BarPathPlatePicker`,
  `BarPathResultSaver`, `BarPathResultSharing`; `BarPathCaptureScreen` → + `RecordingStep`, `ScaleStep`, `ResultsStep`;
  `ActiveWorkoutScreen` → + `ExerciseLogCard`, `RestTimerUi`; `PlateHubTracker` → + `HubTracking`. `speedColorArgb` is now
  red (slow) → orange → gold → green (near the rep's peak); display only. Tests not run, not tried on a phone.
  versionCode 142, versionName 0.104.4.

- [x] Housekeeping H5 — APKs out of the repo (docs/housekeeping_spec.md; no app change, no release). 37 old APKs (2 GB) moved
  from the project folder to `C:\Users\User\SaiyanStrong-apks\`; v0.9.0 and v0.9.1 are no longer tracked by git (still in its
  history). Release rule in CLAUDE.md now uses that folder. Still versionCode 142, versionName 0.104.4.

- [x] Measurement M1 — plate scale from the rim's ellipse (v0.105.0; docs/measurement_accuracy_spec.md; no Room change).
  `fitPlateEllipse` finds the outer rim; its LONGEST axis sets the scale. `PlateTiltCalculator`: camera angle + vertical correction,
  carried as `BarPathSample.plateTilt` and saved in the track file (old tracks: none). Over 15° → AMBER. Method checked in Python on
  synthetic plates and one real screenshot; the Kotlin version compiles, tests written but not run, not tried on a phone. Known gaps:
  thick bumpers read too small an angle and up to ~4% too big. versionCode 143, versionName 0.105.0.

- [x] Measurement M2 — exact lift times, sharper peak on fast lifts (v0.106.0; docs/measurement_accuracy_spec.md; no Room change).
  `RepMetricsCalculator.crossingMs` reads lift-off, lift end and lowering start/end between frames. `BarSignal.lightVelocityMs`
  (0.15 s window) feeds peak speed, peak power and the speed chart for lifts under 1.5 s only; slower lifts keep 0.3 s. Peak speed
  is labelled "approx.". Saved results are recalculated on opening, history keeps the old numbers. Tests written, not run; not tried
  on a phone. versionCode 144, versionName 0.106.0.

- [x] Measurement M3 — steadier camera correction (v0.107.0; docs/measurement_accuracy_spec.md; no Room change). Homography first;
  similarity when the background points cover fewer than 3 picture quarters; 5 px retry; ignored strip 2 plates wide (was 3); limits
  grow after rejected frames (max 3×) so tracking can't stay stuck. Debug CSV: `model`, `inlierQuarters`. Order of the models and the
  dropped second pass differ from the spec because a simulation said so. Tests written, not run; not tried on a phone. Known gap: a
  phone that slides can't be fully corrected. versionCode 145, versionName 0.107.0.

- [x] Measurement M4 — 1080p / up to 60 fps recording and filming hints (v0.108.0; docs/measurement_accuracy_spec.md; no Room change).
  `chooseFrameRate` picks 30–60, else 60, else 30; no frame rate if the camera refuses it. `FilmingHints` on the preview: steady
  (`StabilityMonitor`, back from git) and level (`PhoneTilt`: 10° up/down, 3° sideways). Lost plate now also needs 0.16 s. Report file has
  `videoFps`. Tests written, not run; not tried on a phone. Known gap: 60 fps analysis takes up to twice as long.
  versionCode 146, versionName 0.108.0.

- [x] Filming hints say which way (v0.108.1; no Room change): "Turn the phone 5° right ↻", "Point the camera 12° up ↑" (`PhoneTilt.corrections`,
  signed angles). Asked for by Orest after v0.108.0. Tests updated, not run; directions not checked on a phone.
  versionCode 147, versionName 0.108.1.

- [x] Phone lean correction for in-app recordings (v0.109.0; no Room change). `BarPathVideoRecorder` saves gravity (`GravityTimeline`); the
  lean on the tapped frame goes with the mark, the samples (`phoneLean`) and the track file. `PathCorrection` turns the path upright and
  corrects height, in results, CSV and replay numbers; it replaces the outline's vertical estimate. Drawn paths are not turned. Gallery and
  old videos: unchanged. Tests written, not run; direction not checked on a phone. versionCode 148, versionName 0.109.0.

- [x] M5 honest labels (v0.110.0; no Room change). Speed-based 1RM needs 4 loads (`LoadVelocityProfile.MIN_LOADS`), always says "Rough
  estimate" plus the 10–15% line, and an extra warning when R² < 0.8. Weak-point card: "probably", "Worth trying", no study behind it.
  Details: speed loss is the most reliable number (sets of 2+ reps, hidden on Path only). Tests updated, not run.
  versionCode 149, versionName 0.110.0.

- [x] P1 part 1: templates with targets (v0.111.0; **Room v23**: `template_sets`, `template_exercises.note`, `exercises.fixed_max_kg`; all in
  the backup). Save as template keeps kg, reps and set type. A template with targets starts with filled rows and a grey target line
  (`PlannedSet`, rows keyed so each keeps its numbers); templates without targets start as before. No editor and no %/RPE kg yet (part 2).
  Tests written, not run. versionCode 150, versionName 0.111.0.

- [x] P1 part 2: template editor and loads (v0.112.0; Room still v23). `screens/template/` (editor + set sheet: reps, range, "or more", kg / % of
  max / RPE / % of top set, rest, note), opened from Workout → New template / Edit. kg from `TargetWeightCalculator`, rounded to
  `Exercise.weightStepKg`; max from `GetExerciseMaxUseCase` (fixed kg or best e1RM of 90 days), set on the About tab (`ExerciseMaxCard`).
  No max = empty kg cell. Untouched "% of top set" rows follow the logged top set. "Add set" copies the last set, so there is no separate
  duplicate button. Tests written, not run. versionCode 151, versionName 0.112.0.

- [x] P2: workout extras (v0.113.0; Room v24: `superset_group` on `exercise_logs` and `template_exercises`, new `exercise_notes`; all in the
  backup). ⋮ menu: note, move up/down, replace (no logged sets; a fixed kg is dropped), superset with next / remove. Order and links in the
  pure `domain/util/Supersets.kt`, shared with the template editor; workout state and rest rule (`startsRestAfter`) in `ActiveWorkoutUiState.kt`.
  Without a plan, rest always waits for the last exercise of a superset. New rows now wait for last time's numbers before they show.
  No drag to reorder; supersets not shown in history. Tests written, not run. versionCode 152, versionName 0.113.0.

- [x] P3 part 1: programs (v0.114.0; **Room v25**: `programs`, `program_days`, `program_runs`, `program_run_loads`, `sessions.program_day_id`,
  `template_exercises.progression_kg`; all in the backup). `screens/program/`: list, week × day editor, copy week and change (`ProgramPlanner`),
  "Today" card on Home, Workout and Programs. Finishing the day's workout moves on (`MoveProgramUseCase`); History shows "Week 3 · Day 2".
  A stopped run is deleted, a finished one kept. Not yet: "+kg when all reps are done", finished card (part 2). Migration checked against
  the exported schema on a simulated v24 database. Tests written, not run. versionCode 153, versionName 0.114.0.

- [x] P3 part 2: "+kg when all reps are done" and the finished card (v0.115.0; Room still v25). Rule in the pure `domain/util/LoadProgression.kt`,
  applied by `ProgressLoadsUseCase` when a workout is finished: a template's own kg goes up, a program keeps it in `program_run_loads` (per
  exercise, shared by its days). Only fixed kg targets, never warm-ups; a range needs its top. `ProgramResultCard` takes the place of the Today
  card (`ProgramSummary`; closed run id in DataStore). Changing a set later in History doesn't change the kg. Tests written, not run.
  versionCode 154, versionName 0.115.0.

- [x] P4: built-in programs (v0.116.0; Room still v25). 4 programs in `assets/programs/library.json` (a day entry covers several weeks), written
  out by the pure `BuiltInProgramPlanner`; list on the Programs screen, `BuiltInProgramScreen` shows each week. "Use this program" saves an
  editable copy (`built_in_key`). First steps asks for the first kg per lift, the others show the current max. Week 8 of the block has 3 × 3,
  not 4 × 3. No automatic lighter week after missed reps. Tests written, not run. versionCode 155, versionName 0.116.0.

- [x] P5: CSV export (v0.117.0; Room still v25). Settings → Export my data: `sets.csv`, `bodyweight.csv`, `video_reps.csv`, `programs.csv` in one
  zip, written by the pure `TrainingCsv` and shared from cache/shares/; deleted before the next export and at app start (`DataExportWriter`).
  Only the fastest rep of a video is stored, so `video_reps.csv` has one row per video; RED videos have no speed or ROM. No body
  measurements or notes. Tests written, not run. versionCode 156, versionName 0.117.0.

- [x] Fix: "Share card" and "Share recap" crashed (v0.117.1; no Room change). The hidden card sat in a 0 dp box, and `size` obeys the parent, so it
  was 0 × 0 and `toImageBitmap` threw. Now `requiredSize`, plus a check that the card has been drawn. Not checked on a phone.
  versionCode 157, versionName 0.117.1.

- [x] Fix: shared pictures were black (v0.117.2; no Room change). v0.117.1 stopped the crash, but a graphics layer that is never on the screen
  gives an empty picture. `components/ShareCardCapture.kt` (`HiddenShareCard`) now draws the card straight into a bitmap when asked, for
  "Share card" and "Share recap". Checked on an Android 15 emulator, together with: First steps copied and run (2 of 3 sets = same kg, 3 of
  3 = +2.5 kg, next day comes up) and the CSV export. versionCode 158, versionName 0.117.2.

- [x] Fix: lifter taken for camera movement (v0.117.3; no Room change). First full unit test run found it: after two rejected frames the wider
  M3 limits let a match on the lifter through (~90 px off for 3 frames, blank background). `HubTracking` now widens the limits only when the
  match covers 3 of 4 quarters. Also a wrong number in `ResultVideoSupportTest`. All 391 unit tests pass. Known gap: hand-held clips with
  little background may end as "Path only" again; not tried on a real video. versionCode 159, versionName 0.117.3.

- [x] Manga UI spec, prompt 1: the bottom of the video result is clear (v0.118.0; no Room change). Controls sit under the video (next to it
  with the phone on its side): `VideoResultControls.kt` with a scrub bar, Details, Post (rep card for now), Save, Compare, More. Over the
  video only close, label, PR and the numbers box, on the side away from the path (`readoutOnLeft`). Legend, full label and "vs last time"
  are in Details. Turning the phone keeps the place in the video. Known gap: compile check only, not seen on a phone; new unit tests not
  run. versionCode 160, versionName 0.118.0.

- [x] Manga UI spec, prompt 2a: the right plate (v0.119.0; no Room change). The biggest plate the tap is in wins (`plateStack`, centre within 0.45
  of the radius); the confirm screen shows size, tapped point and notes (not found, bigger plate, tap off centre + "Tap again"). `RomCheck`: ROM
  over 25% off = message + "est.". "Fix plate size" (`BarPathScaleFixer`) recalculates from the track and updates a saved analysis in place.
  `runAnalysis` moved to `BarPathAnalyzer`. Outline maths now in video px (4K). Known gaps: not seen on a phone, new unit tests not run; plates
  under 8% of the picture's width (radius) aren't found; plate size isn't saved per analysis. versionCode 161, versionName 0.119.0.

- [x] Manga UI spec, prompt 2: save and post the video with the bar path in it (v0.120.0; no Room change). "Post" opens "Save video"
  (`PostVideoSheet`, `BarPathVideoPosting`): preview, whole clip / one rep, numbers and label on / off (remembered), Save to gallery, Share.
  `PathVideoExporter` = Media3 Transformer with one reused bitmap (`BitmapOverlay`; 1.4.1 has no `CanvasOverlay`). `OverlayPainter` draws the
  player, preview and export; time = cut start + `timeOffsetMs` + exported time (`ClipCut`). Label may take two lines. Known gaps: compile check
  only, no export run on a phone yet; new unit tests not run. versionCode 162, versionName 0.120.0.
- [x] Manga UI spec, prompt 3: theme and parts (v0.121.0; no Room change). `MangaColors` day/night in `Color.kt` (old names redirect to it),
  Dela Gothic One + Zen Kaku fonts, `AlwaysNight` for video screens, bottom bar, rest bar and share cards, `SystemBars`. Everything over a video
  uses the fixed `VideoColors`, so saved videos look the same. New parts: `MangaParts`, `FitText`, `MangaArt`, `MangaMotion`, `Hero`, `poseFor`.
  Settings → Look (`LookSection`, `Appearance` in DataStore): day / night / like phone, moving panels (Settings screen only so far), ドン on a
  logged set. Stage names: Sketch, Ink, Tone, Impact, Red print, Full colour. Known gaps: compile check only, not seen on a phone; new unit tests
  not run; many hand-set 9–13 sp texts stay until prompts 4–9. versionCode 163, versionName 0.121.0.
- [x] Manga UI spec, prompt 3b: hand-cut boxes and three fixes (v0.122.0; no Room change). `cutBox()` in `CutShape.kt` (pure, unit-tested) gives the
  corners, `Modifier.cutBox(seed, …)` draws shadow, line and fill; `SlantShape` is gone. New `MangaTextField`, `MangaSheet`, `dialogBox`, `SetChip`.
  Fixes: `NavGraph` consumes its insets (no empty strip), workout has `imePadding`, Settings values wrap and the label keeps 40%, set chips have a
  box (48 dp high). Left: the video screens (prompt 8), share cards, `PowerLevelBar`, buttons in `LiftSelectorScreen` and
  `BiomechanicsVisualizerScreen`. Known gaps: compile check only, not seen on a phone; new unit tests not run. versionCode 164, versionName 0.122.0.
- [x] Plate tracking spec, T1: the right plate, its centre, the whole last rep (v0.123.0; no Room change). `PlateFinder` (`PlateEdges`, `PlateFrame`,
  light scaling) replaces the Hough circles; `PlateHubTracker` starts at the found centre; `PlateChecker` finds the biggest plate after tracking and
  `PlateCheckStep` shows it on three pictures (tap, remove a tap, drag). `plateWarning`: cut off, covered or unsure → "est.", kept in the track file
  (`unsure`). A rep ends under 0.05 m/s only within 2 cm of its top. "Fix plate size" uses the same pictures. Known gaps: compile check only, never
  run on a phone or a clip; new unit tests and the moved regression test not run; on a stack the movement still comes from the front plate (ROM up to
  about 5% high until T2); a late first tap needs more memory. versionCode 165, versionName 0.123.0.
- [x] Follow the plate's edge (`docs/plate_tracking_spec.md` T2, v0.124.0, branch `tracking`, no database change). `PlateEdgeTracker` + `EdgeFollower` run next to the
  template match in `trackHub`; the whole clip uses the template when the median edge score is under 0.5. Covered plate: waits, asks for a tap after 1.5 s. Later taps
  restart both. `PlateFinder.lineTo` + `PlateLine`: movement from the clearest plate, scale and centre from the biggest. One covered side is fine (`Quarters`); top, bottom or
  both sides missing = warning. The two ways over 3 cm apart in a lift = "est.". Report: ms per frame, edge score, method. Known gaps: compile check only, never run on a phone
  or clip, new tests not run; a covered side is decided on the first tapped frame while tracking; no going backwards from a later tap. versionCode 166, versionName 0.124.0.
- [x] Record with the main camera (`docs/plate_tracking_spec.md` C1, v0.125.0, branch `tracking`, no database change). `mainLenses` (`domain/util/MainLens.kt`, tests written) picks
  the lens; `CameraStarter` tries it fixed, then not fixed, then the default camera, each 1080p up to 60 then 30 fps; 3 s without a picture = next one. Zoom 1.0, stabilisation off.
  Camera screen: whole 16:9 picture, line with the real lens, size and fps, RECORD always on the screen (`RecordingLayout`). Report: `camera` in `analysis.json`; `CameraInUse` replaces
  `focalMm`/`sensorWidthMm`. Extra rule: a lens with a sensor under half as wide as the widest one is no main lens (close-up cameras). Known gaps: compile check only, never run on a
  phone, tests not run; some phones may report the wrong lens. versionCode 167, versionName 0.125.0.
- [x] Show the lowering in squat and bench (`docs/plate_tracking_spec.md` L1, v0.126.0, branch `tracking`, no database change). The first rep's way down decides whether the lowering comes
  before or after the lift (`VideoRepDetector.liftComesFirst`), no longer the first movement in the clip; start and end by height (`RepMetricsCalculator.loweringRange`). Light blue, 2.5 wide,
  under the lift; the dot is always on the bar (`barPosition`), also in Compare. "Down" column with a header row, "Lowering" in the numbers box, which never mixes two reps. "Play this rep",
  scrub bar and saving one rep start at the lowering. Added to the spec: the top is never higher than the rep's own top. Known gaps: compile check only, tests written (`LoweringTest`) but not run;
  a bench ROM under about 22 cm can still count the rack as a rep. versionCode 168, versionName 0.126.0.
- [x] Fixes after the phone test of v0.126.0 (`docs/plate_tracking_spec.md` F1, v0.126.1, branch `tracking`, no database change). Camera: default back camera as in v0.124.0 plus 16:9 and no
  stabilisation; no picture in 3 s or an error = close, then once more with exactly the v0.124.0 code; RECORD waits for the first frame; no picture = message with the reason per try. Corrected after the
  phone check: the black picture was "Sensors off" on Orest's phone (camera error 5), not the app. Camera and deadlift work. Plate check: asks about the size once per clip (`SizeQuestion`), "The line is right",
  tracks again only from 45% of the radius. Lowering never ends below `floorM`; the lift also ends when the bar stays under 0.05 m/s. No "-0"; charts draw one rep at a time.
  Known gaps: new tests not run; the camera line shows the asked fps, not the measured one. versionCode 169, versionName 0.126.1.
- [x] Home, first day and new stage (`docs/manga_ui_spec.md` prompt 4, v0.127.0, branch `manga`, no database change). `PowerPanel` (hero, burst, bubble from `powerBubble`), program card with the
  day's first lift, `HomeTiles`, `StageDrawings` (sheet and onboarding), `NewStageScreen` after leaving a just finished workout (`NewStageUseCase`, `last_shown_stage` in DataStore; first start and a restored
  backup store the stage silently). Onboarding in the same style. Camera error 5 says that the camera is turned off on the phone. Two video fixes: "near the top" is 20% of the way down, at least
  2 cm (`LOWERING_TOP_FRACTION`), so standing still isn't lowering; the lift can be changed before Analyse for a video from Home or an exercise page.
  Known gaps: compile check only, never seen on a screen; new tests (`StageStepsTest`, `LoweringTest`) not run; "Camera access" off usually gives a black picture without an error, so no message.
  versionCode 170, versionName 0.127.0.
- [x] The workout in the manga look, and it can't get lost (`docs/manga_ui_spec.md` prompt 5, v0.128.0, branch `manga`, no database change). Running workout in `workout_draft.json` (`WorkoutDraftFile`: new file,
  then swap; `WorkoutDraftRepository`), finished by `FinishWorkoutUseCase` (session, program and template in one transaction, then the file goes). `RunningWorkoutCard` and the question before another workout. Restyled:
  Workout tab, workout, set rows, picker, RPE sheet, menus, note, rest bar, Undo. 4+ exercises: only the one being done is open (`OpenExercises`). Fixes: RPE, failure and type don't move to the next row; rest by the clock;
  a logged set's kg and reps are saved when the cell loses the cursor; a swipe always deletes the row that was swiped. Known gaps: compile check only, never seen on a screen; new tests (`WorkoutDraftFileTest`,
  `WorkoutDraftRepositoryImplTest`, `UnfinishedWorkoutTest`, `WorkoutDraftMapperTest`, `OpenExercisesTest`, `RowInputsTest`) not run; no PR burst yet (prompt 7).
  versionCode 171, versionName 0.128.0.
- [x] All sets of last time, and rows that fit (`docs/workout_spec.md` G1, v0.129.0, branch `manga`, no database change). A tap on the red tick makes a set an open row again; a skipped rest has Undo for 10 s; rest lines
  between the open rows with an own time per set (`RestLineUi`, `WorkoutRest`). Every open row is an `OpenRow` with its own key, also in the draft. "Repeat last workout" and "Do it again" (History) bring all sets, "Same as last
  time" fills one exercise (`RepeatOf`, `withLastTime`). "Previous" matches warm-ups with warm-ups (`matchPrevious`). Chips only on the next set, the last ticked one and a tapped row, else a short line (`rowSummary`).
  Fixes: numbers typed in a lower empty row stay when a row above is ticked; 101.25 kg is no longer logged as 101.3. Known gaps: compile check only, not tested yet; new tests (`UntickTest`, `WorkoutRestTest`,
  `RepeatTest`, `OpenRowsTest`) not run; the rest still stops being exact with the phone locked (G2). versionCode 172, versionName 0.129.0.
- [x] Warm-up sets (`docs/workout_spec.md` G4, v0.130.0, branch `manga`, no database change; built before G2 and G3). `WarmupPlanner` calculates them, `WarmupSheet` / `WarmupBars` / `MangaSlider` show them, `WarmupRows` puts
  them above the work sets with Undo. The work set decides the rounding (spec corrected). The start comes from `ExerciseMechanics.warmupFrom` (JSON field `warmupStart` on 14 lifts). Remembered per exercise as JSON in the app
  settings (`warmup_settings`) and in the backup. Also: a ticked warm-up no longer changes the work set below it; in a superset warm-ups and work sets count their own rounds; "Same as last time" keeps added warm-ups.
  Known gaps: compile check only, not tested yet; new tests (`WarmupPlannerTest`, `WarmupRowsTest`, `WarmupSettingsMapperTest`) not run; warm-ups don't follow when the work kg changes later; without marked
  warm-ups last time "Previous" next to the work sets can be empty. versionCode 173, versionName 0.130.0.
- [x] Rest that keeps running, and one bar at the bottom (`docs/workout_spec.md` G2, v0.131.0, branch `manga`, no database change). `RestTimerController` (`util/rest/`) replaces `WorkoutRest`; `RestService` (foreground, `health`) with a
  wake lock whose limit starts again with every new end; notification with −30 s, +30 s, Skip and "GO!"; the app vibrates by itself, like an alarm (a notification can't on silent), with a switch in Settings, not while the camera records.
  `WorkoutBar` shows the rest and `barContent` (`NextSet.kt`): next set, next exercise, all done; Undo after a tick in the bar (`TickedSet`); Finish in the bar always asks. `DraftRest` got `totalSec` and `next`. `WorkoutVideoLinks` moved out
  of the view model. Known gaps: compile check only, not tested yet; new tests (`RestTimerControllerTest`, `NextSetTest`, additions in `UntickTest`, `WorkoutDraftMapperTest`) not run; Samsung may still stop the app; Play needs a
  form for the service. The film button in the bar comes with G3. versionCode 174, versionName 0.131.0.
- [x] Film the next set from the bar (`docs/workout_spec.md` G3, v0.132.0, branch `manga`, no database change). Film button in `WorkoutBar` for lifts with `canFilm`; STOP ticks the row through `ActiveWorkoutViewModel.onFilmed`, set and rest
  count from the tap (`SetTicker`, shared by row, bar and camera; route argument `rowKey`, `BarPathNav.kt`). Back asks while recording and until the result is saved (`backAnswer` in `Filming.kt`); `RestStrip` on the video screens. Fixes: a
  track left halfway no longer opens for another set; screen stays on and doesn't rotate while recording; no gong while recording; recordings in `cache/bar_path` are deleted after saving, throwing away and at app start (`RecordingCache`).
  Known gaps: compile check only, works on his phone (2026-12-25); new tests (`SetTickerTest`, `FilmingTest`) not run; no gallery import for a set that isn't ticked. versionCode 175, versionName 0.132.0.
- [x] Chart button and workout menu (`docs/workout_spec.md` G5, v0.133.0, branch `manga`, no database change). `ProgressSheet` (chart button above the ⋮ of an open exercise; same maths as the exercise page in `ExerciseProgress.kt`); `LiftPicture`
  gives its corner buttons their own space. `WorkoutTitle` (`WorkoutMenu.kt`): name, note, start time, throw away; "Do it again" takes the old name. `WorkoutTimeDialog` and `WorkoutTimes` (limits); start and end also on the finished workout
  (`StartAndEnd`, `ChangeWorkoutTimesUseCase`). `startedMs` stays the workout's identity, `pickedStartMs` is what the user sees, `finishDateMs` is written to the file before the database (`finishOnce`). Name and note of a finished
  workout are saved while typing and on Back. Breaks from before the start don't count; the program card compares the end of a workout. Known gaps: compile check only, not fully tested yet; new tests (`WorkoutTimesTest`,
  `ExerciseProgressTest`, additions in `UnfinishedWorkoutTest`, `ProgramSummaryTest`, the draft tests) not run; a break of 3+ hours in the workout makes its end on the finished page too early; the day can't be changed.
  versionCode 176, versionName 0.133.0.
- [x] Sign-in fix, ring bell, big GO!, New video (v0.134.0, branch `manga`, no database change). `.github/workflows/release.yml` is gone: it replaced the release APK with one without `local.properties` (v0.133.0's was checked: Supabase url, anon
  key and Google client id all empty). `scripts/check_apk_config.py` stops such a release. `RestTimerSoundPlayer.playBell` plays `res/raw/rest_bell.wav` (MIT, `docs/licences/MIT-BoxingClock.txt`) with ducking audio focus. `GoFlash` in `NavGraph`: three
  frames, 1 s, once per rest, only within 0.5 s of the end. Videos without a set: `standaloneBackAnswer`, `onStepBack`, `onNewVideo`; `BarPathAnalyzer.cancel` and `updateFor` keep old numbers off the next video. Set videos and saved analyses unchanged.
  Known gaps: compile check only, never seen on a screen; new tests (`WavSoundTest`, `GoFlashTest`, additions in `FilmingTest`) not run; an open sheet or dialog stays in front of GO!. versionCode 177, versionName 0.134.0.
- [x] Drawing instead of photos on the exercise page (v0.135.0, branch `manga`, no database change). The About tab starts with `ExercisePicture`: `LiftPicture` with `poseFor(exercise)` and the name, as on top of an exercise in the workout. No image comes
  from the internet any more: `FlipBookImage` and `imageUrls` are gone, `cache/image_cache` is deleted at app start. The numbered instructions stay (`SaiyanType.Body`), their text still comes once from free-exercise-db. Coil stays: `AnalysisThumbnail` shows
  the saved video thumbnails with it. Known gaps: compile check only, never seen on a screen; an exercise that fits no pose gets the plate. versionCode 178, versionName 0.135.0.
- [x] Every exercise has its own picture (`docs/exercise_drawings_spec.md`, v0.136.0, branch `manga`, no database change). 100 drawings with start and finish in `assets/exercise_drawings.json`, read once by `ExerciseDrawingRepository`, given to all screens by
  `MainActivity` (`LocalExerciseArt`). `ExerciseArtBook` keeps the parsed paths, `ExercisePicture` draws one, `StartAndFinish` both on the exercise page. `LiftArt` = exercise id + the old pose as reserve. New colour `machine` (boards, not `muted`).
  Also on Home's three best lifts. History still has no pictures (prompt 7). Known gaps: compile check only, never seen on a screen; `ExerciseDrawingsTest` not run; previews show only the speed lines. versionCode 179, versionName 0.136.0.
- [x] Templates and programs in the manga look (`docs/manga_ui_spec.md` prompt 6, v0.137.0, branch `manga`, no database change). Program page = contents: `WeekLine` with a box per day (`ProgramWeeks.kt`, also on the built-in page), open weeks, today's card, ⋮ menu.
  `ProgramDays` (pure) decides done / skipped / today from the workouts of this run only. `Program.MAX_WEEKS` 20 → 52; `WorkingDialog` while a program is made, changed or deleted, one job at a time. Template editor: `EditorExercisePanel` / `ClosedEditorExercise`.
  Unsaved text, open exercises and the open set survive the app being closed in the background (`EditorDraft` in the saved state). Known gaps: compile check only, never seen on a screen; `ProgramDaysTest`, `SetLinesTest`, `EditorDraftTest` not run;
  time to make 52 × 7 days not measured; dashed boxes for empty days only while the program runs. versionCode 180, versionName 0.137.0.
- [x] Horsepower for sets with a video (v0.138.0, branch `manga`, no database change). 1 hp = 735.5 W, from the stored average power of the fastest rep; `PowerFormatter` is the only formatter for hp and watts. `SetPower.kt` holds the rule (est., hidden,
  weight changed after the video). Shown in Details (`HorsepowerBox`), the numbers box over the video (also saved and posted), workout rows, finished workout, exercise History and Records tabs, workout share card and rep card. `VideoAnalysisSummary` now carries
  confidence, kg and power. Fixed too: the speed icon on a finished set follows the confidence rules. The numbers box takes at most 60% of the picture's width and stays above its bottom edge (`numbersBoxScale`), so at 150% its text is smaller than before.
  Known gaps: compile check only, never seen on a screen; box sizes calculated from the font, not looked at; `PowerFormatterTest`, `SetPowerTest` and additions in `SetResultOverlayTest`, `RepeatTest` not run. versionCode 181, versionName 0.138.0.
- [x] The numbers box on the video runs live (v0.138.1, branch `manga`, no database change). All rows are there from the start ("—" until known; Lowering only if a rep has one, power only with a weight), so the box keeps its size.
  `readoutAt` (`SetResultOverlay.kt`) works everything out from the time and the rep's stored series: average and average power = the final one × (done so far ÷ done at the end), so they end on it; peak and ROM = the highest so far, limited to the final one.
  A rep starts with its first movement. The average can be higher than the final one on the way (a bar that slows at the top); that's real, so it isn't limited. Speed and Height now come from the same rep as the other rows when two series overlap.
  The lowering has two decimals, as in Details, also in the list of reps. Known gaps: compile check only, never seen on a screen; new tests in `SetResultOverlayTest` compile but were not run; a rep saved without its series shows "—" until it's finished.
  Phone test of v0.137.0 and v0.138.0: good (2026-12-25). versionCode 182, versionName 0.138.1.
- [x] Finished workout, PR page and share cards in the manga look (`docs/manga_ui_spec.md` prompt 7, first of two releases, v0.139.0, branch `manga`, no database change). `ChapterPanels` (one panel per exercise, red with a PR, chapter number, next program day), closed rows for the sets,
  `PrPage` once right after finishing (remembered in the saved state), `ShareCardPage` for the workout and PR card. One PR rule (`LiftBests`, `SessionPrs`), also for the count in History; always worked out again from the sets, so changes follow. On red: `RedLifter`, machine white with a black line (grey had too little contrast).
  Typed kg or reps are now saved when the cell loses focus, because closing a row would lose them. Known gaps: compile check only, never seen on a screen; `SessionPrsTest` not run; a first single that is lighter in estimated 1RM than an older set of 5 isn't a PR, as in the video badge;
  the PR badge on a video is still the one from when it was saved. versionCode 183, versionName 0.139.0.
- [x] History, exercises and recap card in the manga look, two kinds of PR (`docs/manga_ui_spec.md` prompt 7, second release, v0.140.0, branch `manga`, no database change). `PersonalRecord.prOf`: "1RM PR" (heavier single than any earlier set) and "Rep PR", at most one of each per exercise and workout (`SessionPrs`);
  a better estimate alone is only small text. A set also has to beat the earlier sets of its own workout. Typed kg and reps in a finished workout are saved before every button, Back and when the app goes to the background.
  History: `MonthShelf` (tap = jump), chapters, `CardPicture` (made once at half the memory, then copied; at most 32 kept). The whole exercise page scrolls (`ExerciseTabs`, `chartItems`), Records has the real "1RM" next to "Estimated 1RM", the table is no longer cut off at 10 reps and leaves out warm-ups. `RecapCard`.
  Known gaps: compile check only, never seen on a screen, scrolling not measured; `PersonalRecordTest`, `SessionPrsTest`, `HistoryItemsTest`, `RepRecordsTest` not run; a light set not marked as warm-up can be a Rep PR; the small thumbnail of a video still says "PR"; estimated 1RM and max weight still count warm-ups.
  versionCode 184, versionName 0.140.0.
- [x] Change the exercise of an analysed video (v0.141.0, branch `manga`, no database change). Before saving: the name on the plate screen and on the result is a button (`BarPathLiftChanger`, `BarPathAnalyzer.onExerciseChanged`: numbers stay, confidence, PR, last time and speed loss target are new).
  After saving: More, "Change exercise" (`ChangeSetExerciseUseCase`, `SessionRepository.moveSets`, pure `ExerciseMove`): sets, videos and numbers move in one transaction, PR badge and Measured/Estimated are worked out again from the saved track (`VideoMeasurer`), style by reps. Asks "Only this set" / "All N sets". One line says what happened.
  A new video for a set from History can't be made anywhere in the app, so that line of the plan wasn't built. A video of the running workout: only after the workout.
  Known gaps: compile check only, never seen on a screen; `ExerciseMoveTest`, `MovedTextTest` not run, the database part has no test; kg added by a template or program stay (the line says where to look); PR badges of other videos stay as saved.
  versionCode 185, versionName 0.141.0.
- [x] Video flow up to the result in the manga look (`docs/manga_ui_spec.md` prompt 8, first of two releases, v0.142.0, branch `manga`, no database change): record, trim, tap the plate, plate check, fix plate size, analysing, errors. Tracking and numbers not touched.
  `VideoParts.kt`: `VideoStepLayout` (main button always visible, everything next to the picture with the phone on its side), `ScrubLine`, `WarningBox`, `pictureFrame`. Trim: `TrimStrip`, one strip with two red handles instead of strip and slider; back arrow. Plate line red with a dark edge and white dots, white while analysing.
  While the frames are counted the status says "Following the bar"; "Checking the plate and its size…" comes after that.
  Known gaps: compile check only, never seen on a screen; `TrimStripTest` not run; analysis speed not measured; result, More, Details, replay, save video, compare and rep card still have the old look (release 2, plan in `docs/plan_now.md`).
  versionCode 186, versionName 0.142.0.
- [x] The result of a video in the manga look (`docs/manga_ui_spec.md` prompt 8, second release, v0.143.0, branch `manga`, no database change): result, More, Details, replay, save video, compare, rep card. `OverlayPainter` and all numbers not touched.
  Details (`ResultDetails`, `RepRows`, was `ResultsStep`) follows the tapped rep, also horsepower ("Rep 2, your best rep"); every number once. Charts (`HeightVelocityCharts`, pure `ChartMath`): one rep or "All reps", a shape per point with its words. Only the moving line and the scrub bar follow the video.
  Fixed: Replay of a saved, trimmed clip started its path too late (`timeOffsetMs`). The rep card (`RepCard`, made on the screen, was `RepCardGenerator`) is light and has the date of the saved video, not today's.
  Known gaps: compile check only, never seen on a screen; `ResultDetailsTest` not run; smooth playing with Details, Replay and Compare not measured; the rep card always shows the best rep, not the tapped one.
  versionCode 187, versionName 0.143.0.
- [x] Three fixes for the result of a video (v0.143.1, branch `manga`, no database change). A video wider than high has a low strip with the numbers over the full width instead of the box (`NumbersStrip.kt`, `StripPainter`): with the label at most a quarter of the height, at the bottom when the path would go behind it
  (`stripAtBottom`, once per video, also counts a moving phone), Peak and then Down left out when it doesn't fit. Its label is on one line and it ignores the phone's text size, so screen and saved video are the same; the close button stands above such a video. High and square videos not touched.
  Replay and the rep card draw `metrics.stickingPoint` (`stickingFrameIndex`) instead of the slowest frame, and nothing without one (the rep card then has one number box less). The rep card is of the rep chosen in Details, with "Rep 3" when the set has more.
  Known gaps: compile check only, never seen on a screen; `NumbersStripTest` not run; a path that goes from the top to the bottom of the picture still gets behind the strip at the bottom; the small numbers box in Replay is as before.
  versionCode 188, versionName 0.143.1.
- [x] The screens used most in the manga look (`docs/manga_ui_spec.md` prompt 9, first of two releases, v0.144.0, branch `manga`, no database change): Settings, body measurements, range of motion list, week, recaps, one recap, bodyweight sheet, cards on the exercise page, set rows of a finished workout, superset mark. Only the look; no ViewModel changed.
  Settings is split: `TrainingSection`, `AccountSection`, `AppSection`, `SettingsParts`. New shared parts: `ValueRow`, `RowLine` (`SaiyanKit.kt`), `ScreenPreviews` (day, night, 150%, small phone). "Restore" and "Revoke" have the dashed delete button, "Cancel" is solid. Version once, the rest under "Technical details".
  A recap's top panel is red only with a PR; best 1RM with one decimal. The bodyweight sheet says "Enter 20 to 400 kg." instead of doing nothing.
  Known gaps: compile check only, never seen on a screen; `RecapFormatTest`, `BodyWeightInputTest` not run; body mechanics, coach, crash screen and the old colour names come in v0.145.0 (plan in `docs/plan_now.md`).
  versionCode 189, versionName 0.144.0.
- [x] The rest of the app in the manga look, and cleaning up (`docs/manga_ui_spec.md` prompt 9, second release, v0.145.0, branch `manga`, no database change): body mechanics, coach, crash screen, notification icon. No ViewModel changed how it works; the stickman, its movement and all numbers not touched.
  `StickmanLayout` (picture left, text right with the phone on its side, there in a square), `RepSlider` with names at 14 sp on as many lines as they need (`placeTickNames`), dots for the unsure part of the joint bar, back arrow on "Pick a lift". `MangaSlider` also takes a range.
  Coach: both prices solid black, Revoke has the dashed button and still asks. Crash screen: straight boxes, no shared parts. Recap and rest notifications: dumbbell, red.
  Gone: 16 old colour names, `LocalSaiyanAccent`, 4 old shapes, `ScouterGauge.kt`, `PowerLevelBar.kt`, `currentVersionCode`, `onBack` of Settings, one colour, two imports. Bangers and Chakra Petch stay for videos.
  Known gaps: compile check only, never seen on a screen; `TickNamesTest` not run; coach screens never seen with real athletes. Old and not changed: "Bottom" at the end of the slider in Custom proportions is really standing again, and a tap on the stickman itself doesn't choose a body.
  versionCode 190, versionName 0.145.0.
- [x] Own number pad (`docs/workout_spec.md` G6, v0.146.0, branch `manga`, no database change) for kg and reps in the workout and in a finished workout: `PadNumber` (what a key does), `NumberPad` (`PadState`, `NumberPadLayout`), `PadCell` (`NumberCell` picks the pad or `SetCell`). Settings → Training → "Number pad: SaiyanStrong / Phone" (`own_number_pad`, on by default). The pad's cells show 101.25 in full; with "Phone" they round as before.
  Typed numbers don't get lost, with both keyboards: `TypedSets` keeps those of ticked sets until they're saved (leaving the cell, another exercise, the ⋮ menu, Finish, the app in the background), and the draft is written at once. Finish asks about rows the user typed in; one question together with an open video.
  Body mechanics: a tap on the stickman chooses the body; Custom proportions has the names of the squat under its slider (`phaseTicks`).
  Changed against the plan: the right side of the pad is wider than on the board, so − and + are 56 dp; `SetInputCell`, `WorkoutChanges` (code moved out of the ViewModel, which was at its 500 lines) also changed.
  Known gaps: compile check only, never seen on a screen; `PadNumberTest`, `NumberPadTest`, `TypedSetsTest`, `PhaseTicksTest` and the new `RowInputsTest` case not run; TalkBack, a real keyboard and a small phone on its side are guesses until tried.
  versionCode 191, versionName 0.146.0.
- [x] Clearer switches (v0.146.1, branch `manga`, no database change). `MangaSwitch` (in `SwitchRow`, so every switch): on = filled red, big white block on the right with a ✓; off = no fill, thin grey line, small grey block on the left; can't be used now = the same, paler.
  The block slides in 150 ms, at once with "Moving panels" off. Same size and tap area as before. The rule about red in `CLAUDE.md` and `docs/manga_ui_spec.md` has the switch now. `SwitchesPreview`: on, off, both disabled, day, night, 150%.
  Known gaps: compile check only, never seen on a screen.
  versionCode 192, versionName 0.146.1.
- [x] Film now, analyse later (`docs/workout_spec.md` G7, v0.147.0, branch `manga`). **Room 26**: one new table `pending_clips`, nothing else changed; checked on the PC with a filled v25 database, also stopped halfway. After STOP: Later (red), Analyse now, Throw away. The video is in `noBackupFilesDir/pending_clips` with a small file (`ClipInfo`) before you choose.
  Chip "▶ Analyse" in the workout and the finished workout, "2 to analyse" in History, a line with a list on Home, "Next video" after Save. Date, "vs last time" and usual ROM go by the time of filming. Not enough space = nothing is saved, the clip stays. Only `PendingClipRepository.delete` deletes a clip, after its analysis is saved or after a yes.
  Different from the plan: an unticked row says "Video to analyse: tick the set first" (no button); one video on Home opens at once only when it has a set and isn't older than 14 days, else the list (the only place to delete it); clips without a set are also linked again at Finish and at the start of the app; if the set can't be found at STOP the video goes straight to "Analyse now".
  Also: `ActiveWorkoutViewModel` saves through `currentDraft()`; a clip whose small file can't be read is in the list as "Exercise not known".
  Known gaps: compile check only, never seen on a screen; `WorkoutChangesTest`, `ClipRulesTest`, `ClipRelinkTest`, `ClipInfoTest`, `ClipPathTest`, `FinishQuestionTest` and the new cases in `WorkoutDraftFileTest` and `FilmingTest` not run; analysing for a set from History was never used before.
  versionCode 193, versionName 0.147.0.
- [x] New name ZUDON, new icon, drop sound (v0.149.0, branch `manga`, no database change). Name in the app, cards, shared files, gallery folder `Movies/ZUDON`, privacy policy, store listing, checkout pages, `vbt-summary` (not deployed). Icon with a monochrome layer, paper colour behind it at the start, new first intro page (on its side the intro buttons now stand on the right, on all its pages).
  Drop: `OneDrop` (pure: one drop, and which one), `DropPlayer`, `WavPlayer` (playing code of the rest bell, moved; new: exact moment of the hit from the audio timestamp, fade-out). Setting "Drop sound" (`drop_sound_enabled`, on).
  Old name left on purpose, because the update, login, data or payments need it: applicationId, package, `saiyanstrong.db`, FileProvider authority, rest action names, GitHub address (updates, checkout, issues), User-Agent, signing files, release APK and `cache/updates` file name, Paddle product and key names in comments of `supabase/`; also in Settings → Technical details (package, update address).
  Left because nobody reads it: class, theme and Gradle project names (`SaiyanStage`, `Theme.SaiyanStrong`, ...), wake lock tag, comments, old migrations; `"saiyanstrong-"` in `SaiyanStrongApp` deletes old shared files. `store/LISTING.md` still says "Saiyan stage" and "Saiyan evolution" (the old stages, not the app's name): needs a new text before the Play Store.
  Known gaps: compile check only, never seen or heard on a phone; `OneDropTest` not run; the exact vibration depends on the phone's audio timestamp. versionCode 195, versionName 0.149.0 (0.148.0 was only the signing scripts, never released). Released with the old key, like every version before; the new key isn't made yet.
- [x] Ready for other people (`docs/release_spec.md` R1 to R5, v0.150.0, branch `manga`, no database change). R1: release build instead of the debug build (not debuggable, R8 off, old key), 77.2 → 67.0 MB; `ZUDON-v0.150.0.apk`. R2: "Delete account and cloud data" (`DeleteAccountUseCase`, function `delete-account`), hidden with `ACCOUNT_DELETION_READY = false`, not deployed: `docs/deploy_delete_account.md`. R3: policy checked against the code, `docs/privacy.html`, `docs/delete-account.html`, row in Settings → Data and app. R4: new `store/LISTING.md`. R5: `main` = `manga`, the pages are online.
  Decided without Orest: "subscription running" = active, or an end date is still there (past due); a cancelled one blocks until the paid time is over. The function also deletes the user's rows in `entitlement_reconcile_flags`, so no migration 0006 (as far as the repo knows). The deletion goes on when he leaves Settings; after an error a planned auto-backup isn't planned again until the next workout (the account may be gone).
  Store text: "Every set starts with the kg and reps of last time" instead of "Your last sets are filled in already". The policy says a linked coach's access includes bodyweight and body measurements (it's the whole backup file). The checkout pages keep their old dark and orange look, and the two new pages match them.
  Found, not changed: messages of failed cloud calls ("Back up now", coach screens) can show the request headers with the sign-in token (`docs/privacy_audit.md`, gap 5); `playRelease` is signed with the GitHub key (`signingReport` says config `release`): the build type's key wins over the flavor's. Must be fixed before the first Play upload (`docs/PLAY_STORE.md`).
  Known gaps: compile check only, never seen on a phone, the release build too; `AccountDeletionTest` not run; the server function never ran (only its syntax was checked); contact in the policy is only the public Issues page.
  versionCode 196, versionName 0.150.0.
- [x] Safety fix and the new name everywhere (v0.151.0, branch `manga`, no database change). Gap 5 of the privacy audit: every Supabase call goes through `cloudCall`, which replaces the real error (the sign-in token can be in it); screens show `userText`: our own text, "No internet connection", or the text of the action. Also closed: supabase-kt's own log is off, and a failed sign-out no longer crashes (the crash screen showed the message). Unit test `CloudCallTest`, not run.
  GitHub repo renamed to `TheMammoth/ZUDON`; the old update address leads on (checked without sign-in, also with `HttpURLConnection`). GitHub Pages is at `https://themammoth.github.io/ZUDON/`; the old pages are 404, so "Privacy policy" and the checkout of v0.150.0 and older don't open. Project name, User-Agent, downloaded APK, `ZUDON-signed.apk`, comments and specs changed.
  Decided without Orest: signing out always works on this phone, also without internet or with a server error; a connection that breaks or takes too long counts as "no internet"; Google sign-in errors name the internet in one general text, because Google doesn't tell it apart safely.
  Old name left: everything in the list of `CLAUDE.md`, `Theme.SaiyanStrong`, the wake lock tag (timer), comments in `supabase/`, `CN=` in the key script, the file name `docs/saiyanstrong_spyke_features_prompts.md` (old entries here name it), the folder `C:\Users\User\SaiyanStrong-apks`.
  Known gaps: compile check only, never seen on a phone. versionCode 197, versionName 0.151.0.
- [x] A backup that can be moved (`docs/new_app_spec.md` N1, v0.152.0, branch `manga`, no database change). The app looks in the cloud after signing in, when Settings opens and before every upload (`BackupRepositoryImpl`, pure rule `BackupRules`). "None" only when the server says the file isn't there **and** the user's folder is empty, both with a valid sign-in: without one the server says "not found" too. A backup of another install is never replaced without a yes, and the yes counts only for the backup whose date was shown. New: window "We found your backup" (`RestoreOffer`), all settings in the backup (`SettingsDto`), saved numbers of an analysis without its video, numbers in Technical details, `COACH_PURCHASE_READY = false`.
  Decided without Orest: the time of an upload is remembered before it starts, so one that arrives without an answer is still ours; a file whose start can't be read counts as another install's, "an unknown date"; "Last backup: …" under the e-mail address is gone, the date stands under "Restore from backup"; without the video only the best rep is shown, because only that one is saved; the window "Free limit reached" has no "Upgrade" while coach mode can't be bought; a closed "Program finished" card stays closed after a restore.
  Not in the backup: videos, their pictures and tracks (too big, stay on the phone); videos not analysed yet (`pending_clips`) and a running workout (`workout_draft.json`), both only make sense on this phone; coach summaries (texts from the server, can be asked for again) and coach links (on the server); the 150 exercises themselves (part of the app); of this install only: tips and questions already seen, the put-off update, the last stage and recaps shown, the time of the last backup. A rest time set for one exercise on this phone stays when the backup has none for it (as before).
  Known gaps: compile check only, never seen on a phone, and the cloud check never ran with a real account; `BackupRulesTest`, `BackupFormatTest` not run. Android's own backup (`allowBackup`) can copy the time of the last backup to a new phone, together with the data of that time. versionCode 198, versionName 0.152.0.
- [x] The new app `com.zudon.app` (`docs/new_app_spec.md` N2, branch `zudon`, not released, no database change). Package, id, classes (`Saiyan…` → `Zudon…`), themes, `zudon.db`, wake lock and rest actions renamed; `FILE_PROVIDER_AUTHORITY` in one place; stages are `SKETCH … FULL_COLOUR` (never were in the backup). `BackupFormatTest` reads a backup of v0.152.0. The two clean-ups of files of the old app are gone. Checked in the debug APK: no old name in manifest, code or assets, no shared authority, permission or task, so it installs next to the old app.
  Old name left (`git grep -i saiyan`, lines): this file 63 + these entries, old specs and `new_app_spec.md` 18 and one file name, `CLAUDE.md` 8, Supabase 10, the backup test 2, `.gitignore` 2 (protects the old key folder).
  Decided without Orest: prefix `Zudon` instead of none; name and icon of the app are the same as the old one's (the look stays), so on his phone only Technical details tells them apart. versionCode 199, versionName 0.153.0. Known gaps: compile check only, tests not run, never on a phone.
- [x] The key of the new app (`docs/new_app_spec.md` N3, branch `zudon`). `make_signing_key.ps1` rewritten (`%USERPROFILE%\zudon-keys`), not run. Gradle signs `githubRelease` with it, `playRelease` with an upload key of its own; without its key a release build stops before it compiles (tried for both). `sign_release.ps1`, the lineage and `app/saiyanstrong.keystore` are gone from this branch. New: `scripts/check_release_apk.ps1`, `docs/new_key_steps.md`.
  Decided without Orest: debug builds use Android's debug key, so Google sign-in doesn't work in them. Known gaps: signing with the key and "signed with the new key: ok" can't be tried before the key exists; the check does refuse v0.152.0 and a debug APK.
- [x] First release of the new app (`docs/new_app_spec.md` N5, v0.153.0, no database change). `ZUDON-v0.153.0.apk`, signed with the new key (SHA-1 `96:53:E8:D1:…:50:9E`), all points of `check_release_apk.ps1` ok, same SDK and permissions as v0.152.0, no shared authority, permission, task or process with the old app. The file online has the same SHA-256; the old address `SaiyanStrong2` leads to it.
  `manga` had one commit that `zudon` didn't have (the same change was already in the moved file): joined with a normal merge. After that `manga` and `main` went to `zudon`, fast-forward only. Work goes on in `main`. `docs/opening_and_1rm_spec.md` is in the repo.
  Found: after building the old app in the same folder, the new one doesn't build ("Could not find class file for com.saiyanstrong…"): `.\gradlew :app:clean` first.
  Known gaps: compile check only, tests not run, never on a phone; Google sign-in with the new key and the move itself (N6) are Orest's test. versionCode 199, versionName 0.153.0.
- [x] The move to the new app (`docs/new_app_spec.md` N6, 2026-12-27, no code). Orest moved to `com.zudon.app` v0.153.0 and uninstalled the old app. He didn't name single points of the checklist; he had no workouts, so a restore with workouts in it is still not proven.
- [x] 1RM next to each exercise (`docs/opening_and_1rm_spec.md` O1, v0.154.0, no database change). "1RM ~182.5 kg, today ~176" under the name in the workout, bold with ▲ when better. `GetWorkoutMaxesUseCase` asks the unchanged `GetExerciseMaxUseCase` and finds the set behind the number (`OneRmSets`, which also has "today"); `WorkoutMaxViewModel` reads the history again only when the workout's exercises change. A tap opens the progress sheet, with one line about where the number comes from.
  Decided without Orest: one decimal, like "Max for %" on the exercise page; closed exercises have the line too (a tap opens the exercise there); an exercise without an earlier number shows "1RM today ~100 kg" without ▲; ▲ compares with the number shown, also with a typed max; an exercise not in `exercise_mechanics.json` shows nothing.
  Left out: the 1RM in the list where an exercise is picked. It can't be read in one go without a second query with the same rule.
  Known gaps: compile check only, never seen on a phone; `OneRmSetsTest` and `OneRmLineTest` not run; the limit of 10 reps stands in `OneRmSets` and in `GetExerciseMaxUseCase`, change both. versionCode 200, versionName 0.154.0.
- [x] The opening before a recap (`docs/opening_and_1rm_spec.md` O2, v0.155.0, no database change). The model is `docs/opening/preview.html`. `OpeningInputs` / `OpeningPlanner` / `OpeningTiming` (pure) say what and when, `OpeningPainter.draw(canvas, seconds)` draws it (O3 can use it), `OpeningSound` mixes pages and drop into one sound; the picture follows the speaker, one vibration at the hit. Plays the first time a finished week or month is opened, then "Play the opening". Switch "Sound in the opening" (in the backup); seen openings aren't, and a restore marks the old ones as seen. Settings → Data and app → "Show me an example".
  Decided without Orest: one red page (the best PR, by the recap's rule), as in the preview; without a PR the sound of the red page starts the wall. More exercises than there is time for: those with the most sets fly past, the rest is on the wall. Few exercises: more sets come more often, and repeats are close-ups. Words: a day (month: a week) and its best set. Taller panels on tall phones; on its side wide panels and ZUDON on one line. The number ends on the exact kg (the preview rounds to 100); only bodyweight = the number of sets. "Sound words on screen" off = no ズドン, ガン, ドン.
  Also: moving panels off = the last picture for 2 s, without sound; too slow (over 1 s) doesn't count as seen; on the phone already = no sound; the big pictures of a month are a bit less sharp (48 MB at most).
  Known gaps: compile check only. It never ran, not even on an emulator, so the look, the smoothness and the time to get ready are not known; `OpeningPlannerTest`, `OpeningSoundTest`, `OpeningLayoutTest` not run. versionCode 201, versionName 0.155.0.
- [x] Eight power levels (`docs/power_levels_spec.md`, v0.156.0, no database change). Human to Cosmic in place of the six stages; the limits stand only in `PowerLevel.kt`. The model is `docs/levels/preview.html`, its drawing code is in `LevelBrush` / `LevelPainter` / `LevelWorlds`; `LevelHero` draws a picture once per size and keeps it (32 MB at most). Drawings of exercises, Look and the blank workout: `Hero` with its own `HeroStyle`, unchanged. New page `LevelsScreen` (Power, the line below it or "?" on Home; "All levels" on the new-level page): dates and pace from `LevelHistory`, nothing saved. "Power Level" is "Power", also in the privacy policy.
  Decided without Orest: power is written with spaces everywhere (1 000 000), as in the preview; the share card shows the small body next to the level's name (the hero wasn't on it before); no speed lines behind Human and Peak human on Home any more; a level to come has the preview's colour (Superhuman grey, Mythic blue); the line under the hero has the bar next to the name and the text below, because the names are longer; dot in videos: Titan red, Mythic gold, Planetary and Cosmic silver, the others as before.
  Known gaps: compile check only, nobody has seen it run, so the look of the ported drawings, the time to draw them the first time and the page itself are not checked; `LevelHistoryTest`, `CalculatePowerLevelUseCaseTest`, `StageStepsTest`, `RecapCalculatorTest`, `VideoColorsTest` compiled, not run. versionCode 202, versionName 0.156.0.
- [x] Levels in colour, animals, tape drawings (`docs/levels_animals_tape_spec.md`, v0.157.0, no database change). The model is `docs/fixes/preview.html`. Levels to come show their real body with a lock before the limit; the dark outline is gone. Bug "plates and feet cut off": the row was high enough, but the hand-cut frame lies over the picture and takes up to about 8 dp per side, and he left only 3 dp above the plates and about 1 dp under the feet. A framed `LevelHero` now keeps `FrameRoom` (10 dp), the background still reaches the edge.
  "You lifted a giraffe 1.2 m into the air." after a workout and in a recap: `LiftedAnimal` (weights), `AnimalDrawings`, `AnimalCard`; `Recap.work` comes from `WorkSummary`. Twelve moving tape drawings (`TapePlaces`, `TapePainter`, `TapeDrawing`) in place of "Video guide coming soon"; the keyboard opens only with a tap.
  Decided without Orest: the same fix also for the small bodies in the introduction (20 dp higher) and on the new-level page, not on Home and the share card; the number of the workout is its chapter, so deleting or adding an older workout can change the animal; 97.5 to 99 cm is "1 m"; every measuring step starts with the keyboard closed, also after Next; with the phone on its side the drawing or picture stands next to the text, and the title of the page hides while the keyboard is open.
  Known gaps: compile check only, nobody has seen it run, so the look of the ported drawings, the smoothness and the page with the keyboard are not checked; `LiftedAnimalTest`, `AnimalCardTest`, `TapePlacesTest`, `RecapCalculatorTest` compiled, not run. versionCode 203, versionName 0.157.0.
- [x] Animal card removed (v0.157.1, no database change). Orest found it confusing: the work includes the lifter's own body. Gone from the finished workout and the recap of a week and month: `LiftedAnimal`, `AnimalCard`, `AnimalDrawings`, `AnimalPicture`, `HeightFormatter`, their tests, and `Recap.work` with its test (only the card used it).
  Work in kJ and kWh, power, levels, tape drawings and the opening are unchanged. Section 2 of `docs/levels_animals_tape_spec.md` is marked as removed; the preview still shows it.
  Known gaps: compile check only (app and tests), tests not run, not seen on a phone. versionCode 204, versionName 0.157.1.
- [x] The man from the side (`docs/side_man_spec.md`, v0.158.0, no database change). Squat and deadlift in body mechanics show a solid man with red lines to the bar and three numbers; he plays by himself, all six body types squat together. The four barbell squats have new drawings and move on their own page.
  One place each: `SideManSizes`, `RepTiming`, `BuildLengths`; `movingModelOf` for more moving exercises; `scripts/make_squat_drawings.py` makes the two drawings again. Measuring: no bottom bar, whole heads, a note when the arm numbers don't fit (`ArmCheck`). Comparing with Custom would have crashed before; fixed.
  Decided without Orest: the chosen body type is a new setting (`picked_build`, `pickedBuild` in the backup), because the old one couldn't tell a choice from the default, so an old choice is forgotten once; facts texts that contradicted the new numbers were changed.
  Known gaps: nobody has seen it running; only the still squat drawings were looked at, in a browser. `SideManTest`, `ExerciseDrawingsTest` compiled, not run. versionCode 205, versionName 0.158.0.
- [x] The new man for all 150 exercises (`docs/moving_man_spec.md`, v0.159.0, no database change). New drawings with the working muscle in red, a `tile` for small dark pictures (drawn once, then copied), and one moving panel on the page of every exercise: `MotionTiming` (when), `MotionSizes` (all numbers), `MotionPainter`, `MovingPanel`, `ExerciseMotionViewModel`. The model is `docs/moving_man/preview.html`.
  Gone: `MovingModels`, `MovingLift`, the box of `SideMan`, `make_squat_drawings.py`, `SquatDrawings`, start and finish next to each other, the old figures of squat, bench and deadlift. Pictures without an exercise use exercise 1 to 4. New page Settings, Data and app, Licences (`assets/licences` = `docs/licences`).
  Decided without Orest: the still picture is as big in the panel as the moving one; the red of the muscle is `redText`, as in the preview; the blank workout has a pale sketch of the new press; the time in the rep belongs to the page, so scrolling, a tab or turning the phone doesn't bring the word back; with "Moving panels" off the big picture isn't read at all; Bangers and Chakra Petch are on the licences page too.
  Known gaps: compile check only, nobody has seen it run, so look, smoothness and memory are not checked; `MotionTimingTest`, `ExerciseMotionsTest`, `ExerciseDrawingsTest`, `LicenceFilesTest` compiled, not run. APK 78.7 MB (+9.9 MB). versionCode 206, versionName 0.159.0.
- [x] Minimise and the bar of the running workout (v0.159.1, no database change). Minimise closes the workout and goes to Home; before, it opened History on top of it. New `RunningWorkoutBar` above the tabs with the workout time, the rest or "GO!"; a tap opens the workout. It replaces `RunningWorkoutCard` on Home and the Workout tab. `RestLight`, `RestTime`, `RestText`, `GoBurst` and `BarLine` in `WorkoutBar.kt` are shared by both bars.
  Never two workout screens: the bar goes back to the one in the back stack (`onContinue`), and a tab doesn't keep a stack with a workout in it (`hasWorkoutScreen`), so `forgetWorkoutScreens` is gone. "Throw away" is in the menu of the workout, also without sets.
  Decided without Orest: a workout nobody touched is kept too after Minimise or when its exercise page opens (`onLeaveRunning`), with Back it still goes away; comparing two videos has no tabs while a workout runs, because the analysis under it may not be saved; the bar is about 100 dp high upright, so the raised button covers no text; after a break of over 3 hours its time stands still until the workout is opened, as in the workout.
  Known gaps: compile check only, nobody has seen it run; two new tests in `WorkoutDraftMapperTest` compiled, not run. versionCode 207, versionName 0.159.1.
- [x] Sideways drift of a turned camera (v0.159.2, no database change). `PlateTilt.horizontalFactor` (calculated, never saved) = cos(angle) / verticalFactor; `PathCorrection.sideways` divides by it after the lean is undone. Everything in cm or m gets its drift from there, once (Details, Duo, deviation, coach summary, report); paths over the video stay in its pixels. Height, ROM, speed, power and rep finding don't use it.
  Plate check: a note above 30° (`TOO_FAR_OFF_ABOVE_DEG`, `cameraAngleNote`), apart from `check.warning`, so `plateUnsure` stays as it was. "I can't find a plate there" has a line about 45° on that screen. One text for the angle in both lists of tips (`SIDE_TIP`).
  Known gaps: compile check only, tests written but not run, never seen on a phone. Numbers already in the database stay old: the deviation in a finished workout (until "Fix plate size"), and a result whose video is gone. The first tap on the plate has the old text. The angle has up/down in it too, so a phone only tilted by over 30° gets the same note. versionCode 208, versionName 0.159.2.
- [x] The opening of a recap as a video (`docs/opening_and_1rm_spec.md` O3, v0.160.0, no database change). "Share recap" asks Picture or Video (`RecapShareSheet`, `RecapVideo`). `OpeningVideoMaker` draws every frame with the unchanged `OpeningPainter` (1080 × 1920, day edition) over a blank image, with the mix of `OpeningSound` as a WAV; `OpeningVideo` has length, bitrate and the 2 s with the share picture; `OpeningVideoRunner` (app scope) makes one at a time and keeps the last one.
  `OverlayVideoMaker` runs the Transformer for this and for `PathVideoExporter`. media3's own progress is 100% at once for an image, so the drawn frames are counted. Also: the first tap on the plate has the 45° line.
  Decided without Orest: a video for another recap stops the one being made, the sheet says so before; a line on the recap page shows a video that is being made or ready; 6 Mbit/s; the 2 s include the soft change; out of memory while a frame is drawn is now an error at once, also for lift videos (before, it waited 10 s).
  Known gaps: compile check only, never made a video, so look, time, size and the sync of the hit in the finished file aren't checked (an AAC encoder can shift the sound by a few hundredths of a second); `OpeningVideoTest`, `RecapVideoTest`, `OpeningSoundTest` compiled, not run. versionCode 209, versionName 0.160.0.
- [x] Wet ink and Potta One (`docs/wet_ink_spec.md`, v0.161.0, no database change). `cutBox` bends its sides and changes the thickness of the line; `inkShape` adds streaks, dry lines, drips and splashes; all numbers in `InkSizes`. `BoxInk` (by size, CLEAN and SPILLED by the caller), `CleanBoxes` for whole parts, `InkRoom` = the gap to a neighbour. Potta One for titles, numbers and sound words, Dela only for ZUDON in the opening (`OpeningFonts`).
  Decided without Orest: also CLEAN: off (disabled) and see-through buttons, menus, the exercise list, − / + steppers, the rest, warm-up and set-target sheets, small PR and level labels; less ink where boxes stand 8 to 10 dp apart; dialogs are 5 dp smaller on each side and 10 dp at top and bottom, so their ink isn't cut off; a few boxes have 1 to 2 dp more padding.
  Known gaps: compile check only, never seen on a phone. The maths was drawn on the computer next to the preview, and its limits were measured there on 58,500 boxes; `CutShapeTest` and `InkShapeTest` compiled, not run. That a dialog's window cuts off its ink is assumed. versionCode 210, versionName 0.161.0.
- [x] Clearer muscles and a muscle map (`docs/muscles_spec.md`, v0.162.0, no database change). New drawings and 142 moving pictures with ink lines between the muscles. New `DrawingTone.HELPER`, colours `muscle` and `helper`; the moving panel paints ink, helper (green), muscle (green minus red). Panel "Muscles" on the About tab: `MuscleMap`, `GetExerciseMusclesUseCase`, `MusclePanel`; it replaces "Primary muscles" and "Secondary muscles" when the exercise has mechanics.
  Speed: the lifter of every big picture (`ExercisePicture`, `RedLifter`) is drawn once and kept (`ExerciseArtBook.manOf`, the last 12); the still picture of the exercise page and the map are bitmaps too.
  Decided without Orest: the panel has the title "Muscles" (in the spec, not in the preview); big pictures are kept with full colours, not in the smaller format of `CardPicture`, so the panel colour behind them doesn't change; the pale sketch of the blank workout shows the lines between the muscles too.
  Known gaps: compile check only, nobody has seen it run, so look, smoothness, start time and memory are not checked; `MuscleMapTest`, `ExerciseDrawingsTest`, `ExerciseMotionsTest` compiled, not run. The data files were checked with a script: order of the tones, all ids, only 136 without a main muscle. versionCode 211, versionName 0.162.0.
- [x] Calm boxes (`docs/calm_boxes_spec.md`, v0.163.0, no database change). The waves of v0.161.0 made Orest dizzy. `cutBox` and `cutTop` have four straight sides (one for a sheet), crooked corners and lines that go evenly from thin to thick; `inkShape` is a brush at one corner (SPILLED: two). Bends, waves, drips and splashes are gone, also from `InkSizes`. A dashed line is even.
  Padding: panels, cards, tiles and buttons have at least 14 at the sides and 12 at the top and bottom.
  Decided without Orest: small parts (chips, small labels, number cells, set rows, the white boxes on the recap and workout cards) got less than 14/12, because their corners and lines are smaller; keys and boxes full of their own line's colour stay as they were. A set row has 9 at the sides (was 10) and its panel 10 (was 9), so the numbers keep their width. The white block of a switch is 18 instead of 22, or it stood on the line.
  Known gaps: compile check only, never seen on a phone. The maths was checked on the computer (21,000 boxes of the real code, a drawing next to the preview; the number cells by calculation). In a set row the frame of the tick can touch the frame of the row at a crooked corner, as in the preview. Text at 150% and the two share cards not checked. `CutShapeTest`, `InkShapeTest` compiled, not run. versionCode 212, versionName 0.163.0.
- [x] GitHub runs the unit tests after every push to `main` (`.github/workflows/tests.yml`, 2026-12-28): no keys, no APK, no app change, no new version. Known gap: the first run wasn't looked at.
- [x] New bodies for the eight levels and a heavier hit (`docs/new_levels_spec.md`, v0.164.0, no database change). The backgrounds stay in code, the man is a picture (`assets/levels`), placed by `LevelView` (WHOLE, CLOSE). The "new level" page: `LevelHit` (table and times, pure), `HitDrawings` (cracks, splinters, word), `NewStageViewModel` (once), `DropPlayer.playLevel` (seven sounds, vibration). The drawn lifter, `PressFigure` and 17 colours are gone.
  Decided without Orest: the background fills the whole picture, as in the preview (before, it stopped 12 dp earlier under a frame); the frame of the new panel gets thicker with the level, but less than in the preview, or its corners would break; the word is at most 32% as wide as the panel, so his face stays free; the page opens without the soft change, or the hit would start behind it; the sound also fades out when another app comes to the front; "Drop sound" in Settings has a longer hint.
  Known gaps: compile check only, nobody has seen it run, so look, smoothness, the first load of Home and the sync of picture and sound aren't checked (Bluetooth plays later than the picture; the vibration follows the speaker). `LevelViewTest`, `LevelHitTest`, `LevelSoundTest` compiled, not run. versionCode 213, versionName 0.164.0.
- [x] Replay of the hit, and the failed tests (v0.164.1, no database change). A tap on a level of the page with all levels plays its hit from the level before it, also for levels to come (`NewStageUseCase.replayOf`, route `level_replay`, the three level pages now in `LevelsNav.kt`). It says "Level", has only "Back", and saves nothing (`NewStageUseCaseTest`).
  Four tests repaired, the app was right. Two of `PlateFinderTest` still fail: with a very clear edge the biggest plate can be a few px off, and with a post over both sides the warning gives the wrong reason. Nothing changed there: the tried fix sometimes picks a size too small in a stack of plates. Cause and suggestion: `docs/test_results.md`.
  Known gaps: compile check only, never seen on a phone. versionCode 214, versionName 0.164.1.
- [x] Warm-ups have their own set numbers (v0.164.2, no database change). `setNumbers` (`domain/util/SetNumbers.kt`) gives the number, "of" and name of every set from the types in the order of the list; every text uses it: workout, bar, notification, rest, Undo, Finish, filming, label on a video, finished workout, template editor, exercise history, CSV. `set_number` and `setIndex` stay the place in the list, for order and links.
  The video screen gets the types with its route (`SetPlace`); for a saved set `getSiblings` replaces `countSiblings`. Totals, PRs, 1RM and hard sets are unchanged, with a test for kJ, tonnage and power.
  Decided without Orest: a warm-up's video label is "Warm-up 1/2", without the type a second time; T and D show in the finished workout and W, T, D in the exercise history; a result opened again from the running workout now has its real number and type (it was always "Set 1/1 · Work"). The warm-up sheet still numbers its bars by the plan (screen reader only).
  Known gaps: compile check only, never seen on a phone. A label inside a video saved before keeps its old number. versionCode 215, versionName 0.164.2.
- [x] Grip width for pull-ups, chin-ups and dips (part A of `docs/grip_spec.md`, v0.165.0, no database change). Exercises 72, 73, 52 and 68 have styles: Normal, Narrow (not dips) and Wide, with one width each. `GripRom` takes off the normal distance what the angle of the arms costs; `RomBook`: video, tape, grip, normal. New formula `DIP` (length of the upper arm), which also changes the kJ of old dips when it was measured.
  `StyledLift.isGripLift`; `LiftStyle.forReps` gives a grip lift Normal for any reps. The exercise page took every lift with styles for a squat, bench or deadlift when it looked for the weak point; it would have crashed for a pull-up.
  Decided without Orest: a tape measurement made before, without a style, is the normal distance the grip is taken off, and the text then says "From your normal distance and a grip of 85 cm" ("From your height ..." without arm lengths); the badge is "Grip"; the example name in the editor is "Extra wide".
  Known gaps: compile check only, never seen on a phone. Part B (filming) isn't built. versionCode 216, versionName 0.165.0.
- [x] Ranks between the levels, stance width, styles for the overhead press (`docs/ranks_spec.md`, v0.166.0, **Room 27**: `lift_styles.stance_width_cm`, one empty column). `Rank` in `PowerLevel.kt`: seven levels have I, II and III, Cosmic one. Home, `StageLine`, share card, coach page and levels page (boxes with dates, sheet with replay) show the rank; a new one has `RankPanel` in the finished workout (`RankHit`, `RankPlates`, `RankSound`), after the drop.
  Several ranks at once: one panel, the highest. With a new level: its page, no panel. The last shown rank is in DataStore, not in the backup; a restore counts as shown.
  Overhead press (exercise 4): "Normal" for any reps, width only as a note. Sets, videos and tapes without a style and Normal belong together (`LiftStyle.withoutStyle`, `comparableIds`), so old numbers stay. Squat and deadlift: "Stance width (cm)", not part of `sameSetupIds`.
  Decided without Orest: dates in the boxes at 14 sp, not 12; the small picture in a row is 132 dp wide, not 140; Normal of the press has id 401, because 41 can be an own style; the range of motion list shows no extra line for it.
  Known gaps: compile check only, never seen on a phone. versionCode 217, versionName 0.166.0.
- [x] Pull-ups, chin-ups and dips filmed with taps on the body (`docs/body_points_spec.md`, v0.167.0, no database change). `ExerciseMechanics.filmedBy` says PLATE, DIP or PULL_UP; `canFilm` is as before, so warm-ups too. `BodyPointPicker` (picture, taps, belt, numbers) stands next to `BarPathPlatePicker`; pages `StraightArmsStep`, `BodyTapsStep`, `BodyCheckStep`; maths in `BodyScale`; the belt is a `RepMark` without an outline (`beltMark`). No number of the tracker, the reps or the camera correction changed.
  `ArmRuler` (arm, moving weight) is on every sample and in the track file (`arm`, missing in old ones): it caps the trust at AMBER and gives the same power when opened again. Power uses `WorkCalculator.movingKg`, everything else the logged weight.
  Decided without Orest: the current chip is solid ink, not red (one red button per page); "Back to the video" and Stop drop the taps; "Skip" starts following at once; a bodyweight the app filled in goes away when he changes to a barbell lift, a typed one stays; "Film it" in the workout menu; the filming card has a "Got it" of its own; a set logged with 0 kg shows power, because his body moves; steps 4 and 5 are one commit.
  Known gaps: compile check only, never seen on a phone; pull-ups never tried on a real video. The pattern of the belt is never turned: on drawn belts it slid 8 to 9 cm along the belt, still with a good match and so without a warning: a plain belt from about 10 degrees of lean, one with a dark loop at 24. With a bright loop or buckle at its side edge it held to 25. A repair would turn the pattern too (a change to the follower, ask first). A saved result has no taps any more, so its report has only the arm length. versionCode 218, versionName 0.167.0.
- [x] Dips on video: the arm goes from the shoulder to the wrist (v0.167.1, no database change). First tap "Wrist", second one the bony point on top of the shoulder, where the tape was. `KnownArm.rulerCm` = upper arm + forearm for `FilmKind.DIP` (never the hand or the knuckle height), `BodyLengths.armCm` for pull-ups and chin-ups, whose numbers are as before. A wide grip takes away the same share: `lostCm / BodyLengths.armCm`.
  Between dips and pull-ups the taps start over (`isOtherTrack`, `startedOver`). Belt tip for all body lifts: its middle, not its edge or a white band.
  Decided without Orest: the picture with straight arms stays when the taps start over, a typed arm length goes; the share of the grip comes from the measured arm, also for a typed length; without a height the ring on the belt starts from a usual arm to the wrist (58 cm); the report says `armTo`; the sheet behind "est." names both ways to tap; "The app follows this spot" made room for the belt tip.
  Known gaps: compile check only, never seen on a phone; dips saved with v0.167.0 keep their numbers, so they are a little higher than new ones. versionCode 219, versionName 0.167.1.
- [x] The muscle man in Body mechanics (`docs/side_man_v2_spec.md`, v0.168.0, no database change). Squat and deadlift: white, ink muscle lines, only the levers are red. `side_man.json` is read when the first picture asks for it (`LocalManFigure`), prepared once (`ManShape`) and moved by `ManBones`; the tube parts are gone. Chips Squat and Deadlift on the cards; the page "Pick a lift" shows the chosen one as the main button.
  Wide Hip and Custom at another moment: the clock and the poses are the same for all six (now a test). These two are the last row, which doesn't fit on the screen, and a long screenshot is put together from pieces taken one after the other while the men went on. Now they wait during one (`LocalScrollCaptureInProgress`). Found by ruling out the rest, not seen on his phone. The gap in "39° forward": Zen Kaku's ° is 0.83 em wide with its ink in the first quarter; the card takes this one sign from the phone's font.
  Decided without Orest: the floor's strip is at most 5.5% of a picture (13 dp as before from 236 dp up), or the head would be cut off at the top of the deadlift on the cards; "Compare all four" compares in the chosen lift; the page of Custom still squats, it has no choice of lift.
  Known gaps: compile check only, never seen on a phone, so look and smoothness with six men aren't checked; a phone that makes long screenshots its own way may not tell the app; the ° under the man on the compare page still has its gap. versionCode 220, versionName 0.168.0.
- [x] Plate finder repaired, two small things in Body mechanics (v0.168.1, no database change). `PlateFinder.platesAt` looks a second time around its 3 best outlines (`secondLook`, the same as `docs/plate_tracking/second_look.py`). `toSharpestEdge` (`PlateSharpEdge.kt`) is the last step of `biggestAround`, only from a score of 0.97, at most 4% of the radius in size and 8% in the centre. HIDDEN also comes from the followed plate, only when no outline is good enough. Following, reps and speeds weren't touched; saved analyses keep their numbers.
  Custom has the chips Squat and Deadlift (`LiftChips`, route `biomechanics_custom/{lift}`), Save opens the chosen lift. The normal ° (`degrees`) is in the big numbers and the caption; `FitText` and `ValueRow` also take an `AnnotatedString`.
  Decided without Orest: with several taps 17 places are tried at each other tap, not 8, so that the second look doesn't push the old ones out; the followed plate is checked exactly where it was followed, because a few px of play found the edge of a post; the last step gives every frame its own centre and takes the middle of the moves.
  Known gaps: compile check only, never seen on a phone; the last step was only tried on drawn plates. With posts over both sides a wrong, smaller outline can still count as good enough (1 of 12 drawn cases), without a warning. The sentence about shins and torso under "What's happening mechanically" still has the wide °. versionCode 221, versionName 0.168.1.
- [x] Overhead press and bench press of Body mechanics from 45 degrees (`docs/turned_man_spec.md`, v0.169.0, no database change). White man, ink lines, machine colour; red only for the line of force and the way of the bar. `TurnedMen` + `TurnedMan` (frame, slider names), `TurnedManPainter`, `TurnedManViewModel` (20 MB, let go 5 s after the page closes). `FrameSheet.kt` reads and paints the frames, now also for the moving exercises. Same clock and controls as the squat.
  Gone: `StickmanCanvas`, `StickmanRenderer`, `StickmanKinematics`, `StickmanInterpolator`, the nodes, the pose angles and phases, the poses of the presses in `BodyStickmanBuilder`, their tests. Kept: the texts of the body types for all four lifts, now in `build_texts.json`. `WeakPointFinder` took the bar's height from the nodes; now it's `manAt(...).bar.y`, the same height in cm.
  Decided without Orest: Custom says only the three common lines in these two lifts, because its own texts were about the sliders; the four body types get these lines after their facts; "only how far the bar moves" went from the sentence about arch and grip; the slider names Stick of the press are gone (spec); the picture stays 12 dp inside the frame, whose line covers up to that.
  Known gaps: compile check only, never seen on a phone. Some facts of the four body types still say that the bar goes in a vertical line, next to a red curve that isn't one (the spec keeps them). versionCode 222, versionName 0.169.0.
- [x] Texts of the two presses in Body mechanics (v0.169.1, no database change). Overhead press and bench press have one text each for all four body types: an entry in `build_texts.json` without `archetype` (`BuildTexts.isFor`). No text of them says "vertical" any more (test).
  The four body types show the first two common lines after their facts; the third one, where the bar goes, is only on Me and Custom, because the first fact already says it (`turnedFacts(lift, typeFacts)`).
  The sentence about shins and torso has the normal ° too: `withNormalDegrees`, used for every line under "What's happening mechanically". Squat and deadlift texts weren't touched.
  Known gaps: compile check only, never seen on a phone. versionCode 223, versionName 0.169.1.
- [x] The man you can change, in all four lifts (`docs/bendable_man_spec.md`, v0.170.0, no database change). Overhead press and bench press are drawn from outlines with bones (`PressFigure`, `PressPoser`, `PressMan`, `PressManPainter`), so every man has his own lengths there too, also on the cards and in Compare. Upper arm and forearm are new (`LimbRatios`, with defaults), wide hips and shoulders count in the deadlift.
  Custom: eight sliders in cm (`Limb`, `lengthTexts`), "Back to balanced"; "Change these lengths" on Me and the four types. Lengths that aren't saved survive turning and the app being closed by the phone. The page opens after Save only when it's really saved.
  Gone: the two WebP files, `turned.json`, their code, scripts and tests.
  Decided without Orest: Long Femur and Short Femur have one more line in the presses (longer and shorter way of the bar); "Save replaces your saved Custom." is only there after "Change these lengths"; under 620 dp height (860 with big text) the whole Custom page scrolls; Me in the presses also says that he's a model.
  Known gaps: compile check only, never seen on a phone. versionCode 224, versionName 0.170.0.
- [x] Picking a video (v0.170.1, no database change). "Import from gallery" opens the phone's gallery app (ACTION_PICK), the photo picker only when no app answers; under it the link "Can't find your video? Browse files" (OpenDocument). Both also where the camera gives no picture (`VideoImport.kt`). No new permission.
  The copy into the cache is given up when nothing new comes for 30 s, and its part is deleted (`copyUnlessStuck`, `VideoCopyTest`). One message for every video that can't be read.
  Decided without Orest: nothing picked = the camera comes back if it was on (it stayed closed before); a second pick stops the first copy; Browse files without an app for it also opens the photo picker; the sentence about the picker in the privacy policy (both files, new date) and in the audit.
  Known gaps: compile check only, never seen on a phone. A cloud app that needs more than 30 s before it gives the first byte counts as stuck. versionCode 225, versionName 0.170.1.
- [x] Move the numbers on a video (v0.170.2, no database change). The box starts in a corner where it covers neither the bar path nor the plate (`automaticCorner`), one place per video. It can be dragged on the result page and on the "Save video" page, double tap = automatic place; a wide video: the strip goes to the top or the bottom.
  The place is a share of the free room (`NumbersPlace`, in `OverlayScene.numbersPlace`), so screen, preview and saved video agree. "Drag to move" once (`numbers_move_hint_seen`, not in the backup). Actions for TalkBack. Tests: `NumbersPlaceTest`.
  Decided without Orest: the corner is worked out with a box 20% bigger; only the reps count, not the walk to the rack; about 5% margin around the path without a plate; both bottom corners free = today's side; no dragging while the video is made; no hint on the "Save video" page.
  Known gaps: never seen on a phone. The place isn't saved with the analysis: a saved video opened again starts at the automatic place, worked out with the plate size typed last. versionCode 226, versionName 0.170.2.
- [x] Edge jumps, sticking point, update text (v0.170.3, no database change). On a real 250 kg deadlift the plate's outline jumped 2 cm away for 8 frames. `EdgeFollower` looks twice at an edge under 85% of the usual score and goes by the template's place; still doubtful = lost, and the next frame is expected where the plate was going.
  `EdgeJumps` (in `cleanTrack`, so also for saved tracks) finds what is left: over 1 cm away from the usual distance to the template, before and after. Tested with the real track, `docs/edge_jumps` (`EdgeJumpsTest`).
  A sticking point only counts when the bar speeds up again after it. Own text when GitHub's limit for update checks is reached.
  Decided without Orest: only clips that go by the edge are repaired; without a template place the jump must also be off the path on both sides, so a bounce stays; repaired frames count as lost, so such an old result can change from measured to "est.".
  Known gaps: never seen on a phone; the second look was only tried on drawn edges. A jump longer than about 4 frames in a row isn't found. An old set without a track keeps its old sticking point. versionCode 227, versionName 0.170.3.
- [x] Clearer texts for the sideways bar path (v0.170.4, no database change, no new calculation). Details have a group "Sideways path": "In, to your body", "Out, away from you", "Full width, in + out", with a line that says from where they are measured (`SidewaysPath.kt`). A finished workout and Compare say "Sideways, full width". TalkBack reads a name and its number together. Tests: `SidewaysPathTest`.
  An imported video says how much a leaning phone can matter (lift height x tan 1 degree, in steps of 0.5 cm).
  Decided without Orest: every lift used "You face", so `isBarInFront` (`BarInFront.kt`) now lists the lifts with the bar in front of the body; all others (squats, bench, trap bar, pull-ups, dips) have "To the left" and "To the right" of the picture and no "You face". Compare had only the bigger side, now it has the full width.
  Known gaps: never seen on a phone. A saved result doesn't know where its video came from: without a measured lean it counts as imported, also a recording of a phone without that sensor. versionCode 228, versionName 0.170.4.
- [x] Steady bar track, right floor in fast reps, new speed curve (v0.170.5, no database change). A rep's floor is only the rest right before lift-off (`floorBefore`): in a fast bench the lockout before counted, and a rep had 1 cm. `SteadyTrack` smooths the camera correction (0.8 s of real time, a jolt of the phone keeps the measured one) and puts edge and template together, for the numbers and the drawn path (`ontoFrame`), also for saved tracks; raw values stay, the CSV has 4 new columns.
  Peak, slow place, second peak, peak power and curves come from a Butterworth filter of 5 Hz (`SpeedCurve`); reps, ROM, time, average speed and average power as before. Plate check over 30 degrees: "Put the outline around ONE big plate". Tests: `SteadyTrackTest`, `SpeedCurveTest`, `LoweringTest`, with the clips of `docs/shaky_correction`.
  Decided without Orest: 0.8 s for both; a jolt counts from 0.07 m/s of phone speed; the track keeps the number of its template (`templateNumber`), in older tracks a new tap is seen from a lasting change over 5 mm; average power stays with the old smoothing.
  Known gaps: never seen on a phone. A weak or slow jolt (about 15 px in 0.1 s, or 40 px in 0.2 s) isn't found and can still look like up to 0.1 m/s. An outline around the whole stack still gives a wrong scale. Peaks saved before stay in the database, so a finished workout and `sets.csv` can show old and new ones side by side. versionCode 229, versionName 0.170.5.
- [x] The right plate size when several plates are filmed at an angle (v0.170.6, no database change, `docs/stacked_plates`). Several plates are now ONE plate swept along the bar (`PlateStack`), looked for by `findStack` after `biggestAround` has its oval, over all frames together: only from 25 degrees or when the app isn't sure, and only taken with 0.03 more score, a score of 0.75 and its own 25 degrees. Then it sets the scale and `verticalFactor`; the camera angle stays the oval's. The check pictures and "Fix plate size" draw it; a dragged line is a plain oval again.
  Tests: `PlateStackTest`, `StackFinderTest` (drawn stacks with a known size, the same scenes tried in Python first).
  Decided without Orest: at least 6 frames (one frame is often wrong), so the first guess at the tap never looks for it; a stack is hidden when it or the oval is; when the oval isn't sure its angle still counts with a stack, so such a result stays "est." from 15 degrees on; the report has `plateStack`.
  Known gaps: never seen on a phone, and the Kotlin version never ran on the real bench. Drawn stacks of 3 plates at 40 degrees give an oval of 22 to 25 degrees, so there the search often doesn't start and the size stays about 5% too big. The time on the phone isn't known (log tag `PlateHubTracker`, "stack:"). versionCode 230, versionName 0.170.6.
