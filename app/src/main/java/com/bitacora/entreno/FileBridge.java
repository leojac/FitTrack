package com.bitacora.entreno;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.webkit.JavascriptInterface;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Puente que la pagina usa como window.AndroidFiles para guardar o compartir archivos. */
public class FileBridge {
    private final Activity act;
    private final Context ctx;

    FileBridge(Activity activity) {
        this.act = activity;
        this.ctx = activity.getApplicationContext();
    }

    /** Guarda el archivo en la carpeta Descargas (Android 10 o mas nuevo). Devuelve false si no se pudo. */
    @JavascriptInterface
    public boolean save(String name, String mime, String text) {
        if (Build.VERSION.SDK_INT < 29) return false;
        try {
            ContentValues v = new ContentValues();
            v.put(MediaStore.Downloads.DISPLAY_NAME, name);
            v.put(MediaStore.Downloads.MIME_TYPE, mime);
            v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            ContentResolver r = ctx.getContentResolver();
            Uri u = r.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            if (u == null) return false;
            try (OutputStream o = r.openOutputStream(u)) {
                if (o == null) return false;
                o.write(text.getBytes(StandardCharsets.UTF_8));
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Comparte el contenido como archivo adjunto (WhatsApp, Drive, correo...). Devuelve false si no se pudo. */
    @JavascriptInterface
    public boolean shareFile(final String name, final String mime, String text) {
        try {
            File dir = new File(ctx.getCacheDir(), "exports");
            if (!dir.exists() && !dir.mkdirs()) return false;
            File[] olds = dir.listFiles();
            if (olds != null) {
                for (File o : olds) o.delete();
            }
            File file = new File(dir, name);
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(text.getBytes(StandardCharsets.UTF_8));
            }
            final Uri uri = FileProvider.getUriForFile(ctx, ctx.getPackageName() + ".fileprovider", file);
            act.runOnUiThread(new Runnable() {
                @Override public void run() {
                    try {
                        Intent i = new Intent(Intent.ACTION_SEND);
                        i.setType(mime);
                        i.putExtra(Intent.EXTRA_STREAM, uri);
                        i.putExtra(Intent.EXTRA_SUBJECT, name);
                        i.setClipData(ClipData.newRawUri(name, uri));
                        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        act.startActivity(Intent.createChooser(i, "Compartir " + name));
                    } catch (Exception ignored) {
                    }
                }
            });
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Abre el menu de compartir de Android con el contenido como texto. */
    @JavascriptInterface
    public void share(final String title, final String text) {
        act.runOnUiThread(new Runnable() {
            @Override public void run() {
                try {
                    Intent i = new Intent(Intent.ACTION_SEND);
                    i.setType("text/plain");
                    i.putExtra(Intent.EXTRA_SUBJECT, title);
                    i.putExtra(Intent.EXTRA_TEXT, text);
                    act.startActivity(Intent.createChooser(i, title));
                } catch (Exception ignored) {
                }
            }
        });
    }
}
