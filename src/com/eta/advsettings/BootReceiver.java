package com.eta.advsettings;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

public class BootReceiver extends BroadcastReceiver {

    /** 开机、应用被覆盖安装（MY_PACKAGE_REPLACED）后都把监听拉起来。 */
    @Override public void onReceive(Context context, Intent intent) {
        SharedPreferences sp = context.getSharedPreferences("pencil", Context.MODE_PRIVATE);
        if (!sp.getBoolean("enabled", false)) return;
        Intent s = new Intent(context, PencilService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(s);
            } else {
                context.startService(s);
            }
        } catch (Throwable ignored) {}
    }
}
