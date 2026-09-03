/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.util.concurrent.atomic.AtomicBoolean;
import local.plaincraftchunkyautogen.AdaptiveChunkController;

public final class IntegratedServerPauseBridge {
    private static final AtomicBoolean ACTIVE = new AtomicBoolean();

    private IntegratedServerPauseBridge() {
    }

    public static boolean resolveServerPaused(boolean bl) {
        boolean bl2 = AdaptiveChunkController.hasActiveTasks();
        boolean bl3 = IntegratedServerPauseBridge.shouldBypassForTest(bl, bl2);
        IntegratedServerPauseBridge.updateState(bl3);
        return bl3 ? false : bl;
    }

    public static boolean active() {
        return ACTIVE.get();
    }

    static boolean shouldBypassForTest(boolean bl, boolean bl2) {
        return bl && bl2;
    }

    private static void updateState(boolean bl) {
        boolean bl2 = ACTIVE.getAndSet(bl);
        if (bl2 == bl) {
            return;
        }
        if (bl) {
            System.out.println("[PlainCraft Chunky AutoGen] ESC menu keepalive active: integrated server ticks, ticket release and chunk unloading continue while Chunky runs.");
        } else {
            System.out.println("[PlainCraft Chunky AutoGen] ESC menu keepalive released: vanilla integrated-server pause behavior restored.");
        }
    }
}

