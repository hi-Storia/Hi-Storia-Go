# Refurbished Android Smartphones

One goal of Hi-Storia Go is to reuse older Android smartphones as dedicated audio players.

## Recommended Characteristics

- Android 8.0 or newer.
- USB OTG / USB host support.
- Stable battery or continuous power.
- Working speaker, headphone output, USB audio or Bluetooth audio.
- Screen large enough to read the visitor pages and use the management area.
- Ability to disable aggressive battery optimization.

## Installation Checklist

- Install the app.
- Open the app once without the board connected.
- Connect the Arduino board through USB OTG.
- Grant USB permission.
- Complete the sentence on the first page (name and school, narrations, languages, number of activators), then choose the audio files. Or open a project saved on another phone.
- Check the touch threshold in `Scheda elettronica`.
- Test all activators.
- Leave the phone running for at least one hour.

## Device Settings

Recommended settings for fixed installations:

- keep screen awake while charging, if available;
- disable battery optimization for Hi-Storia Go;
- disable automatic app cleanup;
- disable lock screen or use kiosk mode where appropriate: from Android 17 the system
  [silences apps that are not on screen](https://developer.android.com/about/versions/17/changes/bg-audio);
- fix media volume;
- avoid notification sounds during playback.

## Known Risks

Older phones can differ significantly in USB OTG behavior. Test the exact phone model and cable/adaptor combination that will be used in the installation.

When possible, prefer a direct and mechanically stable USB connection. Powered splitters can be useful, but must be tested because some combinations change USB enumeration behavior.
