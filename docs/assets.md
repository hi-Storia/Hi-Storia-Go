# Assets

The Android app includes a small set of neutral default assets under:

```text
android/app/src/main/assets/audio/
android/app/src/main/res/drawable/
```

Before publishing a public repository or release, verify that every included asset is redistributable under the project license or under a compatible license.

Recommended policy:

- keep only neutral onboarding/default audio in the public repository;
- do not commit project-specific museum/classroom audio unless it is explicitly licensed for redistribution;
- do not commit private test recordings;
- document author and license of every asset, here and in the `Informazioni` page of the app;
- import project audio on the target device through the management area.

Default audio files currently included:

```text
audio/default/tracks/00.mp3
audio/idle/default/idle.mp3
audio/exploration/default/m.wav
audio/exploration/default/s.wav
audio/background/default/santelena.mp3
```

`audio/default/tracks/00.mp3` is no longer used for new projects. It stays because projects made with
earlier versions refer to it.

`santelena.mp3` is "Sant'Elena" by Stefano Colarelli, under
[CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/): anyone can reuse it, also commercially,
by crediting the author and publishing modified versions, and videos that use it, under the same license.

## Fonts

The interface uses two variable fonts from `android/app/src/main/res/font/`, both under the SIL Open
Font License 1.1:

| File | Font | License |
| --- | --- | --- |
| `inter_variable.ttf` | [Inter](https://github.com/rsms/inter) | [ofl-inter.txt](../android/app/src/main/assets/about/ofl-inter.txt) |
| `noto_sans_arabic_variable.ttf` | [Noto Sans Arabic](https://github.com/notofonts/arabic) | [ofl-noto-sans-arabic.txt](../android/app/src/main/assets/about/ofl-noto-sans-arabic.txt) |

## Libraries

| Library | License |
| --- | --- |
| AndroidX, Jetpack Compose, Media3, Kotlin, kotlinx.coroutines, Guava | [Apache 2.0](../android/app/src/main/assets/about/apache-2.0.txt) |
| [usb-serial-for-android](https://github.com/mik3y/usb-serial-for-android) | [MIT](../android/app/src/main/assets/about/mit-usb-serial-for-android.txt) |

## Store Pictures

`fastlane/metadata/android/it-IT/images/` holds the icon, the cover and the screenshots for Google Play.
They use the app itself, the Hi-Storia logo and the Inter font. The project they show uses the names and the
lengths of the tracks published at [hi-storia.it/torpignattara](https://www.hi-storia.it/torpignattara/).

