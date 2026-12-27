![Stretch Screen · Aspect ratio and resolution profiles](cover.svg)

# Stretch Screen

An Android display project for comparing how a game looks at different screen proportions. A slider and dial let you request a change to the long axis of the default Android display. The change applies across apps.

[Display controls](#display-controls) · [Architecture](#architecture) · [Project status](#project-status)

## Display controls

| Control | Purpose |
| :--- | :--- |
| **Preset markers** | Jump to a repeatable stretch factor on the dial. |
| **Slider and dial** | Fine-tune the amount of horizontal stretch between markers. |
| **Restore** | Request a return to the original display settings. |

### What does 1.10× mean?

Imagine a circle that is 100 pixels wide and 100 pixels tall. A horizontal stretch of **1.10×** makes it 110 pixels wide while its height stays at 100. It becomes an oval. The same effect can change the appearance of text, icons, and game controls.

This example illustrates geometry. Actual scaling depends on how Android and the game handle the selected resolution.

## Architecture

The native Java activity uses [Shizuku](https://github.com/RikkaApps/Shizuku-API) to connect to a separate service. The service accepts four operations through Binder. It previews a size, keeps it, restores the previous size, or reports status. It does not accept arbitrary commands.

The slider reduces the logical long axis by dividing it by the selected factor. For example, a 2400 × 1080 landscape display requests 2182 × 1080 at 1.10×. Android or a game can letterbox or reflow content. The utility cannot force a game to stretch.

## Try a profile

1. Start Shizuku on the device and connect from Stretch Screen. Review the permission request.
2. Choose a preset or move the slider. Tap **Try for 15 seconds**.
3. Tap **Keep this size** to keep the change. Otherwise the service attempts to restore the previous size after 15 seconds.
4. Tap **Restore previous size** before stopping Shizuku or rebooting.

> [!CAUTION]
> A size change can restart other apps. Save your work and have a trusted, authorized ADB connection ready. If the service stops, its in-memory backup and timer are lost. Record the output of `adb shell wm size` first. To clear an override use `adb shell wm size reset`. If there was an existing override, restore that exact size instead.

## Build and test

Use JDK 17 and a configured Android SDK with platform 35. Run `./gradlew :app:assembleDebug` or `gradlew.bat :app:assembleDebug` on Windows.

The display logic also runs on a desktop JDK without Android.

```sh
javac -d build/test app/src/main/java/io/fahad/stretch/Display.java tests/DisplayTest.java
java -ea -cp build/test io.fahad.stretch.DisplayTest
```

## Project status

The app is an independent implementation of the display controls. Simulation tests cover portrait and landscape sizing, existing overrides, external changes, invalid inputs, and missing size data. Android packaging, Shizuku authorization, timeout recovery, and game behavior still need device testing.
