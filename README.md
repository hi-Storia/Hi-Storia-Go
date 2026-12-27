# Hi-Storia Go

Hi-Storia Go is the 2026 mobile Android app for hi-Storia tactile audio devices.

The app turns an Android smartphone into the audio player for a tactile cultural-heritage model: an Arduino-compatible board reads capacitive/tactile activators and sends serial events such as `T1`, `T2`, `T3`. The Android app receives those events over USB and plays the audio track associated with each activator.

This version is designed with two goals:

- make hi-Storia installations easier to configure from the phone itself;
- support reuse and refurbishment of older Android smartphones as dedicated cultural-accessibility players.

## Project Status

**1.0.0**, the first stable version.

The Android player, USB serial protocol, guided project setup, audio import, exploration mode, invitation, presentation track and diagnostics are implemented and have been tried with a real board.

Before leaving an installation unattended, test the exact phone, cable and board together for at least an hour: see [docs/refurbished-smartphones.md](docs/refurbished-smartphones.md).

## Download

Signed APKs are published on [GitHub Releases](https://github.com/hi-Storia/Hi-Storia-Go/releases): open the page from the phone, download `HiStoriaGo-<version>.apk` and install it (Android 8.0+, no developer mode or USB debugging needed). Installation, update and release steps are in [docs/release.md](docs/release.md). Publication on Google Play is being prepared: see [docs/google-play.md](docs/google-play.md).

The app has no Internet permission and collects no data: see the [privacy policy](docs/privacy.md) (in Italian).

## Features

- USB serial connection to an Arduino/hi-Storia tactile board.
- Audio playback by activator signal (`T1`, `T2`, ...), or by number on the screen when the model is not connected.
- Guided first run: a new audio guide is empty and is described by completing one sentence (what it tells about, who it is for, in which languages, how many activators).
- One or more narrations (adults, children, ...) in one or more languages. Visitors choose only when there is a choice, and only among versions with all their audio.
- Visitor screens in Italian, English, Arabic, Spanish, French and German (English for other languages, Italian for dialects added by hand).
- Audio import from the phone, one file or all the missing ones at once.
- Per-activator names and volume reduction.
- Invitation (idle track) after inactivity.
- Exploration mode with intro audio and beep feedback.
- Optional presentation track.
- Optional background music with ducking under spoken tracks.
- Management area organised as settings pages, opened with five taps on the logo, with board and smartphone diagnostics. See [docs/android.md](docs/android.md).
- Project export/import as a single `.historia.zip` archive to move a whole project (settings, mappings and audio) to another phone. See [docs/project-transfer.md](docs/project-transfer.md).
- Designed for unattended or semi-attended use on reused Android phones.

## Repository Layout

```text
android/      Android app source code
arduino/      Reference Arduino sketches
docs/         Technical notes and setup guides
```

Temporary material, experiments, build outputs and private test assets are intentionally not part of the public repository.

## Android Requirements

- Android Studio with JDK 17.
- Android SDK 36.
- Minimum Android API: 26.
- USB host support on the target phone.

Build from the `android` directory:

```powershell
.\gradlew.bat :app:assembleDebug
```

On macOS/Linux:

```bash
./gradlew :app:assembleDebug
```

## Arduino Requirements

The current stable test sketch uses Arduino UNO R4 + `R4_Touch` in single-scan mode.

Required Arduino library:

- R4_Touch: https://github.com/delta-G/R4_Touch

Reference sketch:

```text
arduino/historia_touch_r4_single_scan/historia_touch_r4_single_scan.ino
```

The sketch emits raw sensor lines and player events over USB serial at 115200 baud.

## Serial Protocol

Arduino to Android:

```text
T1
T2
T3
MSG:HI-STORIA READY
S1:5400    S2:5200    S3:5300
```

Android to Arduino:

```text
Z
SET:6500
PING
```

See [docs/protocol.md](docs/protocol.md).

## Default Content

The app includes neutral default audio assets:

- invitation (idle track);
- exploration intro and beep;
- background music;
- a sample track, kept only because projects made with earlier versions refer to it: an activator that still points to it counts as missing its audio.

Final installations should normally replace these with project-specific audio from the management area.

See [docs/assets.md](docs/assets.md) before publishing or adding new media files.

## Credits and acknowledgements

**Stefano Colarelli** developed Hi-Storia Go and created the hi-Storia logo and the default audio recordings and sound effects. He made the background track *Sant’Elena* with **Suno**.

We also used AI tools to develop Hi-Storia Go, including **Codex**, **Claude** and locally run models from **Qwen** and **Mistral**.

## License

European Union Public Licence v1.2 (EUPL-1.2). See [LICENSE](LICENSE).

See [docs/assets.md](docs/assets.md) and the app’s `Informazioni` page for credits and licence details for libraries, fonts and media.
