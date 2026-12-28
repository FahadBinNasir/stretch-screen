package io.fahad.stretch;

import android.content.*;

public final class RecoveryBoot extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) Recovery.remind(context);
    }
}
