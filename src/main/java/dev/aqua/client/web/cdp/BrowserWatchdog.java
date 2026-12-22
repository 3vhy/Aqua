package dev.aqua.client.web.cdp;

import java.util.Comparator;
import java.util.List;

/**
 * A tiny helper process that makes sure the hidden browser never outlives the game. The game holds
 * the other end of this process's input; if the game ends in any way, even a crash, the input closes
 * and the browser is stopped. When the game stops the browser itself it says so first with one byte.
 */
public final class BrowserWatchdog {
    private BrowserWatchdog() {}

    /** Arguments: process id and start time (epoch milliseconds) of the browser. */
    public static void main(String[] args) throws Exception {
        int c = System.in.read();
        if (c < 0) {
            // Give a game that is shutting down normally the time to close the browser politely.
            for (int i = 0; i < 20 && find(args) != null; i++) {
                Thread.sleep(100);
            }
            ProcessHandle h = find(args);
            if (h != null) {
                kill(h);
            }
        }
    }

    private static ProcessHandle find(String[] args) {
        return alive(Long.parseLong(args[0]), Long.parseLong(args[1]));
    }

    /** The process with this id if it is still the same one (ids are used again), or null. */
    static ProcessHandle alive(long pid, long startMs) {
        ProcessHandle h = ProcessHandle.of(pid).orElse(null);
        if (h == null || !h.isAlive()) {
            return null;
        }
        long s = h.info().startInstant().map(java.time.Instant::toEpochMilli).orElse(0L);
        return startMs == 0 || s == 0 || Math.abs(s - startMs) < 2000 ? h : null;
    }

    static void kill(ProcessHandle h) {
        List<ProcessHandle> all = h.descendants().sorted(Comparator.comparingLong(ProcessHandle::pid)).toList();
        h.destroyForcibly();
        all.forEach(ProcessHandle::destroyForcibly);
    }
}
