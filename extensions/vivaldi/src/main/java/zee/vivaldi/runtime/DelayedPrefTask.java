// Zee-Vivaldi 1.1.1 runtime (GPL-3.0). Adapted from Zahid Brave Exp1
// DelayedPrefTask pattern: schedule only at onProfileAdded, apply delayed
// staggered on main thread, once-ever flag per helper id. Vivaldi Profile
// accessors differ from Brave: i()=isOffTheRecord, h()=native-alive
// (dexdump-verified 8.3.4192.96); resolved reflectively by name here.
// Audit 1.1.1: a postDelayed failure no longer wedges started=true forever
// (reset on failure, pending ids kept for the next schedule), and a failed
// helper retries with backoff instead of waiting for the next launch.
// VIV-08: isOtr/nativeAlive are tri-state. An unknown Profile shape
// (accessor missing, wrong return type, or invoke failure) must NOT fail
// open as "not OTR" / "native alive": the pref write is skipped for this
// launch with a Log.w diagnostic, and the once-ever flag stays unwritten
// so a later launch (known shape) can still apply it.
package zee.vivaldi.runtime;

import java.io.File;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class DelayedPrefTask {
    private static final Set<Integer> PENDING = new HashSet<>();
    private static final Map<Integer, Integer> ATTEMPTS = new HashMap<>();
    private static final int MAX_ATTEMPTS = 6;
    private static Object profile;
    private static boolean started;

    private DelayedPrefTask() {}

    public static synchronized void schedule(int id, Object p) {
        try {
            if (p == null) return;
            Boolean otr = isOtr(p);
            if (otr == null) {
                // VIV-08: unknown shape -> skip, do not fail open.
                android.util.Log.w("ZeeVivaldiDelayedPref",
                        "schedule id=" + id + " skipped: isOffTheRecord accessor "
                                + "unknown shape on " + p.getClass().getName());
                return;
            }
            if (otr) return;
            profile = p;
            PENDING.add(id);
            if (started) return;
            started = true;
            try {
                postDelayed(new Runnable() {
                    @Override public void run() { runAll(); }
                }, 6000L);
            } catch (Throwable t) {
                // Not stuck: next schedule() retries the post.
                started = false;
            }
        } catch (Throwable ignored) {}
    }

    /** VIV-08 tri-state: TRUE/FALSE only for a verified boolean accessor;
     *  null = unknown shape (missing / wrong return type / invoke failed /
     *  non-Boolean result). Callers must skip on null, never fail open. */
    private static Boolean boolAccessor(Object p, String name) {
        try {
            Method m = p.getClass().getMethod(name);
            Class<?> rt = m.getReturnType();
            if (rt != boolean.class && rt != Boolean.class) return null;
            Object r = m.invoke(p);
            return (r instanceof Boolean) ? (Boolean) r : null;
        } catch (Throwable t) { return null; }
    }

    private static Boolean isOtr(Object p) {
        return boolAccessor(p, "i");
    }

    private static Boolean nativeAlive(Object p) {
        return boolAccessor(p, "h");
    }

    private static void postDelayed(Runnable r, long ms) throws Exception {
        Class<?> looper = Class.forName("android.os.Looper");
        Object main = looper.getMethod("getMainLooper").invoke(null);
        Class<?> handler = Class.forName("android.os.Handler");
        Object h = handler.getConstructor(looper).newInstance(main);
        handler.getMethod("postDelayed", Runnable.class, long.class).invoke(h, r, ms);
    }

    private static File flagFile(int id) {
        try {
            Class<?> at = Class.forName("android.app.ActivityThread");
            Object app = at.getMethod("currentApplication").invoke(null);
            if (app == null) return null;
            Object dir = app.getClass().getMethod("getFilesDir").invoke(app);
            return new File((File) dir, "zee_vivaldi_pref_110_" + id);
        } catch (Throwable t) { return null; }
    }

    private static synchronized void runAll() {
        final Object p = profile;
        final Integer[] ids = PENDING.toArray(new Integer[0]);
        PENDING.clear();
        started = false;
        if (p == null) return;
        for (int i = 0; i < ids.length; i++) {
            final int id = ids[i];
            try {
                postDelayed(new Runnable() {
                    @Override public void run() { runOne(id, p); }
                }, i * 1000L);
            } catch (Throwable t) {
                retryLater(id, p);
            }
        }
    }

    private static void retryLater(final int id, final Object p) {
        int attempt;
        synchronized (DelayedPrefTask.class) {
            Integer prev = ATTEMPTS.get(id);
            attempt = (prev == null ? 0 : prev) + 1;
            if (attempt > MAX_ATTEMPTS) {
                ATTEMPTS.remove(id);
                return;
            }
            ATTEMPTS.put(id, attempt);
        }
        try {
            postDelayed(new Runnable() {
                @Override public void run() { runOne(id, p); }
            }, 5000L * attempt);
        } catch (Throwable t) {
            // Give up this launch; flag is unwritten so the next
            // onProfileAdded schedule retries from scratch.
            synchronized (DelayedPrefTask.class) {
                ATTEMPTS.remove(id);
            }
        }
    }

    private static void runOne(int id, Object p) {
        try {
            File flag = flagFile(id);
            if (flag != null && flag.exists()) {
                synchronized (DelayedPrefTask.class) { ATTEMPTS.remove(id); }
                return;
            }
            Boolean alive = nativeAlive(p);
            if (alive == null) {
                // VIV-08: unknown shape -> skip this launch (no retry loop:
                // the shape will not change within a launch), flag stays
                // unwritten so the next launch can still apply the pref.
                synchronized (DelayedPrefTask.class) { ATTEMPTS.remove(id); }
                android.util.Log.w("ZeeVivaldiDelayedPref",
                        "runOne id=" + id + " skipped: native-alive accessor "
                                + "unknown shape on " + p.getClass().getName());
                return;
            }
            if (!alive) {
                retryLater(id, p);
                return;
            }
            Class<?> pm = Class.forName(
                "org.chromium.chrome.browser.profiles.ProfileManager");
            Method helper = null;
            for (Method m : pm.getDeclaredMethods()) {
                if (m.getName().equals("zeePref" + id)
                        && m.getParameterTypes().length == 1) { helper = m; break; }
            }
            if (helper == null) {
                retryLater(id, p);
                return;
            }
            helper.setAccessible(true);
            Object ok = helper.invoke(null, p);
            if (Boolean.TRUE.equals(ok)) {
                synchronized (DelayedPrefTask.class) { ATTEMPTS.remove(id); }
                if (flag != null) {
                    try { flag.createNewFile(); } catch (Throwable ignored) {}
                }
            } else {
                retryLater(id, p);
            }
        } catch (Throwable t) {
            retryLater(id, p);
        }
    }
}
