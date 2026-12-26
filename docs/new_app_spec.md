# New app spec: ZUDON with its own ID and its own key

Status: accepted by Orest on 2026-12-26 ("change everything, also the internal ID"). Written against v0.151.0 (Room 26, branch `manga`).
Replaces the key rotation of `docs/release_spec.md` (R6): a new ID is a new app for Android, so it starts with the new key. No lineage, no old key.

## 0. The way

| Step | What | Released |
|---|---|---|
| N1 | Old app: a backup that really can be moved to a new install | **v0.152.0**, old ID, old key |
| N2 | New app: ID `com.zudon.app`, old name out of the code | no, branch `zudon` |
| N3 | Scripts and Gradle for the new key | no, branch `zudon` |
| N4 | Orest at his laptop: makes the key, Google sign-in for the new app | |
| N5 | First version of the new app | v0.153.0, new ID, new key |
| N6 | Orest: install next to the old app, sign in, restore, compare, then uninstall the old one | |

This spec is N1, N2 and N3. **Stop after N3.** N4 needs Orest.

Videos don't have to be moved: they were only for trying things out (Orest, 2026-12-26). Workouts, templates, programs, body data and settings must all arrive.

## 1. Rules

- Orest isn't at the computer. Where something is open: the simplest safe way, written in `docs/PROGRESS.md`.
- One commit per step or smaller, compile check and push after each. Don't run tests; write unit tests for new pure functions.
- Nothing is changed in Supabase, Google Cloud, Paddle or the GitHub Pages settings.
- Don't touch: tracking, calculations, the workout, the timer, sounds, the look. No new Room version.
- No passwords, keys or tokens in the repo, the chat or a log. Don't make a key.

## 2. N1: a backup that can be moved (v0.152.0, branch `manga`)

### 2.1 The problem

`lastBackupInfo` comes only from this phone (`LAST_BACKUP_AT_MS`). After a fresh install and sign-in, Settings says "There is no backup yet" and "Restore from backup" is
off, although there is one in the cloud. "Back up now", or the automatic backup after the first workout, then overwrites the good backup with a nearly empty one.
Anybody who loses his phone loses everything.

### 2.2 Look in the cloud

- After sign-in, when Settings opens signed in, and before every upload: read what is in the cloud. States: not known yet, none, there is one (time, app version).
  "None" only when the server really says the file isn't there. An error or no internet is "not known", never "none".
- "Restore from backup" depends on the cloud, not on the phone. Under it: the date of the backup in the cloud. Not known: "Couldn't look for a backup" and a way to try again.
- After sign-in on a phone without a finished workout, when there is a backup: ask at once. Title "We found your backup", text "From <date>. Do you want it on this phone?",
  buttons "Restore" and "Not now". In the intro too. Only once per sign-in.

### 2.3 Never overwrite somebody else's backup

- The backup in the cloud is **ours** when its `timestampMs` is the same as the last one this install uploaded or restored. So `restoreLatest` also sets the last-backup info.
  Orest's own v0.151.0 has the right time saved already: nothing changes for him.
- Ours, or surely none in the cloud: upload as today.
- Not ours: the automatic backup uploads **nothing**, and Settings says "There is a backup from another install (<date>). Restore it or replace it." "Back up now" asks first: title
  "Replace the backup?", text "The backup in the cloud is from <date> and wasn't made by this install. Backing up now replaces it for good.", buttons "Replace it" and "Keep it".
- Not known: no upload. Automatic: tries again later. By hand: the usual error text.
- The rule itself is a pure function with a unit test.

### 2.4 Everything in the backup

- Add the user's settings that are missing, all with defaults so that old backups still decode and a missing value changes nothing: rest sounds, rest vibration, drop sound, own number pad,
  plate diameter, body type and own proportions, recap notifications, minimum speeds and "learn", speed-loss targets, path colours, the choices for posting a video, lifter's direction, look
  (day/night), moving panels, sound words.
- Not in it: things about this install (dismissed update, last backup, asked for permission, tips seen, last shown stage, notified recaps). After a restore, no old recap and no "new stage" page
  comes up for something that was reached long ago, and the intro doesn't come again.
- Go through every table and compare it with `buildPayload()`. What the user made must be in it. Write the list of what isn't, with the reason, in `docs/PROGRESS.md`.
- Restored analyses whose video isn't on this phone: numbers and charts stay, no crash, no empty player, no broken picture. The text is "The video isn't on this phone." Check opening, deleting,
  sharing, comparing (Duo), changing the exercise and the clean-up of files.

### 2.5 Compare after the move

Settings → Technical details: how many workouts, sets, templates, programs, bodyweight entries and analyses are on this phone, and the Power Level. So Orest can compare the old and the new app.

### 2.6 Coach purchase

Hide "Become a coach" (one constant, `COACH_PURCHASE_READY = false`) in both flavors: the page takes real money and was never tested. Redeeming an invite code, linked coaches and an active Coach
account stay as they are. Don't change the web page or anything of Paddle: the account is shared with another product of Orest.

### 2.7 Release

v0.152.0, versionCode 198, old ID, old key, by the release rules in `CLAUDE.md`, `ZUDON-v0.152.0.apk`. `main` fast-forward as before. `docs/phone_test.md`:

1. The update installs by itself. Technical details shows the numbers.
2. Settings shows the date of the backup in the cloud. "Back up now" works without a question.
3. "Restore from backup" → same numbers as before, settings too.
4. Flight mode: Settings doesn't say "There is no backup yet".
5. "Become a coach" is gone.

Tell him clearly: **don't uninstall the old app**.

## 3. N2: the new app (new branch `zudon`, made from `manga` after N1)

- `applicationId` = `namespace` = `com.zudon.app`, in both flavors. The code moves from `com.saiyanstrong` to `com.zudon.app` with `git mv`, so that the history stays. Tests, androidTest and
  `app/schemas/...AppDatabase` too.
- Everything else with the old name: FileProvider authority (`${applicationId}.fileprovider`, read in the code from one place), the actions in `RestService`, `zudon.db`, DataStore, channel ids, WorkManager names,
  wake lock, classes, themes, files (`Saiyan…` → `Zudon…` or simply without a prefix). The constants of the stages (`SSJ1`, …) get the names of today's stages, also in the assets.
- **Must stay readable:** a backup made by v0.152.0. Names of JSON fields and of values stored in it don't change. Look at each stored enum before renaming its constants. A unit test decodes
  a small backup in the format of v0.152.0.
- Stay: bucket `backups`, tables and functions in Supabase, Paddle ids, web addresses, old entries in `docs/PROGRESS.md`, old specs, the clean-up of files with old names only where the new app
  could have such files (it can't: remove it).
- The migrations stay as they are. A fresh install starts at version 26.
- Version: 0.153.0, versionCode 199. A backup of the old app must never count as "newer".
- `CLAUDE.md`: package, structure, rules. `docs/PLAY_STORE.md`, `docs/privacy_audit.md` and `PRIVACY_POLICY.md` where they name the ID.
- After the rename: `git grep -i saiyan`. Every line that's left is in one of the groups above, or it's wrong. Give the list with numbers per group.
- Check the merged manifest and `output-metadata.json`: only `com.zudon.app`. It must be possible to install it next to the old app: no shared authority, permission or task name.

## 4. N3: the new key (branch `zudon`)

- `scripts/make_signing_key.ps1`: the same care as today (asks for the password twice, only this Windows user can read the files, never overwrites, cleans up after an error), but without old key and lineage.
  Folder `%USERPROFILE%\zudon-keys`, files `zudon-release.p12` and `zudon-release.password.txt`, alias `zudon-release`, `CN=ZUDON`. At the end SHA-1, SHA-256 and "copy this folder to a USB stick".
- Gradle signs `githubRelease` with it. It reads the folder from outside the repo. **No key = the release build stops with a clear message.** Never the old key, never a debug key. Debug builds and the compile check must work
  without the key.
- `playRelease` needs its own upload key and stops without it. Today the build type's key wins over the flavor's: fix that.
- `sign_release.ps1` and the lineage parts of `signing_tools.ps1` go away. `app/saiyanstrong.keystore` and `keystore.properties` aren't used any more in this branch: remove the keystore from the branch. It stays in `manga`
  for the old app.
- A new script `scripts/check_release_apk.ps1`: package `com.zudon.app`, version, not debuggable, certificate = the new key and **not** `59ae14f6…28c7`, and `check_apk_config.py`. Without a key it can't be tried on a real APK: say so.
- New release rules in `CLAUDE.md`.
- `docs/new_key_steps.md` for Orest, plain English, step by step: run the script, USB stick, where the SHA-1 goes in Google Cloud (a new Android client, package `com.zudon.app`; the old one stays until the old app is gone; the web client
  doesn't change).

Then stop, push the branch, and write in `CLAUDE.md` → "What's next": waiting for "key is made".

## 5. Later, not now

- **N5:** build, check and release v0.153.0. The updater of the old app finds it by itself and installs it as a second app. `manga` and `main` move to `zudon` only then.
- **N6:** first "Back up now" in the old app, then the new app: sign in, restore, compare the numbers. No workout in both. Uninstall the old app only when everything is there.
- After that: `delete-account`, his list of small visual fixes, a few friends, the Play Store.
