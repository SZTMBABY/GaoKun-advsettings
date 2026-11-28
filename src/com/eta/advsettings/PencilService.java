package com.eta.advsettings;

import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;

public class PencilService extends Service {

    public static final String SYS_DIR = "/sys/class/power_supply/m-pencil/";
    public static final String PREFS = "pencil";
    private static final String TAG = "PenBattery";
    private static final String CHANNEL = "pencil";
    private static final int NOTIF_ID = 101;
    private static final int ERR = -2;
    private static final long DEBOUNCE_MS = 3000L;
    private static final int SU_AFTER_FAILURES = 6;
    /** 电量达到该值（100）才算"充满"：>=100 的掉充是停充，<=99 的掉充一律按取下处理。 */
    private static final int FULL_CAP = 100;

    private final Handler h = new Handler(Looper.getMainLooper());
    private HandlerThread bgThread;
    private Handler bg;
    private WindowManager wm;
    private View banner;

    private int lastPresent = -1;
    private boolean lastCharging = false;
    private boolean firstSample = true;
    private long lastBannerAt = -1;
    private long lastDetachAt = -1;
    private long dischargeSince = -1;
    private boolean detachShown = false;
    private int directFailures = 0;
    private int lastCap = -1;
    private volatile boolean useSu = false;
    /** 是否应继续轮询：只有屏幕点亮且已解锁才有意义（灭屏时悬浮窗看不见）。 */
    private volatile boolean polling = false;
    private BroadcastReceiver screenReceiver;

    private final Runnable hideRunnable = new Runnable() {
        @Override public void run() {
            hideBanner();
        }
    };

    private final Runnable pollRunnable = new Runnable() {
        @Override public void run() {
            try {
                sample();
            } catch (Throwable t) {
                Log.w(TAG, "sample failed", t);
            }
            int delay = useSu ? 1200 : 400;
            if (polling && bg != null) bg.postDelayed(this, delay);
        }
    };

    public static int readIntDirect(String path) {
        FileInputStream in = null;
        try {
            in = new FileInputStream(path);
            byte[] buf = new byte[64];
            int n = in.read(buf);
            if (n <= 0) return ERR;
            return Integer.parseInt(new String(buf, 0, n, "UTF-8").trim());
        } catch (Throwable t) {
            return ERR;
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) {}
        }
    }

    public static String readStrDirect(String path) {
        FileInputStream in = null;
        try {
            in = new FileInputStream(path);
            byte[] buf = new byte[128];
            int n = in.read(buf);
            if (n <= 0) return null;
            return new String(buf, 0, n, "UTF-8").trim();
        } catch (Throwable t) {
            return null;
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) {}
        }
    }

    public static int readIntSu(String path) {
        String s = execSu("cat " + path);
        if (s == null) return ERR;
        try {
            return Integer.parseInt(s.trim());
        } catch (Throwable t) {
            return ERR;
        }
    }

    public static String readStrSu(String path) {
        return execSu("cat " + path);
    }

    private static String execSu(String cmd) {
        Process p = null;
        try {
            p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line = r.readLine();
            p.waitFor();
            if (line == null) return null;
            line = line.trim();
            return line.isEmpty() ? null : line;
        } catch (Throwable t) {
            return null;
        } finally {
            if (p != null) p.destroy();
        }
    }

    @Override public IBinder onBind(Intent intent) {
        return null;
    }

    @Override public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        bgThread = new HandlerThread("pencil-poll");
        bgThread.start();
        bg = new Handler(bgThread.getLooper());
        createChannel();

        // 3.4：悬浮窗在灭屏／锁屏时不可见，那段时间既不弹窗也不采样；
        // 亮屏解锁后立即补采一次，灭屏期间吸附的笔仍能看到电量。
        screenReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                String a = intent == null ? null : intent.getAction();
                if (Intent.ACTION_SCREEN_OFF.equals(a)) {
                    stopPoll();
                } else if (Intent.ACTION_SCREEN_ON.equals(a) || Intent.ACTION_USER_PRESENT.equals(a)) {
                    if (shouldPoll()) startPoll();
                }
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(screenReceiver, filter);
        // 30 秒一次的兜底自检，防止广播丢失后一直停在"暂停"状态
        h.postDelayed(stateCheckRunnable, 30000);
    }

    /** 亮屏且没有锁屏遮挡才值得轮询，否则弹窗画在锁屏下面用户看不到。 */
    private boolean shouldPoll() {
        boolean interactive = true;
        boolean locked = false;
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null) interactive = pm.isInteractive();
            KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
            if (km != null) locked = km.isKeyguardLocked();
        } catch (Throwable t) {
            Log.w(TAG, "screen state check failed", t);
        }
        boolean want = interactive && !locked;
        Log.i(TAG, "shouldPoll: interactive=" + interactive + " locked=" + locked + " -> " + want);
        return want;
    }

    /** 兜底：广播偶尔收不到（尤其服务在锁屏状态下被拉起时），定期核对一次状态。 */
    private final Runnable stateCheckRunnable = new Runnable() {
        @Override public void run() {
            if (shouldPoll()) {
                if (!polling) {
                    Log.i(TAG, "watchdog: resuming polling");
                    startPoll();
                }
            } else if (polling) {
                stopPoll();
            }
            h.postDelayed(this, 30000);
        }
    };

    private void startPoll() {
        if (bg == null) return;
        if (!polling) {
            polling = true;
            Log.i(TAG, "polling started");
        }
        bg.removeCallbacks(pollRunnable);
        bg.post(pollRunnable);
    }

    private void stopPoll() {
        if (polling) Log.i(TAG, "polling stopped (screen off/locked)");
        polling = false;
        if (bg != null) bg.removeCallbacks(pollRunnable);
        h.removeCallbacks(hideRunnable);
        hideBanner();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        startAsForeground();
        // 只有亮屏已解锁时才轮询；灭屏期间由 SCREEN_OFF/SCREEN_ON 广播控制启停
        if (shouldPoll()) startPoll();
        if (intent != null) {
            String action = intent.getStringExtra("action");
            if ("test".equals(action) || "test_detach".equals(action)
                    || "test_full".equals(action) || "test_alert".equals(action)) {
                final int mode;
                if ("test_detach".equals(action)) mode = PenCardView.MODE_DETACH;
                else if ("test_full".equals(action)) mode = PenCardView.MODE_FULL;
                else if ("test_alert".equals(action)) mode = PenCardView.MODE_ALERT;
                else mode = PenCardView.MODE_ATTACH;
                final int cap = readIntDirect(SYS_DIR + "capacity");
                h.postDelayed(new Runnable() {
                    @Override public void run() {
                        showBanner(cap >= 0 ? cap : 100, mode);
                    }
                }, 300);
            }
        }
        return START_STICKY;
    }

    @Override public void onDestroy() {
        polling = false;
        h.removeCallbacks(stateCheckRunnable);
        if (bg != null) bg.removeCallbacks(pollRunnable);
        if (screenReceiver != null) {
            try { unregisterReceiver(screenReceiver); } catch (Throwable ignored) {}
            screenReceiver = null;
        }
        if (bgThread != null) bgThread.quitSafely();
        h.removeCallbacks(hideRunnable);
        hideBanner();
        super.onDestroy();
    }

    private int bannerDurationMs() {
        int sec = getSharedPreferences(PREFS, MODE_PRIVATE).getInt("duration_sec", 3);
        if (sec < 1) sec = 1;
        if (sec > 10) sec = 10;
        return sec * 1000;
    }

    /** 摘笔提示的等待时间，默认 0（立即），可在设置页调 0–10 秒。 */
    private long detachDelayMs() {
        int sec = getSharedPreferences(PREFS, MODE_PRIVATE).getInt("detach_delay_sec", 0);
        if (sec < 0) sec = 0;
        if (sec > 10) sec = 10;
        return sec * 1000L;   // 0 = 状态一变就提示
    }

    private boolean detachHintEnabled() {
        return getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean("detach_hint", false);
    }

    private void sample() {
        int present = readIntDirect(SYS_DIR + "present");
        int cap = readIntDirect(SYS_DIR + "capacity");
        String status = readStrDirect(SYS_DIR + "status");

        if (present == ERR || cap == ERR) {
            directFailures++;
            if (directFailures >= SU_AFTER_FAILURES && !useSu) {
                useSu = true;
                Log.w(TAG, "direct read failed " + directFailures + " times, switching to su");
            }
        } else {
            directFailures = 0;
        }

        if (useSu) {
            present = readIntSu(SYS_DIR + "present");
            cap = readIntSu(SYS_DIR + "capacity");
            status = readStrSu(SYS_DIR + "status");
        }
        if (present == ERR || cap == ERR || present < 0 || cap < 0) {
            lastPresent = -1;
            firstSample = true;
            return;
        }

        boolean charging = "Charging".equals(status) || "Full".equals(status);
        boolean attached = present == 1;
        long now = SystemClock.elapsedRealtime();

        if (firstSample) {
            firstSample = false;
            lastPresent = present;
            lastCharging = charging;
            dischargeSince = charging ? -1 : now;
            detachShown = !charging;
            Log.i(TAG, "init present=" + present + " cap=" + cap + " status=" + status);
            return;
        }

        boolean attachEvent = lastPresent == 0 && present == 1;
        // 只有先确认"离开充电状态至少 1.5 秒"，再回到 Charging/Full 才算一次吸附，
        // 避免满电附近 EC 在 Full/Discharging 之间抖动导致反复弹窗
        boolean chargeEvent = attached && !lastCharging && charging
                && dischargeSince > 0 && (now - dischargeSince) >= 300;

        if (charging) {
            dischargeSince = -1;
            detachShown = false;
        } else if (dischargeSince < 0) {
            dischargeSince = now;
        }

        if ((attachEvent || chargeEvent) && (lastBannerAt < 0 || now - lastBannerAt > DEBOUNCE_MS)) {
            lastBannerAt = now;
            final int c = cap;
            Log.i(TAG, "trigger attach=" + attachEvent + " charge=" + chargeEvent
                    + " cap=" + c + " status=" + status);
            h.post(new Runnable() {
                @Override public void run() {
                    showBanner(c, PenCardView.MODE_ATTACH);
                }
            });
        }

        // 摘笔提示（2026-11-27 实测订正）：MCU 只在状态"变化"时上报。吸附充电 → charging=1；
        // 充满停充 → charging=0，status 变 Discharging；而真正取下时若本来没在充电，MCU 一条事件都不发
        // （status 保持原值）。所以只有"充电被中断"（cap < FULL_CAP）才是可检测的取下；
        // 3.5 起：只有 cap=100 的掉充算"充满停充"，<=99 的掉充一律按取下处理。
        boolean fullStop = !charging && cap >= FULL_CAP;
        if (lastCharging && fullStop)
            Log.i(TAG, "charge done cap=" + cap + " (full stop, not detach)");
        // 充电中偶尔会有瞬时掉充（碰一下笔、EC 抖动），给 800ms 下限，避免误弹
        long detachNeed = Math.max(detachDelayMs(), 800L);
        if (detachHintEnabled() && !charging && !fullStop && !detachShown && dischargeSince > 0
                && (now - dischargeSince) >= detachNeed
                && (lastDetachAt < 0 || now - lastDetachAt > DEBOUNCE_MS)) {
            detachShown = true;
            lastDetachAt = now;
            final int detachCap = cap;
            Log.i(TAG, "trigger detach cap=" + cap + " status=" + status);
            h.post(new Runnable() {
                @Override public void run() {
                    showBanner(detachCap, PenCardView.MODE_DETACH);
                }
            });
        }

        if (present != lastPresent || charging != lastCharging) {
            Log.i(TAG, "state present=" + present + " charging=" + charging
                    + " cap=" + cap + " status=" + status);
        }
        lastPresent = present;
        lastCharging = charging;
        lastCap = cap;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private int statusBarHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (id > 0) return getResources().getDimensionPixelSize(id);
        return dp(28);
    }

    private void showBanner(int cap, int mode) {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            Log.w(TAG, "no overlay permission");
            return;
        }
        if (banner != null) {
            try { wm.removeView(banner); } catch (Throwable ignored) {}
            banner = null;
        }
        h.removeCallbacks(hideRunnable);

        String status = readStrDirect(SYS_DIR + "status");
        String model = readStrDirect(SYS_DIR + "model_name");
        boolean charging = "Charging".equals(status) || "Full".equals(status);

        PenCardView card = new PenCardView(this);
        card.setState(mode, cap, charging || mode == PenCardView.MODE_FULL,
                model == null ? "HUAWEI M-Pencil" : model);

        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : 2002;
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                type, flags, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        int topDp = getSharedPreferences(PREFS, MODE_PRIVATE).getInt("top_margin_dp", 8);
        if (topDp < 0) topDp = 0;
        if (topDp > 40) topDp = 40;
        lp.y = statusBarHeight() + dp(topDp);
        // 不设半透明：FLAG_NOT_TOUCHABLE 会被系统强制压到 0.8，导致深色卡片发灰，
        // 所以改用 NOT_TOUCH_MODAL（窗口外照样点得穿），保持原始不透明度。
        lp.alpha = 1f;

        banner = card;
        card.setTranslationY(-dp(12));
        card.setAlpha(0f);
        try {
            wm.addView(card, lp);
        } catch (Throwable t) {
            banner = null;
            Log.w(TAG, "addView failed", t);
            return;
        }
        card.animate().translationY(0f).alpha(1f).setDuration(180).start();
        h.postDelayed(hideRunnable, bannerDurationMs());
        Log.i(TAG, "banner shown cap=" + cap + " mode=" + mode);
    }

    private void hideBanner() {
        final View v = banner;
        if (v == null) return;
        banner = null;
        v.animate().translationY(-dp(12)).alpha(0f).setDuration(200)
                .withEndAction(new Runnable() {
                    @Override public void run() {
                        try { wm.removeView(v); } catch (Throwable ignored) {}
                    }
                }).start();
    }

    private void createChannel() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            NotificationChannel ch = new NotificationChannel(CHANNEL, "手写笔监听",
                    NotificationManager.IMPORTANCE_MIN);
            ch.setShowBadge(false);
            ch.setDescription("保持监听 M-Pencil 吸附与电量");
            nm.createNotificationChannel(ch);
        } catch (Throwable ignored) {}
    }

    private void startAsForeground() {
        Intent i = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("笔电量")
                .setContentText("正在监听 M-Pencil 吸附")
                .setOngoing(true)
                .setShowWhen(false)
                .setContentIntent(pi)
                .build();
        startForeground(NOTIF_ID, n);
    }
}
