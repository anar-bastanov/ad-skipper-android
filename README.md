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
- **YouTube Music:** ads are skipped and muted there, but closing banners and dismissing promotions only work in YouTube.
- **Cards without an X** can only be closed from their three-dot menu, so you may see it open for a moment.
- **Languages:** some features only work when YouTube is in a [supported language](#supported-languages).

## Supported languages

Most features work whatever language YouTube is in. These three have to recognize exact words, so they only work in the languages below and do nothing in any other:

- Closing cards that only have a three-dot menu
- Closing "Sponsored" panels
- Keep playing

**Languages:** English, Azerbaijani

Yours is missing? You can help to [add it](CONTRIBUTING.md#adding-a-language).

## Privacy

Ad Skipper is **open source** and collects no data. Nothing it sees on your screen ever leaves your device. It only goes online to ask GitHub for the latest version, once a day unless you turn that off, or when you tap **Check for updates**.

## How it works

Ad Skipper is an [accessibility service](https://developer.android.com/guide/topics/ui/accessibility/service). When something changes on the screen of YouTube, Android notifies it, and it looks for a few views by the names that YouTube itself gives them, such as `skip_ad_button`. Only the pause question, the "Sponsored" panels and the menu of ad cards have no names of their own to go by, so those are recognized by their exact words. It never taps at positions on the screen and never reads images or guesses. While no ad is playing, it does nothing between those notifications, so it barely uses any battery.

## Contributing

Bug reports, ideas and new languages are welcome. [`CONTRIBUTING.md`](CONTRIBUTING.md) explains how the code is organized, how to build it and how to add a language.

## License

Copyright &copy; 2025 Anar Bastanov  
Distributed under the [MIT License](http://www.opensource.org/licenses/mit-license.php).
