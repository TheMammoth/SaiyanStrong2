# Play Store distribution

SaiyanStrong ships on two channels from one codebase: sideloaded APKs via GitHub
Releases (`github` flavor) and the Play Store (`play` flavor). They share the same
`applicationId` (`com.saiyanstrong`) and the same versionCode/versionName stream —
this is the same app, not two separate products.

**What differs between flavors:**
- `BuildConfig.DISTRIBUTION` — `"github"` or `"play"`, gates all self-update UI/logic
  (HomeViewModel, HomeScreen, SettingsScreen, SettingsViewModel).
- `REQUEST_INSTALL_PACKAGES` permission — declared only via
  `app/src/github/AndroidManifest.xml`, never present in a `play` build. Play policy
  forbids apps from self-updating; a Play-distributed APK requesting this permission is
  itself a policy red flag independent of whether the code path is reachable.
- Signing — `github` (and `debug`) use `signingConfigs["release"]` from
  `keystore.properties`. `play` uses `signingConfigs["playRelease"]` from
  `play-keystore.properties` (gitignored, not yet created — falls back to the GitHub
  keystore locally until it exists). **Never let a real Play Console upload happen
  signed with the GitHub keystore** — create the dedicated `play-keystore.properties`
  first.

**Before actually submitting to Play Console** (none of this has been done — this
sprint only prepared the local build/config/docs side):
1. Generate a dedicated upload keystore, create `play-keystore.properties` from it
   (same 4 keys as `keystore.properties`: storeFile/storePassword/keyAlias/keyPassword).
2. Build the App Bundle Play actually wants: `.\gradlew bundlePlayRelease` →
   `app/build/outputs/bundle/playRelease/app-play-release.aab`.
3. Host `PRIVACY_POLICY.md` somewhere with a real URL (GitHub Pages works; Play Console
   wants an actual webpage, not a raw-file link) and paste that URL into Play Console's
   privacy policy field.
4. Fill in the Data Safety form using `PRIVACY_POLICY.md` as the source of truth for
   what's collected/shared.
5. Add an in-app + web-reachable account/data deletion flow before submitting if the
   app will support Google Sign-In in the listed build — Play's Account Deletion
   policy requires this for any app offering sign-in, and SaiyanStrong doesn't have a
   self-service delete-my-backup flow yet (see Sprint 21 KNOWN GAP above).
6. Upload store assets: `store/play_store_icon_512.png` (hi-res icon) + screenshots
   (not yet captured — need a device/emulator) + `store/LISTING.md` copy.
7. Do a real install-and-test pass of a `playRelease` build on a device before
   submitting — this has not been done from Claude Code this session.
8. Fill in the foreground service form in Play Console (App content): type `health`, for the
   rest timer that runs while the phone is locked (`util/rest/RestService.kt`). Google asks
   for a description and a short video of it.
