package com.example.pdfeditor;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;

import androidx.activity.result.ActivityResult;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.io.OutputStream;

@CapacitorPlugin(name = "SaveFile")
public class SaveFilePlugin extends Plugin {

    @PluginMethod
    public void save(final PluginCall call) {
        final String filename = call.getString("filename", "document.pdf");
        final String data = call.getString("data");
        final String mime = call.getString("mime", "application/pdf");
        if (data == null) {
            call.reject("no data");
            return;
        }
        if (Build.VERSION.SDK_INT >= 29) {
            // حفظ مباشر في مجلد Download بدون أي نافذة وبدون صلاحيات
            new Thread(new Runnable() {
                @Override
                public void run() {
                    Uri uri = null;
                    ContentResolver cr = getContext().getContentResolver();
                    try {
                        byte[] bytes = Base64.decode(data, Base64.DEFAULT);
                        ContentValues v = new ContentValues();
                        v.put(MediaStore.MediaColumns.DISPLAY_NAME, filename);
                        v.put(MediaStore.MediaColumns.MIME_TYPE, mime);
                        v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                        v.put(MediaStore.MediaColumns.IS_PENDING, 1);
                        uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                        if (uri == null) throw new Exception("insert failed");
                        OutputStream os = cr.openOutputStream(uri);
                        if (os == null) throw new Exception("cannot open output");
                        os.write(bytes);
                        os.flush();
                        os.close();
                        ContentValues done = new ContentValues();
                        done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                        cr.update(uri, done, null, null);
                        String shown = filename;
                        android.database.Cursor c = cr.query(uri, new String[]{MediaStore.MediaColumns.DISPLAY_NAME}, null, null, null);
                        if (c != null) {
                            if (c.moveToFirst()) shown = c.getString(0);
                            c.close();
                        }
                        JSObject r = new JSObject();
                        r.put("saved", true);
                        r.put("where", "downloads");
                        r.put("name", shown);
                        call.resolve(r);
                    } catch (Exception e) {
                        if (uri != null) {
                            try { cr.delete(uri, null, null); } catch (Exception ignored) { }
                        }
                        call.reject("write failed: " + e.getMessage());
                    }
                }
            }).start();
            return;
        }
        // أندرويد 9 وأقدم: نافذة اختيار مكان الحفظ
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(mime);
        intent.putExtra(Intent.EXTRA_TITLE, filename);
        startActivityForResult(call, intent, "saveResult");
    }

    @ActivityCallback
    private void saveResult(final PluginCall call, ActivityResult result) {
        if (call == null) return;
        if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null || result.getData().getData() == null) {
            JSObject r = new JSObject();
            r.put("saved", false);
            r.put("cancelled", true);
            call.resolve(r);
            return;
        }
        final Uri uri = result.getData().getData();
        final String data = call.getString("data");
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    byte[] bytes = Base64.decode(data, Base64.DEFAULT);
                    OutputStream os = getContext().getContentResolver().openOutputStream(uri, "wt");
                    if (os == null) throw new Exception("cannot open output");
                    os.write(bytes);
                    os.flush();
                    os.close();
                    JSObject r = new JSObject();
                    r.put("saved", true);
                    call.resolve(r);
                } catch (Exception e) {
                    call.reject("write failed: " + e.getMessage());
                }
            }
        }).start();
    }
}
