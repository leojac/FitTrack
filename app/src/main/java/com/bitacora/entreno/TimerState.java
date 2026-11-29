package com.bitacora.entreno;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.SharedPreferences;

import androidx.core.app.NotificationManagerCompat;

/** Recuerda cuando termina el descanso y se asegura de que el aviso solo suene una vez. */
final class TimerState {
    private static final String KEY_END = "endAt";

    private TimerState() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(TimerBridge.PREFS, Context.MODE_PRIVATE);
    }

    static void arm(Context c, long endMillis) {
        prefs(c).edit().putLong(KEY_END, endMillis).commit();
    }

    static void clear(Context c) {
        prefs(c).edit().putLong(KEY_END, 0).commit();
    }

    /** true la primera vez que se pide despues de armar; asi no suena dos veces. */
    static synchronized boolean consume(Context c) {
        SharedPreferences sp = prefs(c);
        if (sp.getLong(KEY_END, 0) <= 0) return false;
        sp.edit().putLong(KEY_END, 0).commit();
        return true;
    }

    /**
     * Hace sonar la alarma hasta que el usuario la detenga.
     * pending: resultado del receptor (goAsync) o null si no viene de un receptor.
     */
    static void ring(Context c, final BroadcastReceiver.PendingResult pending) {
        NotificationManagerCompat.from(c).cancel(TimerNotifications.ID_RUN);
        try {
            TimerLog.add(c, "Iniciando el servicio de alarma");
            AlarmService.start(c);
            if (pending != null) pending.finish();
        } catch (Exception e) {
            // Si Android no deja iniciar el servicio, suena un rato sin servicio
            TimerLog.add(c, "No se pudo iniciar el servicio (" + e.getClass().getSimpleName() + "), suena sin servicio");
            SharedPreferences sp = prefs(c);
            TimerNotifications.showDone(c);
            AlarmPlayer.play(c, sp.getInt("vol", 80), sp.getBoolean("vib", true), 8000, pending == null ? null : new Runnable() {
                @Override public void run() { pending.finish(); }
            });
        }
    }
}
