package dev.aqua.client.stream;

import dev.aqua.client.Aqua;
import dev.aqua.client.stream.chat.ChatHub;
import dev.aqua.client.stream.giveaway.Giveaway;
import dev.aqua.client.stream.module.GiveawayModule;
import dev.aqua.client.stream.module.LiveChat;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

/** Joins the streaming parts together: one tick for the chats and everything that listens to them. */
public final class StreamHub {
    private static boolean started;
    private static boolean loaded;

    private StreamHub() {}

    /** Called once when the modules are made. */
    public static void init() {
        if (started) {
            return;
        }
        started = true;
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (Aqua.modules() == null || Aqua.config() == null) {
                return;
            }
            if (!loaded) {
                loaded = true;
                Giveaway.get().load();
                ChatHub.get().listen(m -> {
                    if (giveaway().isEnabled()) {
                        Giveaway.get().onChat(m, giveaway());
                    }
                });
            }
            if (mc.world != null) {
                Giveaway.get().onJoinWorld();
            }
            ChatHub.get().tick();
            Giveaway.get().tick();
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
            ChatHub.get().disconnectAll();
            if (loaded) {
                Giveaway.get().save();
                StreamFiles.flush();
            }
        });
    }

    public static GiveawayModule giveaway() {
        return Aqua.module(GiveawayModule.class);
    }

    public static LiveChat liveChat() {
        return Aqua.module(LiveChat.class);
    }
}
