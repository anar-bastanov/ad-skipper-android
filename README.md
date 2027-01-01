# Ad Skipper

Ad Skipper is a small Android app that deals with ads in **YouTube** and **YouTube Music**. It presses the skip button for you as soon as it appears, and keeps ads silent until then.

It runs quietly in the background, and only goes online to check for updates.

## Features

- **Skip ads** the moment YouTube allows it, in the full player, in fullscreen and in the miniplayer.
- **Mute ads** until they are skipped or over. The sound of your video comes back right after.
- **Close ad banners**, the cards that some ads leave on top of the video and the "Sponsored" panels that open below it.
- **Dismiss promotions**, such as Premium offers that slide in at the bottom.
- **Keep playing** when YouTube pauses to ask *"Video paused. Continue watching?"*. This one is off by default.
- **Check for updates** once a day, or whenever you like.

Each of these can be turned on or off, and so can YouTube and YouTube Music as a whole.

> [!CAUTION]
> **Sensitive apps (banking, finance, enterprise)**
>
> Some apps that handle sensitive information may refuse to open or function while an accessibility service is active. This is a security measure implemented by those apps.
>
> If you encounter this, open Ad Skipper and tap **Turn off** before using those apps. **Turn it back on** afterwards to continue skipping ads.

## Requirements

- Android 8.1 (API level 27) or newer
- The official YouTube app (`com.google.android.youtube`), YouTube Music app (`com.google.android.apps.youtube.music`), or both
- Accessibility permission in system settings

## Installation

1. **Download** the latest APK from [GitHub Releases](https://github.com/anar-bastanov/ad-skipper-android/releases/latest).

2. **Install** the APK on your device, and allow your browser to **install unknown apps** if prompted.

3. Launch the app and tap **Open settings**.

4. Tap **Ad Skipper** in the list and **turn it on**. Some phones, such as Samsung and Xiaomi, keep it one level deeper, under **Installed apps** or **Downloaded apps**.

5. **Enjoy YouTube** as usual.

Ad Skipper lets you know when a version with new features is out. You can also check yourself, under **Updates** at the bottom of the app. To **update**, download the new APK and install it over the old one. Your settings stay as they are.

If you encounter warnings or setup issues, **read below**.

## Troubleshooting

> [!WARNING]
> **Google Play Protect alerts**
>
> Because Ad Skipper uses the accessibility permission to detect and press buttons, **Play Protect** may show a warning such as "This app may be harmful". This is a generic warning shown for apps with this type of permission.
>
> If Play Protect blocks installation, you can choose **Install anyway** once you have verified you downloaded it from the official [GitHub Releases](https://github.com/anar-bastanov/ad-skipper-android/releases/latest).
>
> In rare cases Play Protect may continue to **block or remove** the app. You can temporarily **pause Play Protect scanning** in the Play Store (`Profile > Play Protect > Settings`), complete installation, and then **re-enable Play Protect** immediately afterwards.

> [!WARNING]
> **Restricted settings on Android 13+**
>
> On Android 13 and newer, Google blocks accessibility for apps installed outside the Play Store. If you see **"App was denied access"** or **"Controlled by Restricted Setting"**, follow these steps:
>
> 1. Try to turn on Ad Skipper once, so that Android shows the message above.
>
> 2. Open `Settings > Apps > Ad Skipper`. In the app, **Need help?** takes you there.
>
> 3. Tap the **three-dot menu** in the top-right corner and select **Allow restricted settings**.
>
> 4. Go back and turn on Ad Skipper.

## Limitations

- **Ads without a skip button** cannot be skipped. They are muted until they end.
- **Covered video:** Ad Skipper only sees ads while the app is visible. If you leave the app during an ad, or something covers it completely, such as the notification shade, the sound comes back after about two seconds.
- **Picture-in-picture:** ads can be muted but not skipped. Android does not let any app press buttons inside a picture-in-picture window. The sound comes back a few seconds after the ad.
- **Muting** affects all media sound, because Android has no way to mute a single app. If you turn the volume up during an ad, Ad Skipper leaves it alone until that ad is skipped or the ads are over.
- **Keep playing** recognizes the question by its words, so it only works when YouTube is in English or Azerbaijani.
- **YouTube Music:** ads are skipped and muted there, but closing banners and dismissing promotions only work in YouTube.
- **Cards on top of the video** close in any language. Cards with an **X** close directly; cards with only a three-dot menu open it for a moment to choose **Dismiss**, reading the button labels directly from YouTube's own resources.
- **"Sponsored" panels** are recognized by the label of their close button, so they too only close in English or Azerbaijani.

## Privacy

Ad Skipper is **open source** and collects no data. Nothing it sees on your screen ever leaves your device. It only goes online to ask GitHub for the latest version, once a day unless you turn that off, or when you tap **Check for updates**.

## How it works

Ad Skipper is an [accessibility service](https://developer.android.com/guide/topics/ui/accessibility/service). When something changes on the screen of YouTube, Android notifies it, and it looks for a few views by the names that YouTube itself gives them, such as `skip_ad_button`. Only the pause question, the "Sponsored" panels and the menu of ad cards have no names of their own to go by, so those are recognized by their exact words. It never taps at positions on the screen and never reads images or guesses. While no ad is playing, it does nothing between those notifications, so it barely uses any battery.

If a YouTube update breaks a feature, the names and words to adjust are all in [`TargetApp.kt`](app/src/main/java/com/anarbastanov/adskipper/TargetApp.kt).

| File | Purpose |
| --- | --- |
| [`ClickerAccessibilityService.kt`](app/src/main/java/com/anarbastanov/adskipper/ClickerAccessibilityService.kt) | Receives events and decides when to look at the screen |
| [`AdHandler.kt`](app/src/main/java/com/anarbastanov/adskipper/AdHandler.kt) | Decides what to press and when to mute |
| [`AdTracker.kt`](app/src/main/java/com/anarbastanov/adskipper/AdTracker.kt) | Tells when an ad is over, even if it is hidden for a moment |
| [`AdCardDismisser.kt`](app/src/main/java/com/anarbastanov/adskipper/AdCardDismisser.kt) | Closes the ad cards that only have a menu |
| [`TargetAppStrings.kt`](app/src/main/java/com/anarbastanov/adskipper/TargetAppStrings.kt) | Reads localized button labels from YouTube's own resources |
| [`AdMuter.kt`](app/src/main/java/com/anarbastanov/adskipper/AdMuter.kt) | Mutes, and makes sure the sound always comes back |
| [`TargetApp.kt`](app/src/main/java/com/anarbastanov/adskipper/TargetApp.kt) | Names of the views in YouTube and YouTube Music |
| [`Updates.kt`](app/src/main/java/com/anarbastanov/adskipper/Updates.kt) | Looks for new versions and decides when to announce them |
| [`MainActivity.kt`](app/src/main/java/com/anarbastanov/adskipper/MainActivity.kt) | The settings screen |

## Building

Open the project in Android Studio, or use the command line:

```sh
./gradlew assembleDebug             # build the app
./gradlew lint testDebugUnitTest    # check the code and run unit tests
./gradlew connectedDebugAndroidTest # run tests on a connected device or emulator
```

### Releasing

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

## License

Copyright &copy; 2025 Anar Bastanov  
Distributed under the [MIT License](http://www.opensource.org/licenses/mit-license.php).
