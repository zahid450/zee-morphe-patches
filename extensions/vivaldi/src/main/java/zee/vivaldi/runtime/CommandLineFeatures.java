// Zee-Vivaldi 1.1.1 runtime (GPL-3.0). Adapted from Brave Exp2
// SiteAccess/ParallelDownload reflective CommandLine merge (Blue
// FontismBootstrap pattern, credit): merge into existing enable-features,
// never overwrite other features, Throwable-guarded, idempotent.
// Audit 1.1.1: an existing same-base parameterized token (e.g.
// ParallelDownloading:request_count/2/...) is stripped/replaced by ours
// instead of blocking it, and our bases are removed from disable-features
// (a feature in both lists is disabled by Chromium).
package zee.vivaldi.runtime;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class CommandLineFeatures {
    private static final Set<String> DONE = new HashSet<>();

    private CommandLineFeatures() {}

    private static String baseOf(String token) {
        int colon = token.indexOf(':');
        return colon >= 0 ? token.substring(0, colon) : token;
    }

    public static synchronized void apply(String featuresCsv) {
        try {
            if (featuresCsv == null || DONE.contains(featuresCsv)) return;
            Class<?> cl = Class.forName("org.chromium.base.CommandLine");
            if (!isInitialized(cl)) return;
            // Exactly-one: never take the first matching field/method.
            Field singletonField = null;
            for (Field f : cl.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) && f.getType() == cl) {
                    if (singletonField != null) return;
                    singletonField = f;
                }
            }
            if (singletonField == null) return;
            singletonField.setAccessible(true);
            Object singleton = singletonField.get(null);
            if (singleton == null) return;

            List<String> wanted = new ArrayList<>();
            Set<String> wantedBases = new HashSet<>();
            for (String s : featuresCsv.split(",")) {
                if (!s.isEmpty() && wantedBases.add(baseOf(s))) wanted.add(s);
            }

            // enable-features: keep existing tokens except same-base ones
            // (parameterized or not), then append ours.
            List<String> merged = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            String existing = getSwitchValue(cl, singleton, "enable-features");
            if (existing != null) {
                for (String s : existing.split(",")) {
                    if (s.isEmpty() || wantedBases.contains(baseOf(s))) continue;
                    if (seen.add(s)) merged.add(s);
                }
            }
            merged.addAll(wanted);
            appendSwitchWithValue(cl, singleton, "enable-features",
                    join(merged));

            // disable-features: remove our bases so they cannot veto the
            // enable above; write back only when something changed.
            String disabled = getSwitchValue(cl, singleton, "disable-features");
            if (disabled != null && !disabled.isEmpty()) {
                List<String> kept = new ArrayList<>();
                boolean changed = false;
                for (String s : disabled.split(",")) {
                    if (s.isEmpty()) continue;
                    if (wantedBases.contains(baseOf(s))) {
                        changed = true;
                    } else {
                        kept.add(s);
                    }
                }
                if (changed) {
                    appendSwitchWithValue(cl, singleton, "disable-features",
                            join(kept));
                }
            }
            DONE.add(featuresCsv);
        } catch (Throwable ignored) {}
    }

    private static String join(List<String> parts) {
        StringBuilder sb = new StringBuilder();
        for (String s : parts) {
            if (sb.length() > 0) sb.append(',');
            sb.append(s);
        }
        return sb.toString();
    }

    public static void applyEch() { apply("EncryptedClientHello,UseDnsHttpsSvcb"); }
    public static void applyParallel() {
        apply("ParallelDownloading:request_count/6/min_slice_size/262144");
    }

    private static boolean isInitialized(Class<?> cl) throws Exception {
        Method match = null;
        for (Method m : cl.getDeclaredMethods()) {
            if (Modifier.isStatic(m.getModifiers()) && m.getReturnType() == boolean.class
                    && m.getParameterTypes().length == 0
                    && !"wasFlagsLoadedFromFile".equals(m.getName())) {
                if (match != null) return false;
                match = m;
            }
        }
        if (match == null) return false;
        match.setAccessible(true);
        return Boolean.TRUE.equals(match.invoke(null));
    }

    private static String getSwitchValue(Class<?> cl, Object singleton, String name)
            throws Exception {
        Method match = null;
        for (Method m : cl.getDeclaredMethods()) {
            Class<?>[] p = m.getParameterTypes();
            if (!Modifier.isStatic(m.getModifiers()) && m.getReturnType() == String.class
                    && p.length == 1 && p[0] == String.class) {
                if (match != null) return null;
                match = m;
            }
        }
        if (match == null) return null;
        match.setAccessible(true);
        Object r = match.invoke(singleton, name);
        return r instanceof String ? (String) r : null;
    }

    private static void appendSwitchWithValue(Class<?> cl, Object singleton,
                                              String name, String value) throws Exception {
        Method match = null;
        for (Method m : cl.getDeclaredMethods()) {
            Class<?>[] p = m.getParameterTypes();
            if (!Modifier.isStatic(m.getModifiers())
                    && Modifier.isSynchronized(m.getModifiers())
                    && m.getReturnType() == void.class && p.length == 2
                    && p[0] == String.class && p[1] == String.class) {
                if (match != null) {
                    throw new IllegalStateException(
                            "appendSwitchWithValue ambiguous");
                }
                match = m;
            }
        }
        if (match == null) {
            throw new IllegalStateException("appendSwitchWithValue not found");
        }
        match.setAccessible(true);
        match.invoke(singleton, name, value);
    }
}
