![Stretch Screen · Aspect ratio and resolution profiles](cover.svg)

# Stretch Screen

An Android display project for comparing how a game looks at different screen proportions. Its central control is a dial that moves between the original display shape and a wider view.

[Display controls](#display-controls) · [Architecture](#architecture) · [Project status](#project-status)

## Display controls

| Control | Purpose |
| :--- | :--- |
| **Preset markers** | Jump to a repeatable stretch factor on the dial. |
| **Adjustment dial** | Fine-tune the amount of horizontal stretch between markers. |
| **Restore** | Request a return to the original display settings. |

### What does 1.10× mean?

Imagine a circle that is 100 pixels wide and 100 pixels tall. A horizontal stretch of **1.10×** makes it 110 pixels wide while its height stays at 100. It becomes an oval. The same effect can change the appearance of text, icons, and game controls.

This example illustrates geometry. Actual scaling depends on how Android and the game handle the selected resolution.

## Architecture

The interface runs inside an Android WebView. JavaScript draws the dial and handles input. Android code receives requests through a JavaScript bridge and handles device operations.

<details>
<summary><strong>Explore the implementation</strong></summary>

| Component | Role |
| --- | --- |
| <code>index.html</code> and CSS | Screen layout, typography, and themes |
| <code>res.js</code> | Dial geometry, presets, and restore requests |
| <code>MainActivity</code> | WebView host and native bridge registration |
| Android services | Background operations beyond the lifetime of the visible screen |

Opening the HTML in a desktop browser can show the interface. Device-level changes require the Android host.

</details>

## Project status

**Reference stage.** The local recovery includes 15 JavaScript files and 23 decompiled Java classes. The Java output is approximate. Applying a profile and restoring the original display still need testing on physical devices.

This repository currently contains documentation and artwork only. No installable APK is published here.
