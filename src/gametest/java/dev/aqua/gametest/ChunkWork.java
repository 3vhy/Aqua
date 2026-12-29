package dev.aqua.gametest;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/**
 * Game tests lock the server to the client's frames. Below 20 frames a second the server therefore counts
 * as late, and a late server puts off all chunk work: land never arrives and creatures stand still. A real
 * game has no such lock. So here the waiting chunk work is done at the end of each server tick.
 */
final class ChunkWork {
    private ChunkWork() {}

    static void start() {
        ServerTickEvents.END_SERVER_TICK.register(server -> server.getWorlds().forEach(w -> {
            long end = System.nanoTime() + 15_000_000L;
            while (w.getChunkManager().executeQueuedTasks() && System.nanoTime() < end) {
                Thread.onSpinWait();
            }
        }));
    }
}
