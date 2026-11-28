package com.eta.advsettings;

import android.os.Handler;
import android.os.Looper;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;

/** 统一的 root 命令通道：后台线程执行，主线程回调。 */
final class Root {

    private Root() {}

    static final class Result {
        final int code;
        final String out;

        Result(int code, String out) {
            this.code = code;
            this.out = out == null ? "" : out;
        }

        boolean ok() {
            return code == 0;
        }

        String trim() {
            return out.trim();
        }
    }

    interface Cb {
        void onResult(Result r);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    static Result execSync(String cmd, int timeoutMs) {
        Process p = null;
        try {
            p = new ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start();
            if (!p.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) {
                p.destroy();
                return new Result(-1, "timeout");
            }
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            InputStream in = p.getInputStream();
            byte[] b = new byte[4096];
            int n;
            while ((n = in.read(b)) > 0) {
                buf.write(b, 0, n);
            }
            return new Result(p.exitValue(), new String(buf.toByteArray(), "UTF-8"));
        } catch (Throwable t) {
            return new Result(-1, String.valueOf(t));
        } finally {
            if (p != null) p.destroy();
        }
    }

    static void exec(final String cmd, final int timeoutMs, final Cb cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                final Result r = execSync(cmd, timeoutMs);
                if (cb != null) {
                    MAIN.post(new Runnable() {
                        @Override public void run() { cb.onResult(r); }
                    });
                }
            }
        }, "eta-root").start();
    }

    /** 只用来判断 su 是否可用（会触发一次授权弹窗）。 */
    static void probe(final Cb cb) {
        exec("id -u", 15000, cb);
    }
}
