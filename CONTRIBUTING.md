# Contributing to Ad Skipper

Found a bug or have an idea? [Open an issue](https://github.com/anar-bastanov/ad-skipper-android/issues). For anything bigger than a small fix, please do so before you write code.

## Adding a language

Some buttons and messages in YouTube can only be recognized by their exact words. To add a language, these are needed:

| Text | Where it appears |
| --- | --- |
| Label of the three-dot button | On ad cards without an **X** |
| The entry that means "Dismiss" | In the menu of that button |
| Label of the close button | On "Sponsored" panels below the video |
| "Video paused. Continue watching?" and "Still watching? Video will pause soon" | At the bottom, when YouTube is about to pause |

Copy them from a real screen and not from a translation or YouTube's files, because those can differ. Labels of buttons are not visible, but TalkBack reads them out, and `adb shell uiautomator dump` lists them as `content-desc`.

Post the texts in an issue, or add them to [`TargetApp.kt`](app/src/main/java/com/anarbastanov/adskipper/TargetApp.kt) and [`AdHandlerTest.kt`](app/src/test/java/com/anarbastanov/adskipper/AdHandlerTest.kt) yourself. A language does not have to be complete, but the three-dot button and its "Dismiss" entry only work together.

## Code

If a YouTube update breaks a feature, the names and words to adjust are all in `TargetApp.kt`.

| File | Purpose |
| --- | --- |
| [`ClickerAccessibilityService.kt`](app/src/main/java/com/anarbastanov/adskipper/ClickerAccessibilityService.kt) | Receives events and decides when to look at the screen |
| [`AdHandler.kt`](app/src/main/java/com/anarbastanov/adskipper/AdHandler.kt) | Decides what to press and when to mute |
| [`AdTracker.kt`](app/src/main/java/com/anarbastanov/adskipper/AdTracker.kt) | Tells when an ad is over, even if it is hidden for a moment |
| [`AdCardDismisser.kt`](app/src/main/java/com/anarbastanov/adskipper/AdCardDismisser.kt) | Closes the ad cards that only have a menu |
| [`AdMuter.kt`](app/src/main/java/com/anarbastanov/adskipper/AdMuter.kt) | Mutes, and makes sure the sound always comes back |
| [`TargetApp.kt`](app/src/main/java/com/anarbastanov/adskipper/TargetApp.kt) | Names of the views in YouTube and YouTube Music |
| [`Updates.kt`](app/src/main/java/com/anarbastanov/adskipper/Updates.kt) | Looks for new versions and decides when to announce them |
| [`MainActivity.kt`](app/src/main/java/com/anarbastanov/adskipper/MainActivity.kt) | The settings screen |

Ad Skipper should only press what it clearly recognizes. Please avoid solutions that depend on positions on the screen, on the order of views or on a guess, and add a test for every change in behavior.

## Building

Open the project in Android Studio, or use the command line:

```sh
./gradlew assembleDebug             # build the app
./gradlew lint testDebugUnitTest    # check the code and run unit tests
./gradlew connectedDebugAndroidTest # run tests on a connected device or emulator
```

## Releasing

Pushing a version tag builds, signs and publishes that version on GitHub:

1. Set `appVersion` in [`app/build.gradle.kts`](app/build.gradle.kts) and commit it.

2. Tag the commit with the same version and push the tag:

   ```sh
   git tag v1.0.0
   git push origin v1.0.0
   ```

The [workflow](.github/workflows/release.yml) needs two repository secrets, under `Settings > Secrets and variables > Actions`:

| Secret | Value |
| --- | --- |
| `KEYSTORE_BASE64` | The keystore file, encoded as Base64 |
| `KEYSTORE_PASSWORD` | The password of the keystore, which is also the password of its key |
