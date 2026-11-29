package com.bitacora.entreno;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

/** Notificaciones del descanso: una en curso (con cuenta regresiva) y otra al terminar. */
final class TimerNotifications {
    static final String CH_RUN = "timer_running";
    static final String CH_DONE = "timer_done_v2";
    static final int ID_RUN = 1;
    static final int ID_DONE = 2;

    private TimerNotifications() {}

    static void ensureChannels(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);

        NotificationChannel run = new NotificationChannel(CH_RUN, "Descanso en curso", NotificationManager.IMPORTANCE_LOW);
        run.setDescription("Muestra cuánto falta de tu descanso");
        run.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        run.setShowBadge(false);
        nm.createNotificationChannel(run);

        nm.deleteNotificationChannel("timer_done"); // canal anterior con sonido propio
        NotificationChannel done = new NotificationChannel(CH_DONE, "Descanso terminado", NotificationManager.IMPORTANCE_HIGH);
        done.setDescription("Avisa cuando termina el descanso. El sonido y la vibracion se ajustan dentro de la app.");
        done.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        done.setSound(null, null);
        done.enableVibration(false);
        nm.createNotificationChannel(done);
    }

    static boolean canNotify(Context c) {
        return Build.VERSION.SDK_INT < 33
                || ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    static PendingIntent openApp(Context c) {
        Intent i = new Intent(c, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, 2, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Notificación con cuenta regresiva que corre sola, también con la pantalla bloqueada. */
    static void showRunning(Context c, long endMillis) {
        ensureChannels(c);
        if (!canNotify(c)) {
            TimerLog.add(c, "Sin permiso de notificaciones: no se muestra la cuenta regresiva");
            return;
        }
        long left = Math.max(1000, endMillis - System.currentTimeMillis());
        Notification n = new NotificationCompat.Builder(c, CH_RUN)
                .setSmallIcon(R.drawable.ic_stat_timer)
                .setContentTitle("Descansando")
                .setContentText("Tiempo restante")
                .setWhen(endMillis)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(openApp(c))
                .setTimeoutAfter(left + 2000)
                .build();
        NotificationManagerCompat.from(c).notify(ID_RUN, n);
    }

    static PendingIntent stopAction(Context c) {
        Intent i = new Intent(c, StopReceiver.class);
        return PendingIntent.getBroadcast(c, 4, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static Notification buildDone(Context c, boolean ongoing) {
        ensureChannels(c);
        return new NotificationCompat.Builder(c, CH_DONE)
                .setSmallIcon(R.drawable.ic_stat_timer)
                .setContentTitle("¡Se acabó el tiempo!")
                .setContentText("Toca Detener para silenciar la alarma")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(ongoing)
                .setAutoCancel(!ongoing)
                .setContentIntent(openApp(c))
                .addAction(0, "Detener", stopAction(c))
                .build();
    }

    static void showDone(Context c) {
        if (!canNotify(c)) return;
        NotificationManagerCompat.from(c).notify(ID_DONE, buildDone(c, false));
    }

    static void cancelAll(Context c) {
        NotificationManagerCompat nm = NotificationManagerCompat.from(c);
        nm.cancel(ID_RUN);
        nm.cancel(ID_DONE);
    }
}
