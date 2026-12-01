package com.bitacora.entreno;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.webkit.JavascriptInterface;

import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONObject;

/** Puente que la pagina usa como window.AndroidTimer. */
public class TimerBridge {
    static final String PREFS = "timer";

    private final Activity act;
    private final Context ctx;

    TimerBridge(Activity activity) {
        this.act = activity;
        this.ctx = activity.getApplicationContext();
    }

    private static PendingIntent alarmIntent(Context c) {
        Intent i = new Intent(c, TimerReceiver.class);
        return PendingIntent.getBroadcast(c, 1, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private void savePrefs(int volume, boolean vibrate) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt("vol", Math.max(0, Math.min(100, volume)))
                .putBoolean("vib", vibrate)
                .apply();
    }

    static final String VERSION = "e";

    private static String describe(Exception e) {
        return e.getClass().getSimpleName() + ": " + e.getMessage();
    }

    /** Devuelve "ok" o el motivo por el que no se pudo programar la alarma del sistema. */
    @JavascriptInterface
    public String start(int seconds, int volume, boolean vibrate) {
        if (seconds < 1) seconds = 1;
        String result = "ok";
        try { savePrefs(volume, vibrate); } catch (Exception ignored) {}
        try {
            AlarmService.stop(ctx);
        } catch (Exception e) {
            TimerLog.add(ctx, "No se pudo detener la alarma previa: " + describe(e));
        }

        long end = System.currentTimeMillis() + seconds * 1000L;
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        try {
            // setAlarmClock suena aunque el celular este en reposo
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(end, TimerNotifications.openApp(ctx)), alarmIntent(ctx));
            TimerLog.add(ctx, "Alarma programada (reloj) para dentro de " + seconds + " s");
        } catch (Exception e) {
            TimerLog.add(ctx, "setAlarmClock fallo: " + describe(e));
            try {
                if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, alarmIntent(ctx));
                    TimerLog.add(ctx, "Alarma programada (aproximada) para dentro de " + seconds + " s");
                } else {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, alarmIntent(ctx));
                    TimerLog.add(ctx, "Alarma programada (exacta) para dentro de " + seconds + " s");
                }
            } catch (Exception e2) {
                TimerLog.add(ctx, "La alarma de respaldo tambien fallo: " + describe(e2));
                result = "No se pudo programar la alarma: " + describe(e2);
            }
        }

        // Se arma siempre: si la app esta abierta, la pagina avisa al llegar a cero y la alarma suena igual
        TimerState.arm(ctx, end);
        try {
            TimerNotifications.cancelAll(ctx);
            TimerNotifications.showRunning(ctx, end);
        } catch (Exception e) {
            TimerLog.add(ctx, "No se pudo mostrar la notificacion: " + describe(e));
        }
        return result;
    }

    @JavascriptInterface
    public void stop() {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        am.cancel(alarmIntent(ctx));
        TimerState.clear(ctx);
        TimerLog.add(ctx, "Alarma cancelada o pausada");
        AlarmService.stop(ctx);
        TimerNotifications.cancelAll(ctx);
    }

    /** Abre la lista de tonos de alarma del celular. El resultado llega a MainActivity.onActivityResult. */
    @JavascriptInterface
    public void pickSound() {
        act.runOnUiThread(new Runnable() {
            @Override public void run() {
                try {
                    String cur = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("sound", "");
                    Intent i = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
                    i.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM);
                    i.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Sonido del aviso");
                    i.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true);
                    i.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false);
                    i.putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM));
                    if (!cur.isEmpty()) i.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(cur));
                    act.startActivityForResult(i, MainActivity.REQ_SOUND);
                } catch (Exception ignored) {
                }
            }
        });
    }

    /** Nombre del sonido elegido ("Predeterminado" si no se eligio ninguno). */
    @JavascriptInterface
    public String soundName() {
        try {
            String cur = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("sound", "");
            if (cur.isEmpty()) return "Predeterminado";
            Ringtone r = RingtoneManager.getRingtone(ctx, Uri.parse(cur));
            if (r == null) return "Predeterminado";
            String t = r.getTitle(ctx);
            return (t == null || t.isEmpty()) ? "Predeterminado" : t;
        } catch (Exception e) {
            return "Predeterminado";
        }
    }

    @JavascriptInterface
    public void setAlarm(int volume, boolean vibrate) {
        savePrefs(volume, vibrate);
    }

    @JavascriptInterface
    public void test(int volume, boolean vibrate) {
        AlarmPlayer.play(ctx, volume, vibrate, 5000, null);
    }

    /** La pagina avisa que el descanso llego a cero (por si la alarma del sistema aun no se dispara). */
    @JavascriptInterface
    public boolean fire() {
        if (!TimerState.consume(ctx)) return false;
        TimerLog.add(ctx, "La pagina aviso que llego a cero");
        TimerState.ring(ctx, null);
        return true;
    }

    @JavascriptInterface
    public boolean isRinging() {
        return AlarmPlayer.isRinging();
    }

    @JavascriptInterface
    public void openBatterySettings() {
        try {
            act.startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            openNotificationSettings();
        }
    }

    /** Datos para la seccion Diagnostico (JSON). */
    @JavascriptInterface
    public String info() {
        try {
            JSONObject o = new JSONObject();
            o.put("sdk", Build.VERSION.SDK_INT);
            o.put("ver", VERSION);
            if (Build.VERSION.SDK_INT >= 31) {
                o.put("exact", ((AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE)).canScheduleExactAlarms());
            }
            o.put("model", Build.MANUFACTURER + " " + Build.MODEL);
            o.put("notif", NotificationManagerCompat.from(ctx).areNotificationsEnabled());
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            o.put("alarmVol", am.getStreamVolume(AudioManager.STREAM_ALARM));
            o.put("alarmMax", am.getStreamMaxVolume(AudioManager.STREAM_ALARM));
            o.put("endAt", ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("endAt", 0));
            o.put("now", System.currentTimeMillis());
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            o.put("batteryFree", pm.isIgnoringBatteryOptimizations(ctx.getPackageName()));
            o.put("log", new JSONArray(TimerLog.lines(ctx)));
            return o.toString();
        } catch (Exception e) {
            return "{}";
        }
    }

    @JavascriptInterface
    public boolean notificationsEnabled() {
        return NotificationManagerCompat.from(ctx).areNotificationsEnabled();
    }

    @JavascriptInterface
    public void requestNotificationPermission() {
        act.runOnUiThread(new Runnable() {
            @Override public void run() {
                if (Build.VERSION.SDK_INT >= 33
                        && ContextCompat.checkSelfPermission(act, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    ActivityCompat.requestPermissions(act, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
                } else {
                    openNotificationSettings();
                }
            }
        });
    }

    @JavascriptInterface
    public void openNotificationSettings() {
        Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.getPackageName())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            act.startActivity(i);
        } catch (Exception e) {
            Intent d = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.getPackageName()))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { act.startActivity(d); } catch (Exception ignored) {}
        }
    }
}
