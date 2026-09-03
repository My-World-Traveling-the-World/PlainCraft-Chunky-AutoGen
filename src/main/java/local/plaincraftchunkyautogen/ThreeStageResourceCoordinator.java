/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import local.plaincraftchunkyautogen.HyperSpeedCruiseBridge;
import local.plaincraftchunkyautogen.SodiumPhaseLimiter;

public final class ThreeStageResourceCoordinator {
    private static final String VOXY_COMMON_CLASS = "me.cortex.voxy.commonImpl.VoxyCommon";
    private static final AtomicBoolean VOXY_UPDATE_RUNNING = new AtomicBoolean();
    private static final AtomicBoolean VOXY_UNAVAILABLE_LOGGED = new AtomicBoolean();
    private static final AtomicInteger VOXY_UPDATER_STARTS = new AtomicInteger();
    private static volatile Phase phase = Phase.NORMAL;
    private static volatile int lastVoxyTarget = -1;
    private static volatile int requestedVoxyTarget = 8;
    private static volatile boolean voxyUnavailable;
    private static volatile Class<?> voxyCommonClass;
    private static volatile Method getInstanceMethod;
    private static volatile Method setNumThreadsMethod;

    private ThreeStageResourceCoordinator() {
    }

    public static void enterInitialImport() {
        ThreeStageResourceCoordinator.setPhase(Phase.INITIAL_IMPORT, 8);
    }

    public static void enterChunky() {
        ThreeStageResourceCoordinator.setPhase(Phase.CHUNKY, 8);
    }

    public static void enterFinalDrain() {
        ThreeStageResourceCoordinator.setPhase(Phase.FINAL_DRAIN, 8);
    }

    public static void enterNormal() {
        ThreeStageResourceCoordinator.setPhase(Phase.NORMAL, 8);
    }

    public static int sodiumActiveLimit() {
        int n = phase == Phase.NORMAL || phase == Phase.FINAL_DRAIN ? 16 : 3;
        return Math.max(1, Math.min(n, HyperSpeedCruiseBridge.sodiumBuilderThreadLimit()));
    }

    public static int targetVoxyThreads() {
        return 8;
    }

    static String phaseNameForTest() {
        return phase.name();
    }

    private static void setPhase(Phase phase, int n) {
        Phase phase2 = ThreeStageResourceCoordinator.phase;
        ThreeStageResourceCoordinator.phase = phase;
        ThreeStageResourceCoordinator.applyVoxyAsync(n);
        if (phase2 != phase) {
            String string = phase == Phase.CHUNKY ? "dynamic 4-40" : "0";
            int n2 = phase == Phase.CHUNKY || phase == Phase.FINAL_DRAIN ? 9 : 6;
            String string2 = voxyUnavailable ? "unavailable" : "8";
            System.out.println("[PlainCraft Chunky AutoGen] Resource phase " + String.valueOf((Object)phase2) + " -> " + String.valueOf((Object)phase) + ": Chunky=" + string + ", C2ME=" + n2 + "/9, Sodium=" + ThreeStageResourceCoordinator.sodiumActiveLimit() + " (active=" + SodiumPhaseLimiter.activeCount() + ", waiting=" + SodiumPhaseLimiter.waitingCount() + ", HyperSpeedStage=" + HyperSpeedCruiseBridge.resourceStageName() + "), Voxy=" + string2 + ".");
        }
    }

    private static void applyVoxyAsync(int n) {
        requestedVoxyTarget = Math.max(1, Math.min(8, n));
        if (!ThreeStageResourceCoordinator.ensureVoxyAvailable()) {
            return;
        }
        ThreeStageResourceCoordinator.startVoxyUpdater();
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static boolean ensureVoxyAvailable() {
        if (voxyUnavailable) {
            return false;
        }
        if (voxyCommonClass != null) {
            return true;
        }
        Class<ThreeStageResourceCoordinator> clazz = ThreeStageResourceCoordinator.class;
        synchronized (ThreeStageResourceCoordinator.class) {
            if (voxyUnavailable) {
                // ** MonitorExit[var0] (shouldn't be in output)
                return false;
            }
            if (voxyCommonClass != null) {
                // ** MonitorExit[var0] (shouldn't be in output)
                return true;
            }
            try {
                voxyCommonClass = Class.forName(VOXY_COMMON_CLASS, false, ThreeStageResourceCoordinator.class.getClassLoader());
                // ** MonitorExit[var0] (shouldn't be in output)
                return true;
            }
            catch (ClassNotFoundException | LinkageError | RuntimeException throwable) {
                ThreeStageResourceCoordinator.disableVoxyTuning(throwable);
                // ** MonitorExit[var0] (shouldn't be in output)
                return false;
            }
        }
    }

    private static void startVoxyUpdater() {
        if (voxyUnavailable || lastVoxyTarget == requestedVoxyTarget || !VOXY_UPDATE_RUNNING.compareAndSet(false, true)) {
            return;
        }
        VOXY_UPDATER_STARTS.incrementAndGet();
        Thread.ofPlatform().daemon(true).name("PlainCraft phase Voxy tuner").start(() -> {
            try {
                while (!voxyUnavailable && lastVoxyTarget != requestedVoxyTarget) {
                    int n = requestedVoxyTarget;
                    try {
                        ThreeStageResourceCoordinator.applyVoxy(n);
                        lastVoxyTarget = n;
                    }
                    catch (LinkageError | ReflectiveOperationException | RuntimeException throwable) {
                        ThreeStageResourceCoordinator.disableVoxyTuning(throwable);
                        break;
                    }
                }
            }
            finally {
                VOXY_UPDATE_RUNNING.set(false);
                if (!voxyUnavailable && lastVoxyTarget != requestedVoxyTarget) {
                    ThreeStageResourceCoordinator.startVoxyUpdater();
                }
            }
        });
    }

    private static void disableVoxyTuning(Throwable throwable) {
        voxyUnavailable = true;
        lastVoxyTarget = requestedVoxyTarget;
        if (VOXY_UNAVAILABLE_LOGGED.compareAndSet(false, true)) {
            System.out.println("[PlainCraft Chunky AutoGen] Voxy runtime unavailable; dynamic Voxy thread tuning disabled for this process (" + throwable.getClass().getSimpleName() + ").");
        }
    }

    private static void applyVoxy(int n) throws ReflectiveOperationException {
        Object object;
        Class<?> clazz = voxyCommonClass;
        if (clazz == null) {
            throw new ClassNotFoundException(VOXY_COMMON_CLASS);
        }
        Method method = getInstanceMethod;
        if (method == null) {
            method = clazz.getDeclaredMethod("getInstance", new Class[0]);
            method.setAccessible(true);
            getInstanceMethod = method;
        }
        if ((object = method.invoke(null, new Object[0])) == null) {
            return;
        }
        Method method2 = setNumThreadsMethod;
        if (method2 == null || !method2.getDeclaringClass().isAssignableFrom(object.getClass())) {
            for (Class<?> clazz2 = object.getClass(); clazz2 != null; clazz2 = clazz2.getSuperclass()) {
                try {
                    method2 = clazz2.getDeclaredMethod("setNumThreads", Integer.TYPE);
                    method2.setAccessible(true);
                    break;
                }
                catch (NoSuchMethodException noSuchMethodException) {
                    continue;
                }
            }
            if (method2 == null) {
                return;
            }
            setNumThreadsMethod = method2;
        }
        method2.invoke(object, n);
    }

    static void requestVoxyThreadsForTest(int n) {
        ThreeStageResourceCoordinator.applyVoxyAsync(n);
    }

    static boolean voxyUnavailableForTest() {
        return voxyUnavailable;
    }

    static int voxyUpdaterStartsForTest() {
        return VOXY_UPDATER_STARTS.get();
    }

    private static enum Phase {
        NORMAL,
        INITIAL_IMPORT,
        CHUNKY,
        FINAL_DRAIN;

    }
}

