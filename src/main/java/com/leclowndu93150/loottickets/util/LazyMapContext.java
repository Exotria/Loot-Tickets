package com.leclowndu93150.loottickets.util;

/**
 * Thread-local guard active only while the Redemption Center rolls a loot table so
 * ExplorationMapFunction can emit a lag-free Uncharted Map placeholder instead of running
 * a server-stalling structure search.
 */
public final class LazyMapContext {

    private static final ThreadLocal<Integer> DEPTH = ThreadLocal.withInitial(() -> 0);

    private LazyMapContext() {}

    public static void enter() {
        DEPTH.set(DEPTH.get() + 1);
    }

    public static void exit() {
        int next = DEPTH.get() - 1;
        if (next <= 0) {
            DEPTH.remove();
        } else {
            DEPTH.set(next);
        }
    }

    public static boolean isActive() {
        return DEPTH.get() > 0;
    }
}
