# ZUDON Privacy Policy

<!-- TODO before the Play Store: an e-mail address from Orest under "Contact", and who is responsible (name and country). -->
<!-- The same text is in docs/privacy.html. Change both. How the button for deleting comes in: docs/deploy_delete_account.md, step 5. -->

*Last updated: 30 December 2026*

ZUDON ("the app") is a training log for powerlifting. This page says what data the app has, where it is, and what you can do about it.

## The short version

- **Your training is on your phone.** The app works without an account and without internet.
- **Your videos are measured on your phone.** The app never uploads them. They leave the phone only when you share one, or with your phone's own Android backup (see below).
- **No ads, no tracking, no analytics.** Nothing is sold.
- **A backup in the cloud is optional.** It exists only if you sign in with Google.

## On your phone

- **Your training:** workouts, sets, kg, reps, RPE, notes, templates, programs, records and power.
- **Your body:** bodyweight and body measurements, only if you enter them. They are used to calculate DOTS, work and range of motion.
- **Videos you save:** a trimmed copy without sound, a small picture, and the measured bar path. Also videos you filmed to analyse later. They are in the app's own storage, where other apps can't read them.
- **Settings**, and the last crash report. The app shows a crash report to you; it is sent to nobody.

### Camera

The app asks for the camera when you open the screen for filming a set. It films without sound and never asks for the microphone. If you say no, you can still pick a video from your gallery, and everything else works.

### Videos from your gallery

You pick a video in your phone's gallery app or in Android's file list. The app sees only the video you picked, not your gallery. It works on a copy of it. If you don't save the analysis, the app deletes the whole recording or copy later, when it starts again.

### Motion sensors

While you film, the app reads the phone's motion sensors to correct shake and to see if the phone is level. This is used only to measure the video.

### When something leaves the phone because you share it

Share cards, exported tables, videos with the bar path and reports about a tracking problem go only to the app or person you choose. A report has the measured numbers, the app version, your phone's model and its Android version. The video is in it only if you tick that. A video you save to the gallery can be seen by other apps that may read your gallery.

### Android's own backup

Android can back up apps to your Google account, if this is switched on in your phone's settings, and can copy them to a new phone. ZUDON allows this. Such a backup can have your training, your body data, your settings, your sign-in and your saved videos in it. Google stops the backup of an app that has more than 25 MB of data, so with saved videos there is often none. Videos waiting to be analysed are not included. This backup is between you and Google; we can't see it. You can switch it off in your phone's settings.

## In the cloud, only if you sign in

You sign in with Google. The app gets your e-mail address, your name and the address of your profile picture, never your password. Your account is kept by **Supabase**, the company that runs our database and storage.

A backup is uploaded when you tap "Back up now" and, on Wi-Fi, after a workout or after you change the exercise of a saved video. It is one file with:

- your workouts, sets, notes, templates, programs and records,
- your bodyweight and body measurements,
- the numbers measured from your videos, but **not the videos or pictures**,
- your settings, like rest times, sounds and the look.

The file is sent encrypted (HTTPS). Only your account can open it, and a coach you accepted (see below). As the operator of the storage, we could technically open it too.

When you sign in and when you open Settings, the app looks whether there is a backup, and from when. A new backup replaces the old one; one that was made by another phone or another install only after you say yes. Signing out stops new backups, but doesn't delete the last one.

## Coach mode, only if you use it

- **You enter a coach's code:** after you confirm, that coach sees your name or e-mail address and can read your training from your backup until you remove the link in Settings → Coach mode. The backup file also has your bodyweight and body measurements in it. You see the coach's name or e-mail address, and the coach can send you templates.
- **You become a coach:** you pay on a web page with **Paddle**, which sells the subscription. The app sees no card data. The page gives Paddle the number of your ZUDON account. We get back from Paddle whether the subscription is running, until when, and its numbers at Paddle. For the rest, Paddle's own privacy policy applies.

## Other connections to the internet

- **Exercise descriptions:** when you open the page of an exercise, the app may load a public file with descriptions from GitHub.
- **Updates** (only the version from GitHub, not the one from Google Play): the app asks GitHub if there is a new version, and downloads it when you tap it.

Nothing about you is sent with these. As with every web page, GitHub sees your internet address. The web pages of ZUDON are on GitHub too.

## Permissions

| Permission | Why |
|---|---|
| Camera | To film a set. Asked when you open that screen. |
| Internet and network state | Sign-in, backup, coach mode, exercise descriptions, updates. |
| Notifications | Rest timer with the phone locked, and new recaps. You can say no. |
| Foreground service (health), keep awake | So a rest ends on time with the phone locked. It reads no health data. |
| Motion sensors at full speed | To correct shake while filming. |
| Vibration | End of a rest, the end of a workout, and warnings. |
| Start after a restart | Android's scheduler needs it for planned backups and recaps. |
| Install apps (only the version from GitHub) | To install an update you downloaded in the app. |

The app never asks for your location, contacts, microphone, messages or calls.

## Deleting your data

- **On the phone:** uninstall the app. Videos you saved to your gallery or shared stay where they are.
- **In the cloud:** ask us to delete your account and your backup, see [Delete your account](https://themammoth.github.io/ZUDON/delete-account.html). Uninstalling doesn't delete them.
- **Without an account** there is nothing in the cloud.

We keep the backup and the account until you ask for deletion.

## Children

ZUDON is not made for children, and we don't knowingly collect data from them.

## Changes

When this text changes, the date at the top changes too. Big changes are also in the notes of a release.

## Contact

Questions and requests: https://github.com/TheMammoth/ZUDON/issues

Don't write personal data there: it's public.
