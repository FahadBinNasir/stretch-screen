# Stretch Screen 0.9.0-rc2 · QA record

**Candidate for controlled phone testing.** No Android runtime was available. ADB returned an empty device list. Firmware virtualization was disabled. No screen, DPI or permission changes were made to any device.

## Reproduce on Windows

From the repository root with JDK 17 and ANDROID_HOME set, run the following in PowerShell.

```powershell
.\gradlew.bat clean :app:assembleDebug :app:assembleRelease :app:lintDebug :app:lintRelease
.\verify.ps1
.\qa\binder.ps1
.\qa\package.ps1
```

## Results

- Clean debug and unsigned release builds passed. Both lint reports had zero errors and 26 warnings each. Most warnings concern hardcoded UI text.
- Package-level black-box checks passed for launcher, identity, SDK range, required permissions, no Internet permission, debug flag and ZIP alignment. The debug signature verified. The unsigned release is not for installation.
- Seven desktop suites passed, including 2,688 display profile round trips, 52 injected I/O failures and 590 frame and geometry checks. These are test inputs, not devices.
- The service harness executes the actual transaction handler with simulated Parcels, fake time, and an in-memory window manager. It checks invalid plans, late confirmation, lease renewal and expiry, keep, failed restoration, restart and rollback ownership. It does not launch Android or Shizuku.
- Three parallel reviews covered display/recovery, game monitoring/signals, and recording/overlay. The manual device matrix remains in DEVICE-CHECKS.md.

## Findings and remaining limitations

1. **High** Reproduced an external size override being erased when a preflight check failed before our first write. Added write tracking for immediate rollback and a regression test. An identical external value after process death cannot be distinguished from an app override using the snapshot alone.
2. **High** Recovery after a service restart could lose its retry when restoration failed. The saved snapshot now becomes active before the retry. Queued late confirmation and heartbeat events now expire the lease instead of extending it. Tested using a simulated clock.
3. **High** Automatic game resizing could end recording just after launch. Monitoring and capture now exclude one another. To record a game, stop monitoring, choose the final orientation, keep a manual profile and then start capture. Rotation and resizing still end the clip. Device verification pending.
4. **Medium** Guarded recorder startup against repeat requests and separated descriptor cleanup from failed media deletion. Notification denial and encoder failures still need phone testing. Presets are upper bounds. Long edges are capped at 1920 and dimensions round down to multiples of 16.
5. **Medium** Fixed four failing cases involving malformed FPS rows and nonfinite density. Surface FPS remains an estimate. Test on real compositor output before relying on it.
6. **Medium** Monitoring no longer starts from historical foreground events. Loss of Shizuku or heartbeat stops monitoring. Delayed or missing usage events can still leave a stale foreground decision. Check transitions, especially split screen and OEM game launchers.
7. **Release gate** Validate on a spare phone with an authorized recovery computer. Test emergency reset, tile, denied permissions, microphone, playback, overlay visibility, service death and touch alignment before distributing. No global projection or cross-app touch remapping was verified.
