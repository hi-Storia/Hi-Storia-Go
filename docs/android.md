# Android Setup

## Build

Open the `android` directory in Android Studio, or build from the command line:

```powershell
cd android
.\gradlew.bat :app:assembleDebug
```

The project uses:

- Kotlin + Jetpack Compose (foundation only, no Material components);
- Android Gradle Plugin 9.2.1, compile and target SDK 36;
- Kotlin 2.2.10;
- Media3 ExoPlayer;
- usb-serial-for-android.

## Device Requirements

- Android 8.0 or newer.
- USB host / OTG support.
- Enough storage for imported audio files.
- Stable power supply for long installations.

The project is intended to work well on refurbished smartphones. For museum/classroom installations, prefer devices that can:

- keep the screen on while powered;
- avoid aggressive battery optimization for the app;
- provide stable USB OTG behavior;
- play audio reliably through speaker, jack, USB audio or Bluetooth.

## First Run

A new installation is empty. Its first page is a sentence to complete, one piece at a time:

1. `Questa audioguida racconta …`: the cultural asset, and the school that made the guide;
2. `per …`: one or more narrations (adults, children, ...);
3. `in …`: one or more languages;
4. `con … attivatori`: counted by touching the model, or set by hand.

The app then asks for the audio of every version (one narration in one language). With
`Apri un progetto ricevuto` a project saved on another phone takes the place of all this.

Visitors are offered only the versions with an audio file for every activator.

## Visitor Pages

With the model connected, stories start only from the model: the page says `Tocca il modello` and has
no numbers to tap, so nothing can play that was not touched. Without the model it says
`Collega il modello` and offers the numbers of the activators in its place.

## Management Area

Five quick taps on the logo open the management area from the visitor pages, in portrait and in
landscape. Its first page shows the sentence, whose pieces can be tapped to change them, and the
settings:

| Page | What can be set there |
| --- | --- |
| The sentence | Name and school, narrations and languages (add, rename, remove), number of activators |
| `Contenuti` | Which versions are on and what audio they miss. In each version: activators (name, volume, file, test), `Presentazione`, `Invito`, `Esplorazione`, `File audio` (every uploaded file; removes those not in use) |
| `Musica` | Background music, its track, when it plays, how loud alone and under the voices |
| `Smartphone` | Minutes before the invitation, minutes of exploration, moving wedges, phone diagnostics |
| `Scheda elettronica` | USB connection and permission, touch threshold, live sensor values (one column per activator, all on screen), `Se non risponde`, `Diagnostica`, `Monitor seriale` |
| `Copia e ripristino` | Save a copy, open a received project, start over |
| `Informazioni` | Version, publisher, privacy policy and the licences, in full; for the music, a summary and the address of its text |

Changes are saved as they are made. `Apri ai visitatori`, or the back button of the phone, returns to
the visitor pages.

`Se non risponde` lists four remedies, from the lightest. Each one says `Fatto` only if the board
answers:

| Remedy | What the app does |
| --- | --- |
| `Sblocca gli attivatori` | Sends `Z` |
| `Riavvia i sensori` | Sends `TOUCH:RESTART` |
| `Riavvia il collegamento` | Closes and reopens the USB port |
| `Riavvia la scheda` | Sends `BOARD:RESET` |

`Monitor seriale` shows the lines exchanged with the board as they arrive, the latest at the bottom.
Scrolling up stops it on what is being read. Consecutive lines of sensor values share one row, which
always shows the last one.

## Trying the App Without a Board

Debug builds can simulate the board, for example on an emulator:

```powershell
adb shell am broadcast -n it.historia.go/it.historia.player.SimulatedBoardReceiver --ez connected true
adb shell am broadcast -n it.historia.go/it.historia.player.SimulatedBoardReceiver --es line T1
adb shell am broadcast -n it.historia.go/it.historia.player.SimulatedBoardReceiver --es line "'S1:5400 S2:6900 S3:5300'"
adb shell am broadcast -n it.historia.go/it.historia.player.SimulatedBoardReceiver --ez connected false --es reason NO_PERMISSION
```

`--es line` accepts any line described in [protocol.md](protocol.md). Commands sent to a simulated board
get no answer. The receiver is not part of release builds.

## Audio Storage

Imported user audio is copied into the app private files directory. Default assets live in:

```text
android/app/src/main/assets/audio/
```

Public releases should only include neutral default assets. Project-specific audio should be imported on the target device or distributed separately.

## Project Transfer

`Copia e ripristino` saves the whole project (narrations, languages, activator audio, names and
volumes, invitation/exploration/presentation/music settings and imported audio) into a single
`nome-progetto.historia.zip` file and restores it on another phone through the Storage Access
Framework. Format, safety checks, rollback strategy and manual test steps are
described in [project-transfer.md](project-transfer.md).

Unit tests (Robolectric) can be run with:

```powershell
cd android
.\gradlew.bat :app:testDebugUnitTest
```

## Release Builds

Release builds are shrunk by R8, which removes unused code and leaves names readable. The rules are in
`android/app/proguard-rules.pro`. After updating a library, try a release build with a board: something
that works in a debug build can be missing there.

- [release.md](release.md): signing, GitHub Releases, installation;
- [google-play.md](google-play.md): publication on Google Play;
- [release-checklist.md](release-checklist.md): what to check before a release.

The privacy policy and the licences shown in `Informazioni` are the files in
`android/app/src/main/assets/about/`. A test checks that they match `LICENSE` and
[privacy.md](privacy.md): change both copies together.

