package io.fahad.stretch;

import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public final class RestoreTile extends TileService {
    @Override public void onStartListening() {
        super.onStartListening();
        Tile tile = getQsTile();
        if (tile == null) return;
        boolean ready = !Recovery.load(this).isEmpty();
        tile.setState(ready ? Tile.STATE_ACTIVE : Tile.STATE_UNAVAILABLE);
        tile.setLabel(ready ? "Restore display" : "No saved display");
        tile.updateTile();
    }

    @Override public void onClick() {
        super.onClick();
        if (isLocked()) unlockAndRun(this::restore);
        else restore();
    }

    // The PendingIntent overload exists only from API 34. Older devices require Intent.
    @android.annotation.SuppressLint("StartActivityAndCollapseDeprecated")
    @SuppressWarnings("deprecation")
    private void restore() {
        if (Recovery.load(this).isEmpty()) return;
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(Recovery.launch(this));
        else startActivityAndCollapse(Recovery.intent(this));
    }
}
