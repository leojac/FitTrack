package com.bitacora.entreno;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Se ejecuta cuando termina el descanso, aunque la app este cerrada o el celular bloqueado. */
public class TimerReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        TimerLog.add(context, "La alarma del sistema se disparo");
        if (!TimerState.consume(context)) {
            TimerLog.add(context, "Ignorada: ya atendida o cancelada");
            return;
        }
        final PendingResult pending = goAsync();
        TimerState.ring(context, pending);
    }
}
