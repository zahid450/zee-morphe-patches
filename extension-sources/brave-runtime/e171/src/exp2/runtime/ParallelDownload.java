// Experimental 2 runtime (GPL-3.0): Parallel Downloading 6 connections.
//
// Method credit: upstream Blue (zimza1abim/blue-morphe-patches, GPL-3.0)
// FontismBootstrap.appendCommandLineSwitch - reflectively find the
// org.chromium.base.CommandLine singleton (static field of its own type)
// and its only synchronized (String, String) mutator
// (appendSwitchWithValue; obfuscated in Brave 1.102.72), then append a
// switch before Chromium native startup reads the command line.
//
// Ours differs where enable-features needs it: appendSwitchWithValue
// OVERWRITES the Java switch map value (verified in Brave 1.102.72 dex:
// HashMap.put), so the existing enable-features value is read first
// (the only non-static (String)String method, getSwitchValue) and merged,
// never clobbered. If ParallelDownloading is already present (user flag
// file / already applied by the earlier hook) we leave it alone.
//
// Timing (verified against Brave 1.102.72 Monoarm64 dex): CommandLine
// init(String[]) replaces the switch map, and LibraryLoader.initialize()
// hands the argv list to native and nulls the Java map. Appending before
// init is wiped (or delegates to not-yet-loaded native); appending after
// the handoff delegates to native after FeatureList init and the param
// is silently ignored. So: only append when isInitialized() is true
// (the only static ()Z besides wasFlagsLoadedFromFile), and the patch
// hooks both loadAlreadyLocked entry (Blue point; no-op if not yet
// initialized) and initialize() right after its init-check, before the
// native handoff - the deterministic window.
package exp2.runtime;

import android.util.Log;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

public final class ParallelDownload {
    private static final String TAG = "Exp2ParallelDl";
    // Chromium native default is request_count 3 / min slice ~1.3 MB.
    // 6 matches the net stack's per-host socket cap
    // (g_max_sockets_per_group=6); higher would only queue.
    private static final String FEATURE =
            "ParallelDownloading:request_count/6/min_slice_size/262144";
    private static boolean applied;

    private ParallelDownload() {
    }

    /** Called from LibraryLoader hooks. Must never throw into Brave. */
    public static synchronized void apply() {
        if (applied) return;
        try {
            Class<?> commandLine = Class.forName("org.chromium.base.CommandLine");
            if (!isInitialized(commandLine)) {
                // Too early: init() would wipe this. The initialize()
                // hook retries in the guaranteed window.
                Log.i(TAG, "command line not initialized yet; deferring");
                return;
            }
            Object singleton = null;
            for (Field field : commandLine.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())
                        && field.getType() == commandLine) {
                    field.setAccessible(true);
                    singleton = field.get(null);
                    if (singleton != null) break;
                }
            }
            if (singleton == null) {
                Log.w(TAG, "CommandLine singleton not found");
                return;
            }
            String existing = getSwitchValue(commandLine, singleton, "enable-features");
            if (hasFeature(existing, "ParallelDownloading")) {
                applied = true;
                Log.i(TAG, "ParallelDownloading already in enable-features; left as-is");
                return;
            }
            String disable = getSwitchValue(commandLine, singleton, "disable-features");
            if (hasFeature(disable, "ParallelDownloading")) {
                Log.w(TAG, "ParallelDownloading also in disable-features; "
                        + "disable may win - check brave://flags");
            }
            String merged = (existing == null || existing.isEmpty())
                    ? FEATURE
                    : existing + "," + FEATURE;
            appendSwitchWithValue(commandLine, singleton, "enable-features", merged);
            applied = true;
            Log.i(TAG, "enable-features merged (" + merged.length()
                    + " chars): ParallelDownloading request_count=6 min_slice_size=262144");
        } catch (Throwable error) {
            // Never crash Brave startup for a download tweak. Not marked
            // applied, so the second hook can still retry in-process.
            Log.w(TAG, "parallel downloading switch failed; continuing stock", error);
        }
    }

    /** Match comma-separated Chromium feature names exactly, ignoring whitespace. */
    private static boolean hasFeature(String list, String feature) {
        if (list == null || list.isEmpty()) return false;
        for (String item : list.split(",", -1)) {
            String token = item.trim();
            int params = token.indexOf(':');
            String name = params >= 0 ? token.substring(0, params) : token;
            if (feature.equals(name)) return true;
        }
        return false;
    }

    private static boolean isInitialized(Class<?> commandLine) throws Exception {
        for (Method method : commandLine.getDeclaredMethods()) {
            if (Modifier.isStatic(method.getModifiers())
                    && method.getReturnType() == boolean.class
                    && method.getParameterTypes().length == 0
                    && !"wasFlagsLoadedFromFile".equals(method.getName())) {
                method.setAccessible(true);
                Object result = method.invoke(null);
                return Boolean.TRUE.equals(result);
            }
        }
        return false;
    }

    private static String getSwitchValue(Class<?> commandLine, Object singleton,
                                         String name) throws Exception {
        for (Method method : commandLine.getDeclaredMethods()) {
            Class<?>[] parameters = method.getParameterTypes();
            if (!Modifier.isStatic(method.getModifiers())
                    && method.getReturnType() == String.class
                    && parameters.length == 1 && parameters[0] == String.class) {
                method.setAccessible(true);
                Object result = method.invoke(singleton, name);
                return result instanceof String ? (String) result : null;
            }
        }
        return null;
    }

    // Blue FontismBootstrap.appendCommandLineSwitch (GPL-3.0, credit above).
    private static void appendSwitchWithValue(Class<?> commandLine, Object singleton,
                                              String name, String value) throws Exception {
        for (Method method : commandLine.getDeclaredMethods()) {
            Class<?>[] parameters = method.getParameterTypes();
            // appendSwitchWithValue is the only synchronized (String, String) mutator.
            if (!Modifier.isStatic(method.getModifiers())
                    && Modifier.isSynchronized(method.getModifiers())
                    && method.getReturnType() == void.class && parameters.length == 2
                    && parameters[0] == String.class && parameters[1] == String.class) {
                method.setAccessible(true);
                method.invoke(singleton, name, value);
                return;
            }
        }
        throw new IllegalStateException("Chromium appendSwitchWithValue not found");
    }
}
