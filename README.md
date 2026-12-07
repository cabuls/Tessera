# Tessera

A clean logic-puzzle game for Android. No ads, no coins, no accounts, no network permission.

**Rules:** place one gem in every row, column and colored region. Gems can't touch, not even diagonally.

- Daily puzzle (8×8, the same for everyone on a given date) plus endless practice at 6×6 to 10×10
- Every puzzle is generated on the device and has exactly one solution
- Tap a cell to cycle × → gem → empty; drag to mark many × at once
- Clashing gems turn red and the rows, columns and regions they clash in are hatched
- Undo, clear, timer (pauses in the background), best time per size
- Light and dark theme

## Build

Open the folder in Android Studio and press Run, or from a terminal with the Android SDK installed:

```
./gradlew assembleRelease     # → app/build/outputs/apk/release/app-release.apk
./gradlew test                # puzzle generator tests
```

The release build is signed with the debug key so it installs directly by sideloading. Use your own key to publish on Play.

## Web version

`docs/index.html` is the same game as a single web page that runs in any browser, with no install.
To host it free: on GitHub, open Settings → Pages, set the source to "Deploy from a branch", choose branch `main` and folder `/docs`.
