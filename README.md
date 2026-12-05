<p align="center">
  <img src="branding/perseid.svg" alt="Perseid icon" width="120">
</p>

<h1 align="center">Perseid</h1>

<p align="center">Save video and audio for offline use on Android, privately.</p>

<p align="center">
  <a href="https://github.com/MyOwnware/perseid/releases/latest"><img src="https://img.shields.io/github/v/release/MyOwnware/perseid?label=release" alt="Latest release"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-blue" alt="GPL-3.0 license"></a>
  <a href="#install-and-update"><img src="https://img.shields.io/badge/Android-10%2B-green" alt="Android 10 and later"></a>
  <a href="PRIVACY.md"><img src="https://img.shields.io/badge/privacy-no%20tracking-121417" alt="No tracking"></a>
</p>

<p align="center">
  <strong><a href="https://github.com/MyOwnware/perseid/releases/latest">Download the APK</a></strong>
  · Android 10+ · arm64-v8a
</p>

<p align="center">
  <img src="docs/assets/demo.gif" width="360" alt="Share a link with Perseid, preview the video, download it, and open the saved file">
</p>

## Screenshots

| Screen | Light | Dark |
| --- | --- | --- |
| Download | <img src="docs/assets/download-light.webp" width="240" alt="Empty Download screen in light mode"> | <img src="docs/assets/download-dark.webp" width="240" alt="Empty Download screen in dark mode"> |
| Preview | <img src="docs/assets/preview-light.webp" width="240" alt="Video preview and download options in light mode"> | <img src="docs/assets/preview-dark.webp" width="240" alt="Video preview and download options in dark mode"> |
| Download sections | <img src="docs/assets/sections-light.webp" width="240" alt="Download screen with an active transfer, a paused transfer, and recently saved items in light mode"> | <img src="docs/assets/sections-dark.webp" width="240" alt="Download screen with an active transfer, a paused transfer, and recently saved items in dark mode"> |
| Library | <img src="docs/assets/library-light.webp" width="240" alt="Saved downloads in the light Library"> | <img src="docs/assets/library-dark.webp" width="240" alt="Saved downloads in the dark Library"> |
| Settings | <img src="docs/assets/settings-light.webp" width="240" alt="Appearance, download and storage settings in light mode"> | <img src="docs/assets/settings-dark.webp" width="240" alt="Appearance, download and storage settings in dark mode"> |

## Features

- Share or paste a public media link to see a preview and available formats.
- Save video or just the audio. The default video setting picks the best available quality up to 1080p.
- Queue links and let Perseid download them one at a time in the background. Pause and resume manually, or let a transfer resume after a connection loss when the source supports it.
- Find finished files in `Download/Perseid/`. Search, play, share, or delete them in Library.
- Use Perseid in English, French, or Arabic. Choose your theme and download defaults in Settings.
- Check for app and download engine updates in Settings. Restore the previous engine if an update causes problems.

**Privacy.** Perseid has no account, ads, analytics, telemetry, crash reporting, or tracking. Your settings and download history stay on your device. Media sites receive requests when you preview or download a link. GitHub receives requests only when you check for an app or engine update, or once a day if you turn on automatic app update checks. [Privacy details](PRIVACY.md)

**Supported sites.** Perseid uses [yt-dlp](https://github.com/yt-dlp/yt-dlp) to handle public links from YouTube, TikTok, Facebook, X and many more sites. Availability and formats depend on the link, the site, and the engine version. Perseid has no sign-in or DRM support. Save media you have permission to download and follow each site's terms.

## Install and update

1. Open the [latest GitHub release](https://github.com/MyOwnware/perseid/releases/latest) on your Android device and download the arm64 APK under **Assets**.
2. Open the APK from Downloads and tap **Install**. If prompted, enable **Allow from this source** for the app opening the file. You can turn that permission off afterward.

From version 1.1, **Settings → App updates** tells you when a new version is out, and its **Download** button fetches the new APK in your browser. Turn on **Check automatically** to be told when you open the app. You can also use [Obtainium](https://obtainium.imranr.dev/) with `https://github.com/MyOwnware/perseid` as the source URL.

### Verify (optional)

Download the matching `.apk.sha256` file from the same release. In the directory with both files, verify the checksum and signing certificate. These commands use v0.5.2 as an example.

```sh
sha256sum -c perseid-video-downloader-v0.5.2-arm64.apk.sha256
apksigner verify --print-certs perseid-video-downloader-v0.5.2-arm64.apk
```

Look for `OK` and compare the signer certificate SHA-256 digest with the fingerprint in the [release notes](https://github.com/MyOwnware/perseid/releases/tag/v0.5.2). On macOS, use `shasum -a 256 -c` for the checksum. Android SDK Build-Tools includes [apksigner](https://developer.android.com/tools/apksigner).

## FAQ

**Why isn't Perseid on the Play Store?** Google Play restricts apps that enable unauthorized downloads of copyrighted media, and YouTube limits third-party downloads. Perseid distributes signed APKs through GitHub Releases. [Google Play policy](https://support.google.com/googleplay/android-developer/answer/9888072) · [YouTube terms](https://www.youtube.com/t/terms)

**Why is there no login?** Downloads, history, and preferences live on your device. Perseid opens media that the source site makes accessible without signing in.

**Does Instagram work?** Some public posts work. Instagram often requires sign-in, and a public post can still be unavailable to the download engine.

**What takes up storage?** Finished files live in `Download/Perseid/`. **Settings → Storage** shows how much space your saved audio, video and unfinished downloads use, and **Clear** deletes all of them after you confirm. Library lets you delete files one by one.

**When should I update the engine?** Try **Settings → Update download engine** if a link that used to work starts failing. You can restore the previous engine from Settings. Sites can change before an engine update is available.

## Build from source

Use JDK 21, Android SDK Platform 37.2, and Build-Tools 36.0.0. Set `ANDROID_HOME` to the SDK location or open the project in Android Studio.

```sh
./gradlew assembleDebug
```

The APK is at `app/build/outputs/apk/debug/app-debug.apk` and supports arm64-v8a devices and x86_64 emulators. See [CONTRIBUTING.md](CONTRIBUTING.md) for checks, emulator tests, and release procedures.

## License and credits

Perseid is licensed under [GPL-3.0](LICENSE). It uses [yt-dlp](https://github.com/yt-dlp/yt-dlp), [youtubedl-android](https://github.com/yausername/youtubedl-android), [Python](https://www.python.org/), [QuickJS](https://bellard.org/quickjs/), and [Bouncy Castle](https://www.bouncycastle.org/). See the [third-party notices and corresponding sources](app/src/main/assets/licenses/download-engine.txt).

### Sample media

- [NASA | Perpetual Ocean](https://www.youtube.com/watch?v=CCmTY0PKGDs), [NASA Goddard Scientific Visualization Studio](https://svs.gsfc.nasa.gov/3827/), U.S. public domain.
- [How to Safely Watch a Solar Eclipse](https://www.youtube.com/watch?v=ExonFXrnHKE), [NASA Goddard Scientific Visualization Studio](https://svs.gsfc.nasa.gov/12637/), U.S. public-domain visuals.
- [NASA | Dynamic Earth](https://www.youtube.com/watch?v=ujBi9Ba8hqs), [NASA Goddard Scientific Visualization Studio](https://svs.gsfc.nasa.gov/11003/), U.S. public domain.
- [Big Buck Bunny](https://www.youtube.com/watch?v=YE7VzlLtp-4), © 2008 Blender Foundation / www.bigbuckbunny.org, licensed under [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/). [Film credits and license](https://peach.blender.org/about/).

<p align="center">Made by <a href="https://github.com/MyOwnware">MyOwnware</a> with ❤️</p>
