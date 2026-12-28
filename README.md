# Family Health Record - Android Studio project

Same source as APK 6.0 (package `com.tsi.kidsmed`), set up to build the signed Android App Bundle (AAB) that Google Play requires.

**Status: not build-tested.** Gradle and Maven hosts are blocked in the environment that produced this project, so the Gradle build has never run. What was checked: the resources compile under `aapt2`, the Java sources compile with `javac` against API 23, and the 7,866 unit tests pass. Expect to fix small sync errors on the first open.

## New in 6.0: fill the medicine form from a prescription
- "Paste prescription text" works in every build: paste text copied from Google Lens or Google Photos, and the app fills the name, type, dose, how often, food timing and days.
- "Scan a prescription photo" appears only in this Gradle build. It reads the photo on the phone with Tesseract4Android (JitPack, version 4.9.0) and the English language file in `app/src/main/assets/tessdata`. The sideload APK built outside Gradle has no scanner, so the button is hidden there.
- Nothing is sent anywhere. The manifest removes the INTERNET permission on purpose. After the first build run `aapt2 dump permissions` on the APK and confirm INTERNET is absent.
- The reading is a suggestion: every field is filled only from what the text says, and the user checks it before saving.
- `TesseractOcr.java` and the Gradle dependency are the untested parts. If the sync cannot find the library, check that `https://jitpack.io` is reachable and the version still exists.

## Build on GitHub (no local setup)
Push this folder to a private repository. Open the Actions tab, choose Build Android, then Run workflow. When it finishes, download `FamilyHealthRecord-test-apk` from the run page. That APK is signed with a temporary test key: back up, uninstall the old app, install, then restore. To get an APK that updates in place and the Play bundle, add the four repository secrets named at the top of `.github/workflows/build.yml`. The workflow fails if the APK contains the internet permission.

## Open and build
1. Install Android Studio (Narwhal 3 or newer) with JDK 17 or newer. Open this folder.
2. Let Gradle sync. Install SDK Platform 36 when prompted. The wrapper uses Gradle 8.13 with Android Gradle Plugin 8.13.0.
3. Run on a real phone first (Run > app).
4. Copy `keystore.properties.example` to `keystore.properties`, fill in your key, then Build > Generate Signed App Bundle, or run `gradlew bundleRelease`.
5. The bundle appears under `app/build/outputs/bundle/release/`.

## Decide before the first upload
- `applicationId` in `app/build.gradle`. It cannot change after publishing. `namespace` stays `com.tsi.kidsmed`.
- Content provider authorities `com.tsi.kidsmed.share` and `com.tsi.kidsmed.camera` are fixed in the Java code and manifest. They only matter if another app with the same authorities is installed. If you rename the package and want to install beside the old APK, change both authorities in the two provider classes and the manifest together.
- Signing: enrol in Play App Signing. To let current sideloaded users update in place, upload the existing key as the app signing key; otherwise they must reinstall and restore a backup.

## API 36 changes already made
- Edge-to-edge: `Insets.java` pads every screen's root view by the system bar insets (a no-op below Android 15).
- Predictive back: the manifest sets `enableOnBackInvokedCallback="false"` so `onBackPressed` handling in `BaseActivity` still runs. Migrate to `OnBackInvokedCallback` before Android removes the opt-out.

## Still to do before release
- Real-device tests with `targetSdk 36`: reminders (exact alarm permission off by default), notifications denied, back gestures on forms, keyboard over docked Save bars, camera and PDF sharing.
- Tamil text review by a native speaker.
- Consider SQLCipher for the database (currently plain SQLite).
- Never commit or share `keystore.properties`, `*.jks` or `keystore.pass`.
