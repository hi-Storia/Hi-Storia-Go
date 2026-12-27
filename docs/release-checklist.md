# Release Checklist

Before publishing a public release:

- [ ] Build `:app:assembleDebug`.
- [ ] Run `:app:testDebugUnitTest`.
- [ ] Export a project on one phone and import it on another (see `docs/project-transfer.md`).
- [ ] Verify no build outputs are tracked.
- [ ] Verify `.temp/` is not tracked.
- [ ] Verify no private test audio is tracked.
- [ ] Verify default audio assets are neutral and redistributable, and that their authors and licences are listed in `docs/assets.md`.
- [ ] Verify logo/image assets are redistributable.
- [ ] Verify Arduino sketch matches the documented hardware.
- [ ] Test USB permission flow.
- [ ] Test audio import from local storage.
- [ ] Test all activators.
- [ ] Run at least a one-hour stability test on the target phone and board.
- [ ] Increment `versionCode` and update `versionName` in `android/app/build.gradle.kts`.
- [ ] Release signing secrets configured in the `release` environment (see `docs/release.md`); keystore backed up outside the repository.
- [ ] Dry run: *Actions → Release → Run workflow*, install the APK artifact on a test phone and try it with a board. The release build is shrunk by R8, so a debug build is not enough.
- [ ] Push tag `v<versionName>` and check the GitHub Release page (APK, `.sha256`, notes).
- [ ] Install the published APK on a phone without developer mode / USB debugging and run a quick smoke test.

For Google Play (see `docs/google-play.md`):

- [ ] Texts and pictures in `fastlane/metadata/android/` still match the app, and `changelogs/<versionCode>.txt` exists.
- [ ] `docs/privacy.md` still describes what the app does, and is public on `main`.
- [ ] The app bundle from the workflow is uploaded to the internal test and tried with a board before moving on.
