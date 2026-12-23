package dev.aqua.client.spatial.vr;

import net.minecraft.util.Util;
import oshi.SystemInfo;
import oshi.hardware.PowerSource;

/** This computer's battery, read now and then away from the game thread. */
final class Battery {
    private static volatile int percent = -1;
    private static volatile boolean charging;
    private static volatile boolean busy;
    private static long next;

    private Battery() {}

    /** 0-100, or -1 on a computer without a battery. */
    static int percent() {
        long now = System.nanoTime();
        if (!busy && (next == 0 || now - next > 0)) {
            next = now + 60_000_000_000L;
            busy = true;
            Util.getIoWorkerExecutor().execute(Battery::read);
        }
        return percent;
    }

    static boolean charging() {
        return charging;
    }

    private static void read() {
        int p = -1;
        boolean c = false;
        try {
            for (PowerSource s : new SystemInfo().getHardware().getPowerSources()) {
                if (s.getMaxCapacity() > 1 && s.getRemainingCapacityPercent() >= 0 && !"unknown".equalsIgnoreCase(s.getName())) {
                    p = (int) Math.round(Math.min(1, s.getRemainingCapacityPercent()) * 100);
                    c = s.isCharging() || s.isPowerOnLine();
                    break;
                }
            }
        } catch (Throwable t) {
            // No battery information on this system: the bar leaves it out.
            p = -1;
        }
        percent = p;
        charging = c;
        busy = false;
    }
}
