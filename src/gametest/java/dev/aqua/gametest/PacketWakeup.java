package dev.aqua.gametest;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Fabric's test tool looks whether packets are on their way and only then goes to sleep until it is woken. When the
 * last packet arrives between the two, nobody wakes it, and after ten seconds it stops the game as broken. This wakes
 * it again, but only when the packets really have arrived: a packet that never comes still stops the test.
 */
final class PacketWakeup {
    private PacketWakeup() {}

    static void start() {
        try {
            Class<?> type = Class.forName("net.fabricmc.fabric.impl.client.gametest.threading.NetworkSynchronizer");
            Side client = new Side("client", type, get(type, "CLIENTBOUND", null));
            Side server = new Side("server", type, get(type, "SERVERBOUND", null));
            Thread t = new Thread(() -> {
                while (true) {
                    try {
                        Thread.sleep(250);
                        client.look();
                        server.look();
                    } catch (InterruptedException | ReflectiveOperationException e) {
                        return;
                    }
                }
            }, "Aqua test packet wake-up");
            t.setDaemon(true);
            t.start();
        } catch (ReflectiveOperationException e) {
            System.out.println("[AquaTest] The packet wake-up does not fit this version of the test tool: " + e);
        }
    }

    private static Object get(Class<?> type, String field, Object of) throws ReflectiveOperationException {
        Field f = type.getDeclaredField(field);
        f.setAccessible(true);
        return f.get(of);
    }

    private static final class Side {
        private final String name;
        private final Object sync;
        private final AtomicInteger onTheWay;
        private final Collection<?> arrived;
        private final ReentrantLock lock;
        private final Condition more;
        private final Method wake;
        private int seen;

        Side(String name, Class<?> type, Object sync) throws ReflectiveOperationException {
            this.name = name;
            this.sync = sync;
            onTheWay = (AtomicInteger) get(type, "inFlightPackets", sync);
            arrived = (Collection<?>) get(type, "mainThreadPacketHandlers", sync);
            lock = (ReentrantLock) get(type, "morePacketsLock", sync);
            more = (Condition) get(type, "morePacketsCondition", sync);
            wake = type.getDeclaredMethod("signalMorePackets");
            wake.setAccessible(true);
        }

        void look() throws ReflectiveOperationException {
            boolean missed;
            lock.lock();
            try {
                missed = lock.hasWaiters(more) && (onTheWay.get() <= 0 || !arrived.isEmpty());
            } finally {
                lock.unlock();
            }
            seen = missed ? seen + 1 : 0;
            if (seen >= 2) {
                System.out.println("[AquaTest] The test tool on the " + name + " missed a wake-up; woken again");
                wake.invoke(sync);
                seen = 0;
            }
        }
    }
}
