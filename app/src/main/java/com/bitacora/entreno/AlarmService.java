package com.bitacora.entreno;

import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

/** Mantiene la alarma sonando (como el Reloj) hasta que se toque Detener. */
public class AlarmService extends Service {
    private static final long MAX_RING_MS = 90_000;
    private boolean foreground = false;

    static void start(Context c) {
        ContextCompat.startForegroundService(c, new Intent(c, AlarmService.class));
    }

    static void stop(Context c) {
        c.stopService(new Intent(c, AlarmService.class));
        AlarmPlayer.stop();
        NotificationManagerCompat.from(c).cancel(TimerNotifications.ID_DONE);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Notification n = TimerNotifications.buildDone(this, true);
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(TimerNotifications.ID_DONE, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(TimerNotifications.ID_DONE, n);
            }
            foreground = true;
        } catch (Exception e) {
            foreground = false;
        }

        TimerLog.add(this, foreground ? "Servicio en primer plano: si" : "Servicio en primer plano: NO (Android lo rechazo)");
        SharedPreferences sp = getSharedPreferences(TimerBridge.PREFS, Context.MODE_PRIVATE);
        int vol = sp.getInt("vol", 80);
        boolean vib = sp.getBoolean("vib", true);

        if (foreground) {
            AlarmPlayer.play(this, vol, vib, MAX_RING_MS, new Runnable() {
                @Override public void run() { stopSelf(); }
            });
        } else {
            TimerNotifications.showDone(this);
            AlarmPlayer.play(this, vol, vib, 15_000, null);
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        if (foreground) AlarmPlayer.stop();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
