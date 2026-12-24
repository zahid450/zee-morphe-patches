// Zee-Vivaldi 1.1.1 runtime (GPL-3.0): FLAG_SECURE (0x2000) masking for
// Allow Screenshots opt-in. Audit 1.1.1: Method cached per class; if the
// masked reflective invoke fails, fall back to the original unmasked
// invoke so window flags are never silently dropped.
package zee.vivaldi.runtime;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class WindowMask {
    private static final Map<Class<?>, Method> ADD_CACHE = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Method> SET_CACHE = new ConcurrentHashMap<>();

    private WindowMask() {}

    private static Method resolve(Map<Class<?>, Method> cache, Class<?> cls,
                                  String name, Class<?>... params) throws Exception {
        Method m = cache.get(cls);
        if (m == null) {
            m = cls.getMethod(name, params);
            cache.put(cls, m);
        }
        return m;
    }

    public static void addFlags(Object window, int flags) {
        try {
            resolve(ADD_CACHE, window.getClass(), "addFlags", int.class)
                    .invoke(window, flags & ~0x2000);
        } catch (Throwable maskedFailure) {
            // Fall back to the original invoke with unmasked flags.
            try {
                ADD_CACHE.remove(window.getClass());
                window.getClass().getMethod("addFlags", int.class)
                        .invoke(window, flags);
            } catch (InvocationTargetException e) {
                throw new RuntimeException(e.getCause());
            } catch (Throwable e) {
                throw new RuntimeException(e);
            }
        }
    }

    public static void setFlags(Object window, int flags, int mask) {
        try {
            resolve(SET_CACHE, window.getClass(), "setFlags", int.class, int.class)
                    .invoke(window, flags & ~0x2000, mask & ~0x2000);
        } catch (Throwable maskedFailure) {
            try {
                SET_CACHE.remove(window.getClass());
                window.getClass().getMethod("setFlags", int.class, int.class)
                        .invoke(window, flags, mask);
            } catch (InvocationTargetException e) {
                throw new RuntimeException(e.getCause());
            } catch (Throwable e) {
                throw new RuntimeException(e);
            }
        }
    }
}
