// Zahid Brave Patches EXPERIMENTAL runtime (GPL-3.0).
//
// Upstream pattern copied (Blue/Heval telemetry + Blue Origin, kveld9 Origin):
// a private static helper in the hook's own class writes prefs directly with
// only a null guard (Blue/Heval) and a hasValue guard before reads (kveld9),
// hooked at the prefs-loaded callback after its loaded-flag store
// (LocalStatePrefs.setNativePrefsLoaded) so the PrefService is guaranteed
// ready and registered. No upstream patch spawns threads or delays.
//
// Deviation, documented: our prefs are PROFILE prefs, and Brave 1.102.72 dex
// has no profile-prefs-loaded Java callback (only onProfileAdded and
// setNativePrefsLoaded exist). Synchronous profile-pref writes in
// onProfileAdded ANR'd on Zahid's device (Experimental 1.0.0/1.0.1, 5-10s
// slow start), unlike upstream's 2-4 local-state writes. So the apply
// helpers keep the upstream structure, but invocation is deferred: one
// background thread sleeps ~4s, then ONE main-thread pass applies all
// pending patches (PrefService is UI-thread only), once per process.
// onProfileAdded itself only calls schedule() (a few instructions).
package zahid.privacy.runtime;

import android.os.Handler;
import android.os.Looper;

import org.chromium.chrome.browser.profiles.Profile;
import org.chromium.chrome.browser.profiles.ProfileManager;

public final class DelayedPrefTask implements Runnable {
    private static final long DELAY_MS = 4000L;
    private static final boolean[] PENDING = new boolean[16];
    private static Object profile;
    private static boolean threadStarted;
    private boolean postedToMain;

    private DelayedPrefTask() {
    }

    /** Called from ProfileManager.onProfileAdded. Must stay near-free. */
    public static void schedule(int id, Object p) {
        if (p == null || id < 0 || id >= PENDING.length) return;
        synchronized (PENDING) {
            if (PENDING[id]) return;
            PENDING[id] = true;
            if (profile == null) profile = p;
            if (threadStarted) return;
            threadStarted = true;
        }
        Thread t = new Thread(new DelayedPrefTask(), "zahid-pref-delay");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public void run() {
        if (!postedToMain) {
            // Background thread: wait out the startup window, then hand the
            // pref writes to the UI thread (PrefService thread affinity).
            try {
                Thread.sleep(DELAY_MS);
            } catch (InterruptedException ignored) {
            }
            postedToMain = true;
            new Handler(Looper.getMainLooper()).post(this);
            return;
        }
        // Main thread, ~4s after startup: single pass over pending patches,
        // mirroring upstream's single-helper write pass. A branch is only
        // reached when its patch was enabled (schedule is only called from
        // that patch's injection), so missing helpers for disabled patches
        // are never invoked.
        Profile p = (Profile) profile;
        if (p == null) return;
        if (PENDING[0]) ProfileManager.zahidHardPrivacy(p);
        if (PENDING[1]) ProfileManager.zahidHttpsFirst(p);
        if (PENDING[2]) ProfileManager.zahidWebRtcPublic(p);
        if (PENDING[3]) ProfileManager.zahidWebRtcStrict(p);
        if (PENDING[4]) ProfileManager.zahidSpeedDefaults(p);
        if (PENDING[5]) ProfileManager.zahidNoTranslateAutofill(p);
        if (PENDING[6]) ProfileManager.zahidBackgroundPlay(p);
        if (PENDING[7]) ProfileManager.zahidSocialEmbeds(p);
    }
}
