/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.util.IdentityHashMap;
import java.util.Map;

public final class StartupTaskScheduleState {
    private static final Map<Object, Boolean> DEFERRED_STARTUPS = new IdentityHashMap<Object, Boolean>();

    private StartupTaskScheduleState() {
    }

    public static synchronized void deferStartup(Object object) {
        DEFERRED_STARTUPS.put(object, Boolean.TRUE);
    }

    public static synchronized boolean isStartupDeferred(Object object) {
        return DEFERRED_STARTUPS.containsKey(object);
    }

    public static synchronized boolean consumeStartupDeferred(Object object) {
        return DEFERRED_STARTUPS.remove(object) != null;
    }
}

