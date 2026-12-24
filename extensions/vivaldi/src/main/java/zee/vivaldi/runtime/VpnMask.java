// Zee-Vivaldi 1.1.1 runtime (GPL-3.0). Adapted from Brave ru VpnMask guard:
// hasTransport(TRANSPORT_VPN=4)=false, hasCapability(NET_CAPABILITY_NOT_VPN=15)
// =true, everything else delegates to the real NetworkCapabilities.
// Audit 1.1.1: Method cached per class; on delegate failure retry the
// original invoke uncached, and propagate instead of returning false for
// every transport/capability.
package zee.vivaldi.runtime;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class VpnMask {
    private static final Map<Class<?>, Method> TRANSPORT_CACHE = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Method> CAPABILITY_CACHE = new ConcurrentHashMap<>();

    private VpnMask() {}

    private static boolean delegate(Map<Class<?>, Method> cache, Object caps,
                                    String name, int arg) {
        try {
            Method m = cache.get(caps.getClass());
            if (m == null) {
                m = caps.getClass().getMethod(name, int.class);
                cache.put(caps.getClass(), m);
            }
            return Boolean.TRUE.equals(m.invoke(caps, arg));
        } catch (Throwable firstFailure) {
            // Fall back to the original invoke, freshly resolved.
            try {
                cache.remove(caps.getClass());
                Method m = caps.getClass().getMethod(name, int.class);
                return Boolean.TRUE.equals(m.invoke(caps, arg));
            } catch (InvocationTargetException e) {
                throw new RuntimeException(e.getCause());
            } catch (Throwable e) {
                throw new RuntimeException(e);
            }
        }
    }

    public static boolean hasTransport(Object caps, int transport) {
        if (transport == 4) return false;
        return delegate(TRANSPORT_CACHE, caps, "hasTransport", transport);
    }

    public static boolean hasCapability(Object caps, int capability) {
        if (capability == 15) return true;
        return delegate(CAPABILITY_CACHE, caps, "hasCapability", capability);
    }
}
