package com.eta.advsettings;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.view.View;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * 在系统「设置」首页插入一栏「高级设置」，点击跳到本 App。
 *
 * 实测得到的四条结论：
 * 1. 这台机器的 Settings 用 androidx.preference，不是 framework 的 android.preference；
 * 2. 模块 classloader 看不到应用私有的 androidx 类，所有类型必须从目标 classloader 反射解析；
 * 3. 首页每一张“卡片”其实是 com.android.settingslib.widget.UntitledPreferenceCategory，
 *    所以入口项要包一层同类型 category 才有原生卡片外观；
 * 4. category 必须先 add 到 screen（获得 PreferenceManager）再放子项，否则 NPE。
 */
public class HookEntry implements IXposedHookLoadPackage {

    private static final String PKG_SETTINGS = "com.android.settings";
    private static final String PKG_SELF = "com.eta.advsettings";
    private static final String ACTIVITY = "com.eta.advsettings.MainActivity";
    private static final String KEY = "eta_adv_entry";
    private static final String TAG = "EtaAdv: ";

    /** onCreatePreferences 声明在父类上；hook 必须挂在声明类，再按实例类名过滤。 */
    private static final String[] HOME_CLASSES = {
            "com.android.settings.SettingsPreferenceFragment",
            "com.android.settings.dashboard.DashboardFragment",
    };

    private static final String NAME_FILTER = "TopLevelSettings";

    /** 想放的位置（0-based）：第 3 栏，正好在「crDroid 设置」上方。 */
    private static final int POSITION = 2;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) {
        if (lp == null || !PKG_SETTINGS.equals(lp.packageName)) return;

        for (String name : HOME_CLASSES) {
            try {
                Class<?> c = Class.forName(name, false, lp.classLoader);
                XC_MethodHook hook = new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam param) {
                        Object self = param.thisObject;
                        if (self == null) return;
                        if (!self.getClass().getName().contains(NAME_FILTER)) return;
                        try {
                            inject(self);
                        } catch (Throwable t) {
                            XposedBridge.log(TAG + "inject failed: " + t);
                        }
                    }
                };
                XposedBridge.hookAllMethods(c, "onCreatePreferences", hook);
                XposedBridge.hookAllMethods(c, "onResume", hook);
                XposedBridge.log(TAG + "hook installed: " + name);
                hookIcon(lp.classLoader);
            } catch (Throwable t) {
                XposedBridge.log(TAG + "hook " + name + " failed: " + t);
            }
        }
    }

    /** 清掉首页图标容器给这一项加的主题底色和着色，让自绘的黑圆保持原样。 */
    private void hookIcon(ClassLoader cl) {
        try {
            Class<?> cls = Class.forName("androidx.preference.PreferenceGroupAdapter", false, cl);
            XposedBridge.hookAllMethods(cls, "onBindViewHolder", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        Object posObj = param.args[1];
                        if (!(posObj instanceof Integer)) return;
                        Object pref = XposedHelpers.callMethod(param.thisObject, "getItem", (Integer) posObj);
                        if (pref == null) return;
                        if (!KEY.equals(XposedHelpers.callMethod(pref, "getKey"))) return;
                        Object itemObj = XposedHelpers.getObjectField(param.args[0], "itemView");
                        if (!(itemObj instanceof View)) return;
                        View item = (View) itemObj;
                        int iconId = item.getResources().getIdentifier("icon", "id", PKG_SETTINGS);
                        View icon = iconId != 0 ? item.findViewById(iconId) : null;
                        if (icon == null) icon = item.findViewById(android.R.id.icon);
                        if (icon == null) return;
                        final View iconView = icon;
                        final Object prefRef = pref;
                        Runnable clear = new Runnable() {
                            @Override public void run() {
                                // TopLevelSettings.onCreatePreferences 会
                                // icon.setTint(Utils.getHomepageIconColor())，必须清掉
                                try {
                                    Object d = XposedHelpers.callMethod(prefRef, "getIcon");
                                    if (d instanceof Drawable) {
                                        ((Drawable) d).setTintList(null);
                                    }
                                } catch (Throwable ignored) {
                                }
                                iconView.setBackground(null);
                                if (iconView instanceof android.widget.ImageView) {
                                    android.widget.ImageView iv =
                                            (android.widget.ImageView) iconView;
                                    iv.setImageTintList(null);
                                    iv.clearColorFilter();
                                }
                                // 图标容器（SettingsIconView）自绘的方圆角底色，直接把字段换成黑色
                                try {
                                    for (java.lang.reflect.Field f
                                            : iconView.getClass().getDeclaredFields()) {
                                        if (!android.graphics.drawable.Drawable.class
                                                .isAssignableFrom(f.getType())) continue;
                                        String n = f.getName().toLowerCase();
                                        if (!n.contains("background")) continue;
                                        f.setAccessible(true);
                                        android.graphics.drawable.GradientDrawable g =
                                                new android.graphics.drawable.GradientDrawable();
                                        // 与 App 的装饰艺术配色一致：深夜蓝底 + 暗金细边 + 方角
                                        g.setColor(0xFF1A1A2E);
                                        float dens = iconView.getResources()
                                                .getDisplayMetrics().density;
                                        g.setStroke(Math.max(1, Math.round(dens)), 0x99C9A227);
                                        g.setCornerRadius(0f);
                                        f.set(iconView, g);
                                        iconView.invalidate();
                                    }
                                } catch (Throwable ignored) {
                                }

                            }
                        };
                        clear.run();
                        // 系统图标容器会在绑定/布局之后再套一次底色和着色，延后纠正
                        item.post(clear);
                        item.postDelayed(clear, 120);
                    } catch (Throwable ignored) {
                    }
                }
            });
            XposedBridge.log(TAG + "icon hook installed");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "icon hook failed: " + t);
        }
    }

    private void inject(Object fragment) {
        if (fragment == null) return;
        final Object screen = call(fragment, "getPreferenceScreen");
        if (screen == null) return;

        final ClassLoader cl = screen.getClass().getClassLoader();
        final Class<?> prefCls, screenCls, groupCls, listenerCls;
        try {
            prefCls = Class.forName("androidx.preference.Preference", false, cl);
            screenCls = Class.forName("androidx.preference.PreferenceScreen", false, cl);
            groupCls = Class.forName("androidx.preference.PreferenceGroup", false, cl);
            listenerCls = Class.forName("androidx.preference.Preference$OnPreferenceClickListener", false, cl);
        } catch (Throwable t) {
            XposedBridge.log(TAG + "androidx.preference not visible: " + t);
            return;
        }
        if (!screenCls.isInstance(screen)) return;

        Object actObj = call(fragment, "getActivity");
        if (!(actObj instanceof Context)) return;
        final Context ctx = (Context) actObj;

        try {
            if (screenCls.getMethod("findPreference", CharSequence.class)
                    .invoke(screen, KEY) != null) {
                return;
            }
        } catch (Throwable ignored) {
        }

        Object pref;
        Object entry;
        try {
            pref = newPreference(ctx, cl, prefCls);
            call2(prefCls, pref, "setKey", String.class, KEY);
            call2(prefCls, pref, "setTitle", CharSequence.class, "高级设置");
            call2(prefCls, pref, "setSummary", CharSequence.class, "触控笔 · 分辨率");
            call2(prefCls, pref, "setPersistent", boolean.class, Boolean.FALSE);
            Drawable icon = staticIcon(ctx);
            if (icon != null) call2(prefCls, pref, "setIcon", Drawable.class, icon);
            call2(prefCls, pref, "setOnPreferenceClickListener", listenerCls,
                    clickListener(ctx, cl, listenerCls));

            // 首页卡片 = UntitledPreferenceCategory，包一层才有原生外观
            entry = pref;
            Object cat = newCategory(ctx, cl);
            if (cat != null) {
                groupCls.getMethod("addPreference", prefCls).invoke(screen, cat);
                groupCls.getMethod("addPreference", prefCls).invoke(cat, pref);
                entry = cat;
            } else {
                groupCls.getMethod("addPreference", prefCls).invoke(screen, pref);
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + "create failed: " + t);
            return;
        }

        place(screen, groupCls, prefCls, entry);
    }

    /**
     * 首页原生条目：HomepagePreference 的布局带图标缩进（图标和文字与系统项对齐）。
     * 图标必须只给符号本身，给完整彩色图标会被容器 tint 成一块纯色。
     */
    private Object newPreference(Context ctx, ClassLoader cl, Class<?> prefCls) throws Exception {
        try {
            Class<?> hpCls = Class.forName("com.android.settings.widget.HomepagePreference", false, cl);
            return hpCls.getConstructor(Context.class).newInstance(ctx);
        } catch (Throwable t) {
            XposedBridge.log(TAG + "HomepagePreference unavailable: " + t);
            return prefCls.getConstructor(Context.class).newInstance(ctx);
        }
    }

    private Object newCategory(Context ctx, ClassLoader cl) {
        try {
            Class<?> catCls = Class.forName(
                    "com.android.settingslib.widget.UntitledPreferenceCategory", false, cl);
            for (java.lang.reflect.Constructor<?> ctor : catCls.getConstructors()) {
                Class<?>[] ps = ctor.getParameterTypes();
                if (ps.length == 0 || !ps[0].isAssignableFrom(Context.class)) continue;
                Object[] argv = new Object[ps.length];
                argv[0] = ctx;
                for (int i = 1; i < ps.length; i++) {
                    argv[i] = ps[i] == int.class ? Integer.valueOf(0) : null;
                }
                try {
                    return ctor.newInstance(argv);
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + "no category: " + t);
        }
        return null;
    }

    private Object clickListener(final Context ctx, ClassLoader cl, Class<?> listenerCls) {
        return Proxy.newProxyInstance(cl, new Class[]{listenerCls}, new InvocationHandler() {
            @Override public Object invoke(Object proxy, Method m, Object[] args) {
                String n = m.getName();
                if ("onPreferenceClick".equals(n)) {
                    openApp(ctx);
                    return Boolean.TRUE;
                }
                if ("hashCode".equals(n)) return System.identityHashCode(proxy);
                if ("equals".equals(n)) {
                    return proxy == (args != null && args.length > 0 ? args[0] : null);
                }
                if ("toString".equals(n)) return "EtaAdvListener";
                return null;
            }
        });
    }

    /** 放到「crDroid 设置」那一栏上方；order 与目标项一致，稳定排序就会紧挨在前面。 */
    @SuppressWarnings("unchecked")
    private void place(Object screen, Class<?> groupCls, Class<?> prefCls, Object entry) {
        try {
            Field f = findListField(groupCls);
            if (f == null) return;
            f.setAccessible(true);
            Object v = f.get(screen);
            if (!(v instanceof List)) return;
            List<Object> list = (List<Object>) v;

            int idx = Math.min(POSITION, list.size());
            int order = Integer.MIN_VALUE;
            for (int i = 0; i < list.size(); i++) {
                Object o = list.get(i);
                if (o == entry) continue;
                String title = str(XposedHelpers.callMethod(o, "getTitle"));
                String key = str(XposedHelpers.callMethod(o, "getKey"));
                if (title.toLowerCase().contains("crdroid") || key.toLowerCase().contains("crdroid")) {
                    idx = i;
                    order = orderOf(o);
                    break;
                }
            }
            if (order == Integer.MIN_VALUE && !list.isEmpty()) {
                order = orderOf(list.get(Math.min(idx, list.size() - 1)));
            }

            list.remove(entry);
            if (idx > list.size()) idx = list.size();
            list.add(idx, entry);
            if (order != Integer.MIN_VALUE) {
                prefCls.getMethod("setOrder", int.class).invoke(entry, order);
            }
            Method notify = prefCls.getDeclaredMethod("notifyChanged");
            notify.setAccessible(true);
            notify.invoke(screen);
            XposedBridge.log(TAG + "placed at " + idx);
        } catch (Throwable t) {
            XposedBridge.log(TAG + "place failed: " + t);
        }
    }

    private static int orderOf(Object pref) {
        Object o = XposedHelpers.callMethod(pref, "getOrder");
        return o instanceof Integer ? (Integer) o : Integer.MIN_VALUE;
    }

    private static String str(Object o) {
        return o == null ? "" : o.toString();
    }

    private static Field findListField(Class<?> groupCls) {
        for (String n : new String[]{"mPreferences", "mPreferenceList"}) {
            try {
                return groupCls.getDeclaredField(n);
            } catch (Throwable ignored) {
            }
        }
        for (Field cand : groupCls.getDeclaredFields()) {
            if (List.class.isAssignableFrom(cand.getType())) return cand;
        }
        return null;
    }

    private void openApp(Context ctx) {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.setClassName(PKG_SELF, ACTIVITY);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Throwable t) {
            XposedBridge.log(TAG + "open app failed: " + t);
        }
    }

    /**
     * 光栅化成静态位图：AdaptiveIconDrawable 带前景/背景层状态，列表复用或页面重建后
     * 会出现只剩背景色块的情况；位图不会。
     */
    private Drawable staticIcon(Context ctx) {
        try {
            int size = Math.round(48 * ctx.getResources().getDisplayMetrics().density);
            if (size <= 0) size = 96;
            float s = size;

            Bitmap fg = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(fg);
            android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            float cx = s / 2f, cy = s / 2f;

            // 金色齿轮：外环 + 8 个齿
            p.setColor(0xFFD4AF37);
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(s * 0.07f);
            c.drawCircle(cx, cy, s * 0.185f, p);

            p.setStyle(android.graphics.Paint.Style.FILL);
            for (int i = 0; i < 8; i++) {
                c.save();
                c.rotate(i * 45f, cx, cy);
                c.drawRect(cx - s * 0.032f, cy - s * 0.315f, cx + s * 0.032f, cy - s * 0.185f, p);
                c.restore();
            }

            // 普通位图：深夜蓝底 + 金齿轮，四角透明。用自适应壳会被裁成方圆角并套主题底色。
            Bitmap icon = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas full = new Canvas(icon);
            android.graphics.Paint round = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            round.setColor(0xFF1A1A2E);
            full.drawCircle(cx, cy, s * 0.5f, round);

            // 暗金细环，呼应 App 的双层金线
            android.graphics.Paint ring = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            ring.setStyle(android.graphics.Paint.Style.STROKE);
            ring.setStrokeWidth(Math.max(1f, s * 0.016f));
            ring.setColor(0x99C9A227);
            full.drawCircle(cx, cy, s * 0.435f, ring);

            full.drawBitmap(fg, 0, 0, null);
            return new BitmapDrawable(ctx.getResources(), icon);
        } catch (Throwable t) {
            XposedBridge.log(TAG + "icon failed: " + t);
            return null;
        }
    }

    private static void call2(Class<?> cls, Object target, String name, Class<?> argType, Object arg)
            throws Exception {
        Method m = cls.getMethod(name, argType);
        m.setAccessible(true);
        m.invoke(target, arg);
    }

    private static Object call(Object target, String method) {
        try {
            Method m = target.getClass().getMethod(method);
            m.setAccessible(true);
            return m.invoke(target);
        } catch (Throwable t) {
            return null;
        }
    }
}
