![Stretch Screen controls](cover.svg)

# Stretch Screen

A native Android utility for trying logical display sizes, saving game profiles, checking touch alignment and recording the result. This is a development candidate for Android 8 and later. Physical-device validation is pending.

[First preview](#first-preview) · [Profiles](#profiles) · [Dashboard](#dashboard) · [Recorder](#recorder) · [Verification](#verification)

## First preview

1. Save your work. From a trusted, authorized computer record the output of both `adb shell wm size` and `adb shell wm density`. Keep that connection available.
2. Start [Shizuku](https://shizuku.rikka.app/guide/setup/) and use **Connect Shizuku**. Enable recovery notifications and add the Restore display Quick Settings tile.
3. Start with +5%, 100% resolution and blank DPI. **Preview** affects the whole primary display. Wait 15 seconds to test automatic restoration before keeping a setting.
4. Open calibration to test five locations on the touchscreen. Check both orientations. The grid measures errors in this window only.

The scale factor divides the logical long axis. A 2400 × 1080 screen at 1.10× requests 2182 × 1080. Render size scales both axes from 80–100%. DPI separately controls interface density. The local projection preview illustrates the geometry. Android and games can still letterbox or reflow. This build does not force compositor projection or remap another app’s input.

### Recovery

A size and density snapshot is saved before applying a change. Restore checks for matching overrides to avoid overwriting unrelated changes. Three quick Volume Up presses work while the main activity has focus. Elsewhere use the notification, tile or dashboard. The boot receiver offers a reminder. A dead service cannot run its timer. Restart Shizuku and reconnect to reconcile a saved backup.

If the interface becomes unusable, use the authorized computer. For a device that originally had no overrides, run `adb shell wm size reset` and `adb shell wm density reset`. For preexisting overrides, use the exact previous dimensions or density instead of reset. Restore before uninstalling or clearing application data.

## Profiles

Choose a launchable app, save stretch, DPI and quality, then enable usage access and start monitoring. Monitoring reads recent app transitions locally. It requests restoration on exit or lock. A 30-second service lease protects against a missing monitor heartbeat. Split screen and delayed OEM events may affect detection. The clipboard export contains package names and settings. Stop monitoring before importing.

## Dashboard

Grant overlay access only if you want the floating panel. Drag the handle, tap to expand and use the notification to stop. Battery temperature is distinct from CPU temperature. The refresh value is display Hz. For an automatically profiled game, the expanded panel can estimate presented surface FPS from recent timestamps when exactly one matching SurfaceView is available. Missing, stale and ambiguous data show as unavailable. This cannot measure internal game simulation speed.

## Recorder

Approve Android’s capture prompt for each session. Choose 480, 720 or 1080 as a short-edge target at 30 fps. Audio is silent unless you opt into microphone access. Internal game audio is not captured. The dashboard hides by default. Use pause, resume or stop in the recording controls. Rotation or display resizing ends the clip. Protected content may appear black. See recent captures for playback. Android 10+ uses Movies/Stretch Screen. Older devices use app-specific Movies storage.

## Verification

Use JDK 17 and Android SDK 35 with Build Tools 35.0.0. From PowerShell run:

```powershell
.\gradlew.bat :app:assembleDebug :app:lintDebug
.\verify.ps1
```

The desktop suites exercise display calculations and partial rollback, profile ranges, calibration geometry, frame samples and volume gestures. See [device checks](DEVICE-CHECKS.md) for the remaining release gate.
