# Changelog

Warranty Keeper changes, newest first.

## 1.0.1 — 2026-12-28

Releases now publish on their own, and each release includes a signed release APK as well as the debug APK.

What changed:
- A green push to main publishes the release automatically. The workflow checks for the version tag first. If the tag does not exist, it creates v<version> with both APKs and the release notes, then updates android-latest with the same two APKs.
- A tag is never moved or overwritten. A later push without a version bump runs the tests and builds, but publishes nothing.
- Each release now has two APKs: warranty-keeper-<version>-debug.apk for the in-app updater and warranty-keeper-<version>.apk as the signed release APK.
- The release APK and the debug APK use the same fixed project key committed in the repo, so both install over the 1.0.0 sideload build and over each other.
- The in-app updater keeps offering the debug APK, so it installs over the sideload build.

## 1.0.0 — 2026-12-28

First release of Warranty Keeper, a receipt and warranty tracker for home appliances and gadgets.

What you can do:
- Add an item with its name, shop, purchase date, optional price, warranty length in months, warranty end date, optional model or serial, and an optional note.
- The warranty end date is worked out from the purchase date plus the warranty length. You can set it by hand, and reset it to the calculated date at any time.
- Add two optional photos per item: a receipt photo and a photo of the item or its label. Take them with the system camera or choose them with the Android photo picker. Warranty Keeper needs no camera or storage permission.
- See your items in two tabs: In warranty and Expired. Both are sorted by warranty end date, soonest first. Each row shows the name, end date and days left.
- The home header says how many items end within your reminder lead time.
- Open an item to see every field and both photos. Edit it, or delete it with a confirmation. Deleting also removes its photos and reminder.
- Get one reminder before a warranty ends. Pick 7, 14, 30 or 60 days in Settings. The default is 30 days. Each item gets one reminder, once.
- Export a backup as one zip file with backup.json and your photos. Import it to replace all current data. Both use the Android file picker.
- Check GitHub for a new version in About, read the release notes, and install the APK from inside the app.
- Read what's new offline from the changelog in About.

Permissions:
- Notifications: sends the one reminder you ask for.
- Internet: used only to check GitHub Releases for a new version and download its APK.
- Install apps: lets Warranty Keeper hand a downloaded update to Android's installer.
- Restore reminders: puts a pending reminder back after the phone restarts or the app is updated.

Privacy and limits:
- No account, no server of ours, no ads, no analytics and no AI.
- Items and photos stay on the phone. Automatic cloud backup is off.
- Reminders use Android's alarm scheduler, not exact alarms. A reminder can arrive a little late when the phone is asleep.
- Not in this version: home screen widget, cloud sync, accounts, ads, analytics and AI.
