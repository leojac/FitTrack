package com.bitacora.entreno;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Bitacora corta de lo que hace la alarma, para poder ver que paso desde Configuracion > Diagnostico. */
final class TimerLog {
    private static final String KEY = "log";

    private TimerLog() {}

    static synchronized void add(Context c, String msg) {
        try {
            SharedPreferences sp = c.getSharedPreferences(TimerBridge.PREFS, Context.MODE_PRIVATE);
            String time = new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date());
            List<String> l = lines(c);
            l.add(time + " " + msg);
            while (l.size() > 12) l.remove(0);
            sp.edit().putString(KEY, TextUtils.join("\n", l)).apply();
        } catch (Exception ignored) {
        }
    }

    static synchronized List<String> lines(Context c) {
        SharedPreferences sp = c.getSharedPreferences(TimerBridge.PREFS, Context.MODE_PRIVATE);
        String cur = sp.getString(KEY, "");
        List<String> l = new ArrayList<>();
        if (cur != null && !cur.isEmpty()) l.addAll(Arrays.asList(cur.split("\n")));
        return l;
    }
}
