# Perseid v0.4.0 screenshots

The Download screenshots were captured on Android 10 with sample media and transfer data. The same saved item row renders in Download and Library.

| Screen | French light | French dark | Arabic light | Arabic dark |
| --- | --- | --- | --- | --- |
| Empty | [View](empty-fr-light.png) | [View](empty-fr-dark.png) | [View](empty-ar-light.png) | [View](empty-ar-dark.png) |
| Preview | [View](preview-fr-light.png) | [View](preview-fr-dark.png) | [View](preview-ar-light.png) | [View](preview-ar-dark.png) |
| Download sections | [View](sections-fr-light.png) | [View](sections-fr-dark.png) | [View](sections-ar-light.png) | [View](sections-ar-dark.png) |

The launch mark is the same in both languages and themes. The animated vector lasts 720 ms and Android can dismiss it as soon as the app draws. [Redmi launch frames](launch-frames.png) · [Redmi with animations off](launch-reduced-motion.png) · [Android 10](launch-android-10.png)

## Device verification

Cold startup uses the median of 12 `TotalTime` readings from `adb shell am start -S -W` after two warm-up runs. Both builds were minified and locally signed for the same test package.

| Device | v0.3.1 | v0.4.0 candidate |
| --- | ---: | ---: |
| Redmi Note 14, Android 16 | 549 ms | 613.5 ms |
| Android 10 emulator | 384.5 ms | 325 ms |

Redmi startup remains 64.5 ms slower in this comparison. The Redmi rendered Download, Library, Settings, and About in sans-serif. The Android 10 emulator loaded a live preview, saved audio, and opened the Library, share chooser, and delete confirmation.
