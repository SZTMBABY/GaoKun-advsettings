package com.eta.advsettings;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;

/**
 * 让系统设置（LSPosed 模块在 com.android.settings 进程里）读写本应用的设置。
 */
public class PrefsProvider extends ContentProvider {

    public static final String AUTH = "com.eta.advsettings.prefs";
    private static final String TAG = "PenBatteryPrefs";

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Bundle call(String method, String key, Bundle extras) {
        Context c = getContext();
        if (c == null) return null;
        SharedPreferences sp = c.getSharedPreferences(PencilService.PREFS, Context.MODE_PRIVATE);

        if ("get".equals(method)) {
            return snapshot(sp);
        }
        if ("put".equals(method) && key != null && extras != null) {
            if (extras.containsKey("b")) {
                sp.edit().putBoolean(key, extras.getBoolean("b")).apply();
            }
            if (extras.containsKey("i")) {
                sp.edit().putInt(key, extras.getInt("i")).apply();
            }
            Log.i(TAG, "put " + key + " -> " + extras);
            if ("enabled".equals(key)) {
                applyEnabled(c, sp.getBoolean("enabled", false));
            }
            return snapshot(sp);
        }
        return null;
    }

    private static Bundle snapshot(SharedPreferences sp) {
        Bundle b = new Bundle();
        b.putBoolean("enabled", sp.getBoolean("enabled", false));
        b.putBoolean("detach_hint", sp.getBoolean("detach_hint", false));
        b.putInt("duration_sec", sp.getInt("duration_sec", 3));
        b.putInt("top_margin_dp", sp.getInt("top_margin_dp", 8));
        b.putInt("detach_delay_sec", sp.getInt("detach_delay_sec", 2));
        // 顺带给系统设置页显示实时状态：容量/在位/status
        int cap = PencilService.readIntDirect(PencilService.SYS_DIR + "capacity");
        int present = PencilService.readIntDirect(PencilService.SYS_DIR + "present");
        String status = PencilService.readStrDirect(PencilService.SYS_DIR + "status");
        b.putInt("capacity", cap);
        b.putInt("present", present);
        b.putString("status", status == null ? "" : status);
        return b;
    }

    private static void applyEnabled(Context c, boolean on) {
        Intent s = new Intent(c, PencilService.class);
        try {
            if (on) {
                if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(c)) {
                    Log.w(TAG, "no overlay permission yet");
                }
                if (Build.VERSION.SDK_INT >= 26) {
                    c.startForegroundService(s);
                } else {
                    c.startService(s);
                }
            } else {
                c.stopService(s);
            }
        } catch (Throwable t) {
            Log.w(TAG, "applyEnabled failed", t);
        }
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        return null;
    }

    @Override
    public String getType(Uri uri) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
