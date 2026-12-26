# Release spec: make ZUDON ready for other people

Status: accepted by Orest on 2026-12-26 ("if there is something else before the key, do that first").
Written against v0.149.0 (Room 26, branch `manga`). Target: **v0.150.0, versionCode 196**. No database change.

## 0. Why

The app works for Orest. Before anybody else gets it, five things are missing. None of them needs the new signing key.

| Step | What | Why |
|---|---|---|
| R1 | Real build instead of the debug build | Every release so far is a debug build: slower, and anybody with a cable can read its data |
| R2 | Delete my account and cloud data | Google Play requires it for an app with sign-in. Today there is no way |
| R3 | Privacy policy that is true, and a web page | It says the app never asks for the camera. It does |
| R4 | Store text without Dragon Ball | It still says "DBZ-inspired", "Saiyan" and "scouter", and names things the app doesn't have any more |
| R5 | `main` = `manga` | `main` stands at v0.120.0; 121 commits are only on `manga` |

Not in this spec: the new signing key (R6, Orest at home), small visual fixes (R7, he gives the list later), anything new in the app.

## 1. Rules

- Orest is not at the computer. Don't wait for answers: where this spec leaves something open, take the simplest safe way and write it in
  `docs/PROGRESS.md`. Only the stops named below are real stops.
- One commit per step, compile check after each. Don't run tests; write unit tests for new pure functions.
- **Nothing outside the repo is changed**, except the push, R5 and the GitHub release. No deploy to Supabase, no SQL on the real database, no
  change in Google Cloud, Paddle or the GitHub Pages settings.
- Don't touch: tracking and calculations, the workout, the rest timer, sounds, the look.
- No secrets in the repo, the chat or a log. Never read a password file.

## 2. R1: real build

- GitHub releases use `assembleGithubRelease` from now on: not debuggable, `BuildConfig.DEBUG` false.
- **`isMinifyEnabled = false`** for release for now. R8 was never tested on a phone and could break sign-in, backup, video or OpenCV in ways that only
  show there. Keep `proguard-rules.pro`, with one comment line why it's off.
- Same signing key as before (certificate SHA-256 `59ae14f6fdc33da9f4492b89c7a783980541e04becd2903fe2c76147c80728c7`), same applicationId: it installs
  as a normal update and all data stays.
- Go through everything that behaves differently in a release build: `BuildConfig.DEBUG`, debug-only dependencies and manifests, `src/debug`,
  logging, StrictMode. "EXPORT CSV (debug)" goes away with it; the tracking report has the same numbers.
- `scripts/sign_release.ps1` takes the release APK as its default input. Then its check for the later key works on the right file.
- `scripts/check_apk_config.py` must find the 3 keys in the release APK too. If it doesn't, fix the script, not the check.
- The file on GitHub is called `ZUDON-v0.150.0.apk`. The updater takes the first asset that ends in `.apk`, whatever its name (`CheckForUpdateUseCase`),
  so installed versions find it. Exactly one APK per release.
- Update the release rules in `CLAUDE.md` (task, path, name) and note APK size before and after.

**Stop:** if the release APK is debuggable, has another certificate, or `aapt2 dump badging` shows another package, SDK or missing permission than v0.149.0,
don't release.

## 3. R2: delete my account and cloud data

### 3.1 What it deletes

The backup file(s) in the user's folder of the `backups` bucket, the profile, coach links, invite codes, pushed templates, the summary counter, and the
sign-in account itself. **Never anything on the phone**: workouts, videos and settings stay, and the app goes on without an account.

### 3.2 Server: `supabase/functions/delete-account` (write, don't deploy)

- "Verify JWT" on. The user id comes only from the token, never from the request.
- Order: check the subscription, delete the files, delete the user. Safe to call again after it stopped halfway.
- **A running Coach subscription blocks it** (409): deleting the account doesn't stop Paddle, so the user would keep paying. The app says: "You have a
  running Coach subscription. Cancel it first, then delete your account." Read it from `profiles` (`coach_entitlement_active`, `paddle_subscription_id`,
  end date). Unknown = blocked.
- Files through the Storage API (list the folder, remove, with paging), never with SQL: SQL leaves the file behind. If a file can't be deleted, stop
  and don't delete the user: Supabase refuses to delete a user that owns files.
- Then `auth.admin.deleteUser`. Read all migrations and check that every table with a user id goes with it (`on delete cascade`). `profiles`
  existed before the migrations, so its link to `auth.users` is not in the repo: write a read-only SQL query for Orest that shows it, and a migration
  `0006` only if something is missing in what the repo knows.
- Answers without personal data. Nothing personal in the log.

### 3.3 App

- Settings → Account, below "Sign out": **"Delete account and cloud data"**, in the style of the other delete buttons. Only when signed in.
- The question: title "Delete your account?", text "Your cloud backup, your profile and your coach links are deleted for good. The workouts and videos on
  this phone stay." Buttons "Delete account" and "Keep it". With a running backup or restore the row is off.
- While it runs: "Deleting…", one time only, also after turning the phone.
- Before the call: cancel a planned automatic backup (`BackupWorker`), so nothing is uploaded again afterwards.
- Done: signed out on the phone, last-backup date cleared (else "Restore" is offered for a file that's gone), message "Your account and cloud data are
  deleted."
- No internet or an error: "This didn't work. Nothing on this phone was changed. Try again." and still signed in, unless the server says the account is
  gone already: then finish as if it worked.
- Clean Architecture as always: use case, `AuthRepository`, no Supabase in a ViewModel.
- One constant `ACCOUNT_DELETION_READY = false` hides the row until the function is deployed. The rest is finished. No other switches.

### 3.4 For later, at home

`docs/deploy_delete_account.md`: the exact steps for Orest in plain English: the check query, the function, a test with a second Google account that has a
backup (never his own), then the constant to `true`.

## 4. R3: privacy policy and web page

- Check every sentence of `PRIVACY_POLICY.md` against the code and the merged manifest of both flavors. Known to be wrong or missing:
  - It says the app never asks for the camera. It does, for filming a set. Say when, that the app records without sound, that videos are measured and
    kept on the phone only, and that they leave it only when the user shares one.
  - Videos from the gallery (photo picker: only the picked one), copies the app keeps, videos waiting to be analysed.
  - Motion sensors while filming, to correct shake.
  - Body measurements and bodyweight, and that they are in the backup.
  - Coach mode: a coach that the user accepted sees the training from the user's backup until the link is removed.
  - Coach payments happen on a web page of Paddle; the app sees no card data.
  - The coach summary isn't switched on. Don't describe it as existing.
  - Android's own device backup: read `allowBackup` and its rules, and say what really happens. Don't change the behaviour.
- Deleting: say what works **today** (uninstall for the phone; a request for the cloud) and don't promise the button before it works.
- Contact stays the GitHub Issues page for now, with the line "Don't write personal data there: it's public." Mark in the file with a comment
  (not visible) that an e-mail address from Orest is missing.
- `docs/privacy.html`: the same text as a page that is readable on a phone. `docs/delete-account.html`: how to delete account and data, with the app's name,
  what is deleted, what stays, that a Coach subscription must be cancelled first, and how to ask for it without the app. Plain HTML and CSS, in the look of
  `checkout.html`, no scripts, no trackers, no fonts from other sites.
- Settings → About: a row "Privacy policy" that opens the page. If the page isn't online yet (see R5), open the file on GitHub instead.
- Update `docs/privacy_audit.md` and the "Data safety" draft in it to match.

## 5. R4: store text

Replace `store/LISTING.md` with the text below. Check each statement against the app, and take out what isn't true. No names of other brands, comics or
anime. No "photos" of exercises (gone since v0.135.0).

**App name:** ZUDON

**Short description:** Log your lifts, film the bar and see its speed. A strength log drawn like manga.

**Full description:**

> **ZUDON is the sound of heavy weight hitting the floor.**
>
> A training log for people who squat, bench and deadlift, drawn like a black-and-white manga.
>
> **LOG YOUR WORKOUT**
> Your last sets are filled in already. Tick a set and the rest timer starts, also with the phone locked. Warm-ups, supersets, RPE, notes and your own
> number pad for sweaty hands.
>
> **FILM THE BAR**
> Film a set from the side, or pick a video from your gallery. Tap the plate, and ZUDON follows the bar: its path, its speed, the range of motion and the
> point where it slows down. Play two reps next to each other, or save the video with the bar path in it. When a video isn't good enough to measure, the
> app says so.
>
> **FOLLOW A PLAN**
> Make your own templates and programs, or start with one of the built-in ones. Loads in kg, in % of your max or by RPE.
>
> **SEE YOUR PROGRESS**
> Records, charts, DOTS, estimated 1RM, weekly and monthly recaps. Every set gives power, and with enough power your hero reaches the next stage: from Sketch
> to Full colour.
>
> **YOURS**
> Works without internet and without an account. Your videos are measured on your phone and stay there. If you want, sign in with Google and your training is
> backed up. No ads, no tracking. Kilograms only.

Also the limits: short text at most 80 characters, full text at most 4000. Look for the old theme in everything else a user or a visitor reads: `README`,
`docs/checkout*.html`, notifications, share texts, the exercise data. Class names and history in `docs/PROGRESS.md` stay.

## 6. R5: `main` = `manga`

- `manga` contains all of `main` (checked on 2026-12-26). Fast-forward only: `git push origin manga:main`, and the local `main` the same way. No merge commit,
  no force. If it isn't a fast-forward any more: stop this step and tell Orest.
- Before: search the whole history between the two for secrets (keys, tokens, passwords, `local.properties`). The old public keystore is known. Anything else
  found: don't push `main`, tell Orest.
- After: work goes on in `manga` until R7 is done. Don't delete branches; list the ones that are fully in `main`.
- Look with `gh api` where GitHub Pages is served from and whether `privacy.html`, `delete-account.html` and `checkout.html` open. Only look. If Pages is off
  or on another branch, write the steps for Orest in the summary.

## 7. Release

Compile, commit, push, `assembleGithubRelease`, certificate check, `check_apk_config.py`, GitHub release v0.150.0 with `ZUDON-v0.150.0.apk`, same SHA-256 on GitHub as built.
Update `docs/PROGRESS.md`, `CLAUDE.md` ("What's next": R6, R7, then the Play Store list) and `docs/PLAY_STORE.md`. Close in "Check first" only what Orest has
confirmed; on 2026-12-26 he said that everything works fine, without naming points: write it that way.

`docs/phone_test.md`, at most 10 points, this order:

1. Back up now, then install over the old version. Workouts, videos, templates, Power Level are there.
2. Still signed in. "Back up now" works. Sign out and in again with Google.
3. A workout: type, tick, rest with the phone locked, bell, Finish, drop sound.
4. Film a set, analyse it, save it. Then one from the gallery.
5. An old saved video opens with the same numbers.
6. Save a video with the bar path, share a card.
7. Scrolling History and the workout: smoother than before?
8. Settings → About → Privacy policy opens.

## 8. After this spec

- **R6, with Orest at home:** new signing key (`scripts/make_signing_key.ps1`), SHA-1 in Google Cloud, deploy `delete-account`, e-mail address for the policy.
- **R7:** his list of small visual fixes, in one release.
- **Then:** first a few friends with the GitHub link, after that the Play Store closed test.
