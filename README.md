# Tessera

A clean logic-puzzle game for Android and the web. No ads, no coins, no accounts, no internet use.

**Rules:** place one animal in every row, column and colored region. Animals can't touch, not even diagonally.

- Daily puzzle (8×8, the same for everyone on a given date, in the app and on the web) plus endless practice from 6×6 to 12×12
- Every puzzle is generated on the device, double-checked, and has exactly one solution
- Tap a cell to cycle × → animal → empty; drag to mark (or erase) a line of ×, with a buzz for each square
- "Only allow correct animals": a wrong guess gets a red × and adds 10 seconds
- Auto ×, Hint, Undo, Clear, timer (can be hidden), best time per size
- Six animals (cow, chipmunk, bat, panda, frog, beaver) and ten celebrations
- The daily keeps your unfinished practice puzzle aside; unfinished puzzles are saved on the device
- Light and dark theme

## Android app

The app is native Kotlin and Jetpack Compose (`app/`). It does not use the web page.

```
./gradlew assembleRelease     # installable APK → app/build/outputs/apk/release/app-release.apk
./gradlew bundleRelease       # Play Store bundle → app/build/outputs/bundle/release/app-release.aab
./gradlew testDebugUnitTest   # puzzle tests, and screenshots of the screens in app/build/shots
```

The engine test checks that the app makes exactly the same boards as the web version.

### Publishing on Google Play

1. Make an upload key once (keep the file and passwords safe, outside this repo):
   `keytool -genkeypair -v -keystore tessera-upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000`
2. Create `keystore.properties` next to this README (git ignores it):
   ```
   storeFile=/full/path/to/tessera-upload.jks
   storePassword=...
   keyAlias=upload
   keyPassword=...
   ```
3. Run `./gradlew bundleRelease` and upload the `.aab` in the Play Console.

Without `keystore.properties`, release builds are signed with the debug key, which is fine for testing but not for Play.

- App ID: `io.github.cabuls.tessera` (it can't change after the first upload)
- Privacy policy: https://cabuls.github.io/Tessera/privacy.html
- Store icon: `store/play-icon-512.png`
- Raise `versionCode` in `app/build.gradle.kts` for every new upload

## Web version

`docs/index.html` is the same game as a single web page. It is hosted with GitHub Pages from the `/docs` folder on `main`:
https://cabuls.github.io/Tessera/

## Credits

The Figtree typeface is by the Figtree Project Authors, under the SIL Open Font License (`licenses/Figtree-OFL.txt`).
