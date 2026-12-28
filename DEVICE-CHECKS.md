# Device checks

All hardware checks are pending. Use a spare device and record device model, OS, baseline size and DPI, result and observed limitations. Keep an authorized recovery computer available.

| Check | Expected result |
| --- | --- |
| Cold start without Shizuku, denied permissions | Controls explain unavailable features. No display change. |
| Existing override, low stretch, preview timeout | Original override restored on both axes and density. |
| Keep, app restart, tile restore | Saved profile can be restored after reconnect. |
| External change during preview | New external setting remains intact. |
| Lost Shizuku connection, reboot | No claim of successful reset until values are checked. Backup or reminder accessible. |
| Touch grid, both rotations, split screen | Alignment errors visible. Verify actual game controls separately. |
| Switch between profiles, launcher and lock | Latest profile applied only while monitoring. Exit restores baseline. |
| Stop game monitor unexpectedly | Verify automatic lease expiry and compare baseline. |
| Overlay permission revoked | Panel stops. No input obstruction. |
| FPS unavailable or multiple surfaces | No invented value. Compare valid samples with a trace. |
| Cancel capture, deny mic, pause, stop, rotate | No capture without grant. Confirm saved clips play and recorder stops. |
| Recording with panel hidden | Check first and last frames for overlay visibility. |

Prioritize API 26, 29, 33, 34 and 35 across stock Android and at least one heavily customized manufacturer ROM. Treat untested combinations as unknown.
