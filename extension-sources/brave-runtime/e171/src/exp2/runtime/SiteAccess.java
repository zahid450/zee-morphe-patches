// Experimental 2 runtime (GPL-3.0): Site Access - ECH + HTTPS DNS records.
//
// Zahid: adult sites sometimes open, sometimes ERR_CONNECTION_RESET,
// retry sometimes works, some never open. Root cause is not DNS alone:
// Pakistan filtering is largely at the TLS handshake (SNI name visible
// in ClientHello, connection reset after it), so Secure DNS (DoH) by
// itself cannot hide which site is being connected to. Encrypted
// ClientHello (ECH) encrypts that name, but only for sites that publish
// an ECH config in their DNS HTTPS record (mostly Cloudflare-fronted
// sites; e.g. pornhub.com/xnxx.com publish no HTTPS record at all, so
// ECH cannot help there - verified via dns.google type=HTTPS lookup).
// Chromium's kEncryptedClientHello is FEATURE_DISABLED_BY_DEFAULT in
// code and normally turned on by Finch rollout, which Brave does not
// fully receive, so explicitly enabling the features is the lever a
// patch actually has. UseDnsHttpsSvcb (verified present in Brave
// 1.102.72 libchrome strings) makes the resolver fetch the HTTPS
// records ECH keys live in; UseDnsHttpsSvcbAlpn + EncryptedClientHelloQuic
// cover the HTTP/3 path.
//
// Method credit: upstream Blue (zimza1abim/blue-morphe-patches, GPL-3.0)
// FontismBootstrap.appendCommandLineSwitch, same reflective CommandLine
// route as ParallelDownload.java in this bundle: read existing
// enable-features, merge ours in, never overwrite. Timing hooks are in
// SiteAccessPatch.kt (LibraryLoader entry + initialize() window).
package exp2.runtime;

import android.util.Log;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

public final class SiteAccess {
    private static final String TAG = "Exp2SiteAccess";
    private static final String[] FEATURES = {
            "EncryptedClientHello",
            "EncryptedClientHelloQuic",
            "UseDnsHttpsSvcb",
            "UseDnsHttpsSvcbAlpn",
    };
    private static boolean applied;

    private SiteAccess() {
    }

    /** Called from LibraryLoader hooks. Must never throw into Brave. */
    public static synchronized void apply() {
        if (applied) return;
        try {
            Class<?> commandLine = Class.forName("org.chromium.base.CommandLine");
            if (!isInitialized(commandLine)) {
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
            String disable = getSwitchValue(commandLine, singleton, "disable-features");
            StringBuilder merged = new StringBuilder(
                    existing == null ? "" : existing);
            int added = 0;
            for (String feature : FEATURES) {
                if (hasFeature(existing, feature)) continue;
                if (hasFeature(disable, feature)) {
                    Log.w(TAG, feature + " also in disable-features; "
                            + "disable may win - check brave://flags");
                }
                if (merged.length() > 0) merged.append(',');
                merged.append(feature);
                added++;
            }
            if (added > 0) {
                appendSwitchWithValue(commandLine, singleton,
                        "enable-features", merged.toString());
            }
            applied = true;
            Log.i(TAG, "ECH features merged (+" + added + "): "
                    + "EncryptedClientHello,EncryptedClientHelloQuic,"
                    + "UseDnsHttpsSvcb,UseDnsHttpsSvcbAlpn");
        } catch (Throwable error) {
            Log.w(TAG, "site access switch failed; continuing stock", error);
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
