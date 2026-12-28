# Warranty Keeper

Warranty Keeper is a private, phone-first receipt and warranty tracker for home appliances and gadgets. Add each item, keep a receipt photo and a photo of the item or its label, and see which warranties end soon. Get one reminder before a warranty ends.

It is a standalone Android app for one person on their own phone. There are no accounts, no server of ours, no ads, no analytics and no AI. Everything stays on the phone and is exportable.

## What it does

- **Items:** name, shop, purchase date, optional price, warranty length in months, warranty end date, optional model or serial, optional note.
- **End date:** worked out from purchase date plus warranty months, with month-end clamping (31 January + 1 month is 28 or 29 February). You can set it by hand and reset it to the calculated date.
- **Photos:** two optional slots per item, receipt and item/label. Taken with the system camera or picked with the Android photo picker. No camera or storage permission is needed.
- **Home:** In warranty and Expired tabs, each sorted by warranty end date, soonest first. Each row shows name, end date and days left. A small header says how many items end within the reminder lead time.
- **Detail:** every field, both photos, edit, and delete with confirmation. Delete also removes photos and cancels the reminder.
- **Reminders:** one per item, at 9am local time on end date minus the lead time. Pick 7, 14, 30 or 60 days in Settings (default 30). If the window has already started when you add an item, the reminder runs shortly after. Once sent, it never sends again, even if you edit the item.
- **Backup:** export one zip with `backup.json`, settings and the photos. Import validates the whole zip first, then replaces current data after you confirm.
- **About:** check GitHub Releases for a newer version, read its notes, download and install it. Read what's new offline from the bundled `CHANGELOG.md`.
- **Not in this version:** no home screen widget.

## Design and build

- Kotlin, Jetpack Compose, Material 3, Room and DataStore.
- Package `com.mangotini.warranty`, version 1.0.1, build 2 (`versionCode` 2).
- `minSdk` 26, `compileSdk` and `targetSdk` 36.
- No Firebase.
- GPL-3.0. See `LICENSE`.

## Permissions

Warranty Keeper asks for four permissions and explains each one in About:

| Permission | Why it is used |
| --- | --- |
| `POST_NOTIFICATIONS` | Sends the one reminder per item that you ask for. Android 13 and up shows a system prompt after a plain in-app sentence. |
| `INTERNET` | Used only to check GitHub Releases for a new version and download its APK. No item, photo or backup data is sent. |
| `REQUEST_INSTALL_PACKAGES` | Lets Warranty Keeper hand its own downloaded update to Android's installer. Nothing installs without your confirmation. |
| `RECEIVE_BOOT_COMPLETED` | Restores a pending reminder after the phone restarts or the app is updated. It sends no notification itself. |

No camera, storage, location or exact-alarm permission is used. The system camera writes to a private app cache file through a `FileProvider`. The system photo picker returns a content URI. Backups use the Android file picker. Reminders use one inexact system alarm per item (`AlarmManager.setAndAllowWhileIdle`), so they can arrive a little late when the phone is asleep. A boot receiver, an app-update receiver and a clock-change receiver call the same reschedule step.

## Updates and releases

The only network use is the update check:

- The app reads `https://api.github.com/repos/dirtymangotini-byte/warranty-keeper-android/releases`.
- It picks the newest release tagged `v<version>` and reads the fixed first line in the release notes, `Version X · build N`. `N` is the APK `versionCode` (the build number). It compares that with the installed `versionCode`.
- It ignores `android-latest` when a versioned release exists. `android-latest` is a catch-up page that holds only the newest APK.
- Before opening Android's installer, the downloaded APK is checked for the right package name, a version not lower than the installed one, and the same signing certificate.

Every version gets one release tagged `v<version>` with two APKs:

- `warranty-keeper-<version>-debug.apk` is the debug APK. The in-app updater offers this file, so it installs over the sideload build.
- `warranty-keeper-<version>.apk` is the signed release APK, built from the `release` build type.

Both APKs are signed with one fixed project key committed at `app/warranty-keeper-debug.keystore`. This is a key for sideloaded builds only, not a Play Store upload key. The same key is used for every release and for both build types, so updates install over the old app and the release APK installs over the debug APK. `android-latest` holds the same two APKs for the newest version. A version tag is never moved.

## Continuous integration

`.github/workflows/android.yml` runs:

1. **Build:** unit tests, Android lint, the debug APK and the signed release APK.
2. **Emulator UI journey:** Android API 36 on a Pixel 6 profile, running `connectedDebugAndroidTest`.
3. **Publish release:** runs by itself after a green push to `main`. It checks whether the tag `v<version>` exists. If the tag exists, it publishes nothing and changes nothing. If the tag does not exist, it creates `v<version>` with both APKs and the release notes, then updates `android-latest` with the same two APKs.

To publish a new version, bump `versionName` and `versionCode` in `app/build.gradle.kts`, update `CHANGELOG.md`, and push to `main`. No manual step is needed. A later push with the same version runs the build and emulator checks, then the publish job finds the existing tag and skips both release steps, so nothing is published or changed.

## Build locally

You need JDK 17, Gradle 8.11.1 and Android SDK platform 36 with build-tools 36.0.0.

```bash
gradle testDebugUnitTest lintDebug assembleDebug assembleRelease
```

The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`. The signed release APK is at `app/build/outputs/apk/release/app-release.apk`. Both use the same fixed project key.

## Tests

- Unit tests cover warranty date maths, money parsing, reminder timing, list sorting, backup JSON validation, update comparison and changelog parsing.
- The emulator journey adds an item with a test photo, checks the tabs, opens and edits the item, exports a backup, deletes the item, imports the backup and opens the restored item. A test-only photo source feeds a real JPEG into the same save path. The real system camera and photo picker need a check on a phone.

## Backup format

A backup is a zip file:

```
backup.json
photos/<photo-name>.jpg
```

`backup.json` has `format: "warranty-keeper-backup"`, `formatVersion: 1`, exported time, reminder settings and an `items` array. Dates are ISO calendar dates (`YYYY-MM-DD`). Prices are stored as whole minor units plus a three-letter currency code. Import rejects unknown format versions, path traversal, non-JPEG photos, oversized entries, duplicate IDs and missing photos before changing any local data.

## Licence

Warranty Keeper is free software under the GNU General Public License v3.0. See `LICENSE`.
