# Tube Tint – color-sort puzzle for Android (native Kotlin)

Tap a tube to lift it, tap another to pour. A pour works when the target tube is empty or its
top color matches, and has room. Sort every color into its own full tube.

* 50 levels, rising difficulty (3 -> 11 colors; levels 36-50 start with only 1 empty tube)
* Coins, Undo (10), Extra tube (50, once per level), level map, sound toggle
* Original art drawn in code (no image files); sound effects synthesized in code (no audio files)
* AdMob placeholders with Google TEST IDs: banner (map + game), interstitial (every 3rd level
  completed), rewarded (the "▶ +50" button gives 50 coins)

## Run it (Windows)
1. Install Android Studio (latest stable): https://developer.android.com/studio
2. Unzip the project. In Android Studio: File > Open > pick the `TubeTint` folder. Choose "Trust".
3. Wait for "Gradle sync" to finish (first time downloads Gradle 8.9 and libraries; needs internet).
   If it asks to install Android SDK Platform 35, click Install/Accept.
   If it suggests upgrading the Android Gradle Plugin, you can click "Remind me later".
4. Run on your phone:
   * Phone: Settings > About phone > tap "Build number" 7 times > back > Developer options >
     turn on USB debugging.
   * Plug the phone into the PC with USB, tap "Allow" on the phone.
   * Pick your phone in the device drop-down at the top of Android Studio, press the green Run button.
   Or use the emulator: Tools > Device Manager > Create Device (Pixel, API 35) > Run.
5. Test ads show a "Test Ad" label. That's normal.

APK to share: Build > Build Bundle(s) / APK(s) > Build APK(s). It lands in `app/build/outputs/apk/debug/`.

## Build WITHOUT Android Studio (GitHub Actions, free cloud build)
1. Create a free GitHub account and a new repository (e.g. `tubetint`).
2. Upload the CONTENTS of the `TubeTint` folder (not the folder itself) so `app/`, `build.gradle.kts`
   and `.github/` sit at the repo root. If the hidden `.github` folder does not upload, use
   Add file > Create new file, name it `.github/workflows/build.yml`, and paste `build.yml` from this zip.
3. Open the repo's Actions tab > "Build APK" > Run workflow (it also runs on every push to `main`).
4. When the run turns green, open it and download `TubeTint-debug-apk` from Artifacts. Unzip, copy
   `app-debug.apk` to your phone, and install it (allow "Install unknown apps" for your file manager).
If the run fails, open the failed step and copy the red error text.

## Files
```
app/src/main/java/com/example/tubetint/
  MainActivity.kt    level map, coins, sound toggle
  GameActivity.kt    gameplay screen, buttons, win dialog, ad triggers
  GameView.kt        Canvas drawing + touch + animations
  GameState.kt       rules: pour, undo, extra tube, win/stuck checks
  LevelGenerator.kt  parses LevelData
  LevelData.kt       50 generated levels (all proven solvable)
  AdManager.kt       AdMob banner / interstitial / rewarded (TEST IDs)
  Prefs.kt           saved coins/progress/sound + all economy numbers (Economy object)
  Sfx.kt             synthesized sound effects
tools/gen_levels.py  regenerates LevelData.kt (python3 tools/gen_levels.py)
```

## Tweaking
* Prices, rewards, interstitial frequency: `Economy` in `Prefs.kt`.
* Level difficulty: `colors_for()` / `empty_for()` / `CANDIDATES` in `tools/gen_levels.py`, then re-run it.
* Colors: `PALETTE` in `GameView.kt`. Look: `bg_gradient.xml`, `drawTube()` in `GameView.kt`.
* Turn all ads off while developing: `ADS_ENABLED = false` in `AdManager.kt`.

## Before you publish (checklist)
1. Create an AdMob account + app; put your real App ID in `AndroidManifest.xml` and your three real
   ad unit IDs in `AdManager.kt` (BANNER_ID, INTERSTITIAL_ID, REWARDED_ID). Never tap your own live ads.
2. Change `applicationId` (and package name) in `app/build.gradle.kts`.
3. Add Google's User Messaging Platform (consent form) for EU/UK users.
4. Host a privacy policy; fill in Play Console "Data safety" and "Ads" declarations.
5. Bump `targetSdk` to whatever Play currently requires; build a signed App Bundle
   (Build > Generate Signed App Bundle), and replace the launcher icon with your own artwork.

## Optional: recorded "wow" voice on level complete
Add a short clip (under 2 seconds) named `win_wow.mp3` (or `.ogg` / `.wav`) to `app/src/main/res/raw/`.
Use your own voice recording or a clip whose licence allows commercial use. Never use clips from movies or memes.
If the file is absent, the game just plays the synthesized fanfare. To change when the voice starts,
edit the `450L` delay in `GameActivity.handleWin`.

## Version 7 notes
- Package name (applicationId): `com.nayanfulmali.tubetint` (permanent once published). Code namespace stays `com.example.tubetint`.
- compileSdk/targetSdk 36, Android Gradle Plugin 8.9.1, Gradle 8.11.1.
- Progress (coins, level) is restored after reinstall through Android Auto Backup (only `tube_tint.xml` is backed up).

## Version 8 notes (Play Store preparation)
- EU/UK consent form (Google UMP) before any ad request; "Privacy settings" button where required.
- Adaptive launcher icon; store graphics in `store_assets/` (regenerate with `make_assets.py`).
- Privacy policy page in `docs/` (publish with GitHub Pages: Settings > Pages > main / docs).
- Signed release bundle: Actions > "Build signed AAB" (needs 4 repository secrets: KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD).
- Still TEST ad IDs on purpose. Swap for real IDs only in the production build.

## Version 10 notes
- Logo (one tube pouring into another, deep-indigo background with the game's liquid colours). Adaptive icon layers live in `res/mipmap-xxxhdpi/`; the artwork is fitted inside the circular safe zone so every launcher mask shows it whole.
- Play Store graphics: `store_assets/icon_512.png`, `store_assets/feature_graphic_1024x500.png` (sources in `store_assets/logo_source/`).
- Includes the v9 AdManager fix (test ads start without the consent check while Google's sample IDs are used).

## Version 11 notes
- Final logo colours: deep indigo background, pink / orange / yellow / teal / green / blue liquids. Sources: `store_assets/logo_source/`.
