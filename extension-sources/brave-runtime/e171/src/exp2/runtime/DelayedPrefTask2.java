// Experimental 2 runtime (GPL-3.0): once-ever deferred pref writes,
// IO-thread flag files, no main-thread disk IO (Experimental 1 lessons,
// upstream Blue/Heval/kveld9 + ReVanced patterns, credit in Exp2Patches.kt).
package exp2.runtime;

import android.content.Context;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;

import org.chromium.chrome.browser.profiles.Profile;
import org.chromium.chrome.browser.profiles.ProfileManager;

import java.io.File;
import java.lang.reflect.Method;

public final class DelayedPrefTask2 implements Runnable {
    // 1.0.2 efficiency/UX: settings now land at +4s, 1s apart (was
    // +6s/1.5s, so the last default helper landed ~10.5s after launch).
    // Still completely off the startup path and once-ever; flag prefix
    // unchanged so existing installs do not re-write prefs.
    private static final long DELAY_MS = 4000L;
    private static final long STAGGER_MS = 1000L;
    // 1.0.5 once-ever flag prefix; bump the version digits in a future
    // bundle to re-apply every helper exactly once more.
    private static final String FLAG_PREFIX = "exp2_applied_101_";
    private static final boolean[] PENDING = new boolean[16];
    private static final boolean[] DONE = new boolean[16];
    private static Object profile;
    private static boolean started;
    private static boolean passActive; // 1.0.6: one apply pass at a time
    private static volatile File filesDir;
    private static volatile boolean filesDirResolved;

    private DelayedPrefTask2() {
    }

    /** Called from ProfileManager.onProfileAdded. Must stay near-free. */
    public static void schedule(int id, Object p) {
        if (p == null || id < 0 || id >= PENDING.length) return;
        // 1.0.31 (mirrors Experimental 1 1.0.24): never apply to an
        // off-the-record (Incognito) profile. schedule() captured the
        // FIRST profile added; starting straight into Incognito could
        // make that the OTR profile - prefs would write to the
        // throwaway OTR profile, once-ever flags would mark them done,
        // and the regular profile would never get them. Worse, closing
        // Incognito during the +4s.. stagger destroys that profile and
        // the helper's native PrefService resolver on a destroyed
        // profile risks an uncatchable native CHECK. Record nothing
        // for OTR, so a later regular profile schedules normally.
        // Unknown type / accessor failure also returns (pinned build,
        // h() verified in stock dex - see Profile stub).
        try {
            if (!(p instanceof Profile) || ((Profile) p).h()) return;
        } catch (Throwable ignored) {
            return;
        }
        synchronized (PENDING) {
            if (PENDING[id] || DONE[id]) return;
            // 1.0.6: NO flag check here. 1.0.5 checked the flag file inside
            // schedule() on the startup (main) thread, inside the lock, for
            // every patch: reflection Context lookup + getFilesDir() (disk
            // stat/mkdir) + File.exists() x9 during onProfileAdded. The
            // once-ever check now happens in run() at +6s, off the startup
            // path; schedule() only records the id and posts one Handler.
            PENDING[id] = true;
            if (profile == null) profile = p;
            if (started) return;
            started = true;
        }
        // 1.0.4: no thread spawn at startup; the main looper holds the delay.
        // 1.0.22 (mirrors Experimental 1 1.0.18): check the post result.
        // Ignoring a failed/throwing post left started stuck true and no
        // helper ever ran in that process. On failure reset started and
        // keep PENDING/profile so the next profile addition retries.
        if (!postSafeMain(new DelayedPrefTask2(), DELAY_MS)) {
            // A failed post must release this id as well as the started
            // latch; otherwise a later schedule(id, ...) sees PENDING[id]
            // and returns without ever retrying the task.
            synchronized (PENDING) {
                PENDING[id] = false;
                started = false;
                if (!anyPending()) profile = null;
            }
        }
    }

    /** Throw-guarded Handler post; false if it did not queue. */
    private static boolean postSafe(Handler h, Runnable r, long delayMs) {
        try {
            return h.postDelayed(r, delayMs);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * 1.0.23: main-handler construction inside the guard. schedule() and
     * the run() deferral built new Handler(Looper.getMainLooper()) as a
     * postSafe argument, so a construction throw (null looper) escaped
     * the guard onto the onProfileAdded startup path and left started
     * stuck true. Now construction failure is just a failed post.
     */
    private static boolean postSafeMain(Runnable r, long delayMs) {
        try {
            return new Handler(Looper.getMainLooper()).postDelayed(r, delayMs);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean flagExists(int id) {
        // 1.0.11 (mirrors Experimental 1 1.0.16): fail open. A throw here
        // skipped finishOne(), leaving passActive stuck for the whole
        // process and every later pass deferring forever.
        try {
            File dir = filesDir();
            return dir != null && new File(dir, FLAG_PREFIX + id).exists();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void markDone(int id) {
        File dir = filesDir();
        if (dir == null) return;
        try {
            new File(dir, FLAG_PREFIX + id).createNewFile();
        } catch (Throwable ignored) {
            // Fail open: no flag recorded, helper retries next launch.
        }
    }

    /** App files dir via reflected application Context; cached, may be null. */
    private static File filesDir() {
        if (filesDirResolved) return filesDir;
        File dir = null;
        try {
            Context ctx = applicationContext();
            if (ctx != null) dir = ctx.getFilesDir();
        } catch (Throwable ignored) {
            dir = null;
        }
        // 1.0.8: cache SUCCESS only. 1.0.7 cached failure too, so one
        // transient null Context at +6s disabled once-ever flags for the
        // whole process (writes repeated every launch). Reflection now
        // runs on the IO thread, so retrying next pass is cheap.
        if (dir != null) {
            filesDir = dir;
            filesDirResolved = true;
        }
        return dir;
    }

    private static Context applicationContext() {
        // ReVanced integrations Utils.getContext() route (see header).
        try {
            Method m = Class.forName("android.app.ActivityThread")
                    .getMethod("currentApplication");
            Object app = m.invoke(null);
            if (app instanceof Context) return (Context) app;
        } catch (Throwable ignored) {
        }
        try {
            Method m = Class.forName("android.app.AppGlobals")
                    .getMethod("getInitialApplication");
            Object app = m.invoke(null);
            if (app instanceof Context) return (Context) app;
        } catch (Throwable ignored) {
        }
        return null;
    }

    @Override
    public void run() {
        // 1.0.6 (mirrors Experimental 1 1.0.14): a second profile added
        // mid-stagger schedules another pass whose +4s timer can fire
        // while the first pass is still staggering helpers. Two
        // concurrent passes could run the same helper twice (flag not
        // yet marked) and spawn two IO threads. Defer this pass until
        // the active one finishes; PENDING stays intact meanwhile.
        synchronized (PENDING) {
            if (passActive) {
                // 1.0.22: deferral post checked too (Exp1 1.0.18); on
                // failure reset started, PENDING/profile retained, so the
                // next profile addition reschedules instead of losing the
                // pass with started stuck true.
                if (!postSafeMain(this, 2000L)) {
                    started = false;
                }
                return;
            }
            passActive = true;
        }
        // Main thread, +4s after startup. Snapshot PENDING and capture +
        // clear the static profile reference atomically; clear PENDING and
        // reset `started` so a later profile can schedule its own pass
        // (1.0.6 left both stuck for the process lifetime).
        final boolean[] pending;
        final Profile p;
        synchronized (PENDING) {
            pending = PENDING.clone();
            // 1.0.22 (mirrors Experimental 1 1.0.17): filter DONE ids from
            // the snapshot. A second profile added mid-pass re-queued ids
            // whose helpers had not finished yet; the deferred pass then
            // re-ran them after DONE was set (failed helper / no filesDir
            // meant re-writing prefs in the same process).
            for (int i = 0; i < pending.length; i++) {
                if (DONE[i]) pending[i] = false;
            }
            java.util.Arrays.fill(PENDING, false);
            started = false;
            p = (profile instanceof Profile) ? (Profile) profile : null;
            profile = null;
        }
        if (p == null) {
            // 1.0.31 (mirrors Experimental 1 1.0.22): do not lose the
            // snapshot. PENDING was already cleared above; returning
            // here dropped the helpers for the whole process. Re-queue
            // (DONE filtered) so the next profile addition retries.
            synchronized (PENDING) {
                for (int i = 0; i < pending.length; i++) {
                    if (pending[i] && !DONE[i]) PENDING[i] = true;
                }
                started = false;
                passActive = false;
            }
            return;
        }
        // Count helpers that will actually run.
        int total = 0;
        for (int id = 0; id < pending.length; id++) {
            if (pending[id]) total++;
        }
        if (total == 0) { clearPassActive(); return; }
        // 1.0.7: lazy IO thread (created at +4s, never at startup) owns ALL
        // flag-file/reflection work; main thread only runs pref helpers.
        // 1.0.22 (mirrors Experimental 1 1.0.19): setup in one guard. An
        // io.start() throw or null looper (thread died) previously lost
        // the snapshot and stuck passActive for the whole process. On
        // failure re-queue the snapshot (DONE filtered) and restore the
        // profile so the next profile addition retries in this process.
        final HandlerThread io = new HandlerThread("exp2-io");
        final Handler ioHandler;
        final Handler mainHandler;
        try {
            io.start();
            Looper ioLooper = io.getLooper();
            if (ioLooper == null) throw new IllegalStateException("io looper");
            ioHandler = new Handler(ioLooper);
            mainHandler = new Handler(Looper.getMainLooper());
        } catch (Throwable setupFailed) {
            synchronized (PENDING) {
                for (int i = 0; i < pending.length; i++) {
                    if (pending[i] && !DONE[i]) PENDING[i] = true;
                }
                if (profile == null) profile = p;
                started = false;
                passActive = false;
            }
            try { io.quitSafely(); } catch (Throwable ignored) { }
            return;
        }
        final int[] remaining = { total };
        // 1.0.31 battery/RAM (mirrors Experimental 1 1.0.24): check ALL
        // once-ever flags in ONE IO task. Before, each helper got its
        // own IO slot staggered 1s apart, so on every normal launch
        // (all flags already set) the IO thread, its stack and the
        // wakeups lived ~2-3s doing nothing. Now the normal launch is
        // one IO frame and the thread quits immediately; only helpers
        // that actually run are staggered 1s apart on main, exactly as
        // before. No disk IO in any main-thread frame. Every post is
        // throw-guarded via postSafe (1.0.22): a failed/throwing post
        // marks DONE in-process (flag file stays success-only, retry
        // next launch) and finishes the slot, instead of skipping
        // finishOne() and sticking passActive for the process.
        if (!postSafe(ioHandler, new Runnable() {
            public void run() {
                int slot = 0;
                for (int id = 0; id < pending.length; id++) {
                    if (!pending[id]) continue;
                    final int helperId = id;
                    if (flagExists(helperId)) {
                        synchronized (PENDING) { DONE[helperId] = true; }
                        finishOne(io, remaining);
                        continue;
                    }
                    if (!postSafe(mainHandler, new Runnable() {
                        public void run() {
                            final boolean ok = runHelper(helperId, p);
                            if (!postSafe(ioHandler, new Runnable() {
                                public void run() {
                                    // 1.0.11 (mirrors Experimental 1 1.0.15):
                                    // DONE in-process even on failure, so a
                                    // second profile in this process does not
                                    // re-run the helper and re-write its other
                                    // prefs. Flag file stays success-only, so
                                    // retry next launch is unchanged.
                                    synchronized (PENDING) { DONE[helperId] = true; }
                                    if (ok) {
                                        markDone(helperId);
                                    }
                                    finishOne(io, remaining);
                                }
                            }, 0L)) {
                                synchronized (PENDING) { DONE[helperId] = true; }
                                finishOne(io, remaining);
                            }
                        }
                    }, STAGGER_MS * slot++)) {
                        synchronized (PENDING) { DONE[helperId] = true; }
                        finishOne(io, remaining);
                    }
                }
            }
        }, 0L)) {
            for (int id = 0; id < pending.length; id++) {
                if (!pending[id]) continue;
                synchronized (PENDING) { DONE[id] = true; }
                finishOne(io, remaining);
            }
        }
    }

    private static boolean anyPending() {
        for (boolean value : PENDING) if (value) return true;
        return false;
    }

    private static void clearPassActive() {
        synchronized (PENDING) { passActive = false; }
    }

    private static void finishOne(HandlerThread io, int[] remaining) {
        synchronized (remaining) {
            if (--remaining[0] <= 0) {
                try { io.quitSafely(); } catch (Throwable ignored) { }
                clearPassActive();
            }
        }
    }

    private static boolean runHelper(int id, Profile p) {
        // 1.0.31 (mirrors Experimental 1 1.0.24): re-verify on the main
        // thread right before the native PrefService resolver runs:
        // still the regular profile and its native pointer still alive
        // (g()). Destruction callbacks are main-thread too, so nothing
        // can destroy it between this check and the helper call in the
        // same runnable. Failure = false, no flag file, retry next
        // launch.
        try {
            if (p == null || p.h() || !p.g()) return false;
        } catch (Throwable ignored) {
            return false;
        }
        boolean ok;
        try {
            switch (id) {
                case 1: ok = ProfileManager.exp2AutoplayOff(p); break;
                case 2: ok = ProfileManager.exp2Web3Off(p); break;
                case 4: ok = ProfileManager.exp2Pip(p); break;
                default: return false;
            }
        } catch (Throwable ignored) {
            // Helper threw: do not flag it done, retry next launch, never
            // crash Brave.
            return false;
        }
        // 1.0.6: helpers return false when any pref write threw (per-pref
        // catch) or PrefService was null; only success earns the flag
        // (1.0.7: caller marks it on the IO thread, not here on main).
        return ok;
    }
}
