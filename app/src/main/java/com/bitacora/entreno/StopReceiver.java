package com.bitacora.entreno;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Boton "Detener" de la notificacion. */
public class StopReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        TimerState.clear(context);
        AlarmService.stop(context);
        TimerNotifications.cancelAll(context);
    }
}
