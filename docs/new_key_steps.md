# The key of the new app, step by step

For Orest. About 15 minutes. You do this once.

The key is what tells Android "this update is really from us". **If the key or its password is lost, there can never be an update of the app again.** So: make it, copy it, then tell me.

**Don't uninstall the old ZUDON app.** Your videos and your data are still in it.

## 1. Make the key

1. Think of a password: at least 12 characters, only plain letters, digits and signs, no spaces. Write it down on paper.
2. Open PowerShell in the project folder. Be on the branch `zudon`: `git switch zudon`
3. Run: `.\scripts\make_signing_key.ps1`
   If Windows says that scripts are blocked: `powershell -ExecutionPolicy Bypass -File .\scripts\make_signing_key.ps1`
4. Type the password twice. You don't see it while typing.
5. At the end you see two lines, `SHA-1:` and `SHA-256:`. Leave the window open, you need the SHA-1 in step 3.

If something goes wrong, the script says what, and nothing is left behind. It never overwrites a key that is already there.
Type the password only in that window. Never send it to me or to anybody.

## 2. Copy it to a USB stick

1. Open the folder `C:\Users\User\zudon-keys`. There are two files in it: `zudon-release.p12` and `zudon-release.password.txt`.
2. Copy the whole folder to a USB stick. Better two sticks, in two places.
3. Not into OneDrive, Google Drive, the project folder, a chat or an e-mail.

## 3. Tell Google about the new app

Without this, "Sign in with Google" doesn't work in the new app.

1. Open <https://console.cloud.google.com/apis/credentials>. At the top, pick the same project that the old app uses.
2. "Create credentials" → "OAuth client ID".
3. Application type: **Android**. Name: `ZUDON new app`.
4. Package name: `com.zudon.app`
5. SHA-1: copy the one from the PowerShell window.
6. "Create". You don't need to download anything.

Leave the rest as it is:
- The old Android client (`com.saiyanstrong`) stays until the old app is gone from your phone.
- The **web** client doesn't change. Nothing changes in Supabase either.

## 4. Tell me "key is made"

Then I build the new app, check it with `scripts/check_release_apk.ps1` and release it as v0.153.0. Don't send me the password or the files.

## What comes after that

Not yet, only so that you know:
1. In the old app: "Back up now". Technical details: take a screenshot of the numbers.
2. The old app finds v0.153.0 and installs it as a **second** app. Both have the same name and the same icon. The new one is the empty one; Technical details says `com.zudon.app`.
3. In the new app: sign in, "Restore", compare the numbers.
4. From then on train only in the new app. The old app stays on the phone until everything is right. The videos stay in the old app: save the ones you want to keep to the gallery first.
