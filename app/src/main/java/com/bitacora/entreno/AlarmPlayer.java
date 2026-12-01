package com.bitacora.entreno;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

/**
 * Hace sonar y vibrar el aviso por su cuenta, sin depender de que las notificaciones esten permitidas.
 * Suena (en bucle) hasta que se detenga o pase el tiempo indicado, con el volumen elegido en Configuracion
 * (se suma al volumen de alarma del celular).
 */
final class AlarmPlayer {
    private static final Handler H = new Handler(Looper.getMainLooper());

    private static MediaPlayer player;
    private static ToneGenerator tone;
    private static Vibrator vibrator;
    private static Runnable stopTask;
    private static Runnable endCallback;
    private static volatile boolean ringing = false;

    private AlarmPlayer() {}

    static boolean isRinging() {
        return ringing;
    }

    /** Puede llamarse desde cualquier hilo. onEnd (opcional) se ejecuta una vez al terminar. */
    static void play(final Context c, final int volumePct, final boolean vibrate, final long durationMs, final Runnable onEnd) {
        H.post(new Runnable() {
            @Override public void run() { doPlay(c.getApplicationContext(), volumePct, vibrate, durationMs, onEnd); }
        });
    }

    static void stop() {
        H.post(new Runnable() {
            @Override public void run() { doStop(); }
        });
    }

    private static void doPlay(Context c, int volumePct, boolean vibrate, long durationMs, Runnable onEnd) {
        doStop();
        endCallback = onEnd;
        float v = Math.max(0, Math.min(100, volumePct)) / 100f;
        if (v > 0f) startSound(c, v);
        if (vibrate) startVibration(c);
        ringing = true;
        TimerLog.add(c, "Sonando (volumen " + volumePct + "%, vibrar " + vibrate + ")");
        stopTask = new Runnable() {
            @Override public void run() { doStop(); }
        };
        H.postDelayed(stopTask, durationMs);
    }

    private static void startSound(Context c, float v) {
        try {
            String chosen = c.getSharedPreferences(TimerBridge.PREFS, Context.MODE_PRIVATE).getString("sound", "");
            Uri def = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (def == null) def = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            MediaPlayer m = null;
            if (!chosen.isEmpty()) {
                try {
                    m = prepared(c, Uri.parse(chosen), v);
                } catch (Exception e) {
                    TimerLog.add(c, "No pude usar el sonido elegido, uso el predeterminado");
                }
            }
            if (m == null) m = prepared(c, def, v);
            m.start();
            player = m;
        } catch (Exception e) {
            player = null;
            TimerLog.add(c, "MediaPlayer fallo (" + e.getClass().getSimpleName() + "), uso tono de respaldo");
            try {
                tone = new ToneGenerator(AudioManager.STREAM_ALARM, Math.round(v * 100));
                tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 5000);
            } catch (Exception e2) {
                tone = null;
            }
        }
    }

    private static MediaPlayer prepared(Context c, Uri u, float v) throws Exception {
        MediaPlayer m = new MediaPlayer();
        try {
            m.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            m.setDataSource(c, u);
            m.setVolume(v, v);
            m.setLooping(true);
            m.prepare();
            return m;
        } catch (Exception e) {
            try { m.release(); } catch (Exception ignored) {}
            throw e;
        }
    }

    @SuppressWarnings("deprecation")
    private static void startVibration(Context c) {
        try {
            Vibrator vb;
            if (Build.VERSION.SDK_INT >= 31) {
                VibratorManager vm = (VibratorManager) c.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                vb = vm.getDefaultVibrator();
            } else {
                vb = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
            }
            if (vb != null && vb.hasVibrator()) {
                vb.vibrate(VibrationEffect.createWaveform(new long[]{0, 400, 250, 400, 250, 400, 700}, 0));
                vibrator = vb;
            }
        } catch (Exception ignored) {
        }
    }

    private static void doStop() {
        ringing = false;
        if (stopTask != null) {
            H.removeCallbacks(stopTask);
            stopTask = null;
        }
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) {}
            try { player.release(); } catch (Exception ignored) {}
            player = null;
        }
        if (tone != null) {
            try { tone.stopTone(); tone.release(); } catch (Exception ignored) {}
            tone = null;
        }
        if (vibrator != null) {
            try { vibrator.cancel(); } catch (Exception ignored) {}
            vibrator = null;
        }
        Runnable cb = endCallback;
        endCallback = null;
        if (cb != null) cb.run();
    }
}
