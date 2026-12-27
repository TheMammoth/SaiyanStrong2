# Play Store distribution

ZUDON ships on two channels from one codebase: sideloaded APKs via GitHub
Releases (`github` flavor) and the Play Store (`play` flavor). They share the same
`applicationId` (`com.zudon.app`) and the same versionCode/versionName stream —
this is the same app, not two separate products. The first version with this ID is v0.153.0 (GitHub only).
The two channels have different keys, so a phone with the GitHub version can't update to the Play version:
back up, uninstall, install from Play, sign in, restore.

**What differs between flavors:**
- `BuildConfig.DISTRIBUTION` — `"github"` or `"play"`, gates all self-update UI/logic
  (HomeViewModel, HomeScreen, SettingsScreen, SettingsViewModel).
- `REQUEST_INSTALL_PACKAGES` permission — declared only via
  `app/src/github/AndroidManifest.xml`, never present in a `play` build. Play policy
  forbids apps from self-updating; a Play-distributed APK requesting this permission is
  itself a policy red flag independent of whether the code path is reachable.
- Signing — `githubRelease` uses the key in `%USERPROFILE%\zudon-keys` (`docs/new_key_steps.md`), `playRelease` its own
  upload key from `play-keystore.properties` (gitignored, not made yet). Without its key a release build stops; no build takes
  the key of the other channel. Debug builds use Android's debug key.

**Before actually submitting to Play Console** (none of this has been done — this
sprint only prepared the local build/config/docs side):
1. Generate a dedicated upload keystore outside the repo, create `play-keystore.properties` from it
   (storeFile with the full path, storePassword, keyAlias, keyPassword). With Play App Signing the installed app has Google's key: its SHA-1
   also needs an Android client in Google Cloud, or Google sign-in doesn't work in the Play version.
2. Build the App Bundle Play actually wants: `.\gradlew bundlePlayRelease` →
   `app/build/outputs/bundle/playRelease/app-play-release.aab`.
3. Privacy policy field: `https://themammoth.github.io/ZUDON/privacy.html` (online since v0.150.0, served from
   `docs/` of `main`; same text as `PRIVACY_POLICY.md`). Still missing in it: an e-mail address and the name of who is responsible.
4. Fill in the Data Safety form with the draft in `docs/privacy_audit.md`.
5. Account deletion (required for an app with sign-in): built in v0.150.0, but switched off. Do the steps in
   `docs/deploy_delete_account.md`. Web address for the form: `https://themammoth.github.io/ZUDON/delete-account.html`.
6. Upload store assets: `store/play_store_icon_512.png` (hi-res icon) + screenshots
   (not yet captured — need a device/emulator) + `store/LISTING.md` copy.
7. Do a real install-and-test pass of a `playRelease` build on a device before
   submitting — this has not been done from Claude Code this session.
8. Fill in the foreground service form in Play Console (App content): type `health`, for the
   rest timer that runs while the phone is locked (`util/rest/RestService.kt`). Google asks
   for a description and a short video of it.
